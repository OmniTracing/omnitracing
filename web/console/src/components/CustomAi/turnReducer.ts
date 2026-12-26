import type { AguiSseEvent } from './sse';
import type { ChatTurn, ToolCallActivity, TurnPart } from './types';

function strField(obj: Record<string, unknown>, key: string): string {
  const val = obj[key];
  return typeof val === 'string' ? val : '';
}

function numField(obj: Record<string, unknown>, key: string): number {
  const val = obj[key];
  return typeof val === 'number' && Number.isFinite(val) ? val : 0;
}

export function extractPlainTextFromTurn(turn: ChatTurn): string {
  return turn.parts
    .filter((p): p is Extract<TurnPart, { kind: 'text' }> => p.kind === 'text')
    .map((p) => p.text)
    .join('\n\n');
}

type EventReducer = (turn: ChatTurn, evt: AguiSseEvent) => ChatTurn;

const DIRECT_EVENT_HANDLERS: Record<string, EventReducer> = {
  TOOL_CALL_START: (turn, evt) => applyToolEvent(turn, 'TOOL_CALL_START', evt),
  TOOL_CALL_ARGS: (turn, evt) => applyToolEvent(turn, 'TOOL_CALL_ARGS', evt),
  TOOL_CALL_RESULT: (turn, evt) => applyToolEvent(turn, 'TOOL_CALL_RESULT', evt),
  TEXT_MESSAGE_CONTENT: (turn, evt) => appendAssistantText(turn, strField(evt, 'delta')),
  CUSTOM: applyCustomEvent,
  RUN_FINISHED: (turn) => finalizeTurn(turn),
  RUN_ERROR: applyErrorEvent,
  ERROR: applyErrorEvent,
};

export function applyAguiEventToTurn(turn: ChatTurn, evt: AguiSseEvent): ChatTurn {
  const type = strField(evt, 'type');
  const direct = DIRECT_EVENT_HANDLERS[type];
  if (direct) {
    return direct(turn, evt);
  }
  if (isReasoningType(type)) {
    return applyReasoningEvent(turn, type, evt);
  }
  return turn;
}

function isReasoningType(type: string): boolean {
  return type.startsWith('THINKING_') || type === 'THINKING_DELTA' || type.startsWith('REASONING_');
}

function applyErrorEvent(turn: ChatTurn, evt: AguiSseEvent): ChatTurn {
  const errText = strField(evt, 'delta') || strField(evt, 'content') || '排障请求异常中断';
  return { ...appendAssistantText(turn, `\n\n> ⚠️ ${errText}`), isStreaming: false, hasError: true };
}

function applyToolEvent(turn: ChatTurn, type: string, evt: AguiSseEvent): ChatTurn {
  const callId = strField(evt, 'toolCallId') || `call-${Date.now()}`;
  const toolName = strField(evt, 'toolCallName') || 'mcp_tool';
  const { parts, tracePart, traceIdx } = ensureOpenTracePart(turn);
  tracePart.tools = upsertToolRow(tracePart.tools, type, callId, toolName, evt);
  parts[traceIdx] = tracePart;
  return { ...turn, parts };
}

function upsertToolRow(
  tools: ToolCallActivity[],
  type: string,
  callId: string,
  toolName: string,
  evt: AguiSseEvent,
): ToolCallActivity[] {
  const idx = tools.findIndex((t) => t.id === callId);
  const existing = idx >= 0 ? tools[idx] : null;
  const updated = buildUpdatedToolRow(existing, type, callId, toolName, evt);
  const next = [...tools];
  if (idx >= 0) {
    next[idx] = updated;
  } else {
    next.push(updated);
  }
  return next;
}

function buildUpdatedToolRow(
  existing: ToolCallActivity | null,
  type: string,
  callId: string,
  toolName: string,
  evt: AguiSseEvent,
): ToolCallActivity {
  const resolvedName = existing?.toolName || toolName;
  if (type === 'TOOL_CALL_START') {
    return existing ?? { id: callId, toolName: resolvedName, argsText: '', status: 'running' };
  }
  if (type === 'TOOL_CALL_ARGS') {
    return {
      id: callId,
      toolName: resolvedName,
      argsText: (existing?.argsText ?? '') + strField(evt, 'delta'),
      status: 'running',
    };
  }
  return {
    id: callId,
    toolName: resolvedName,
    argsText: existing?.argsText || '{}',
    status: evt.isError ? 'error' : 'complete',
    outputText: strField(evt, 'content') || strField(evt, 'delta'),
    durationMs: numField(evt, 'durationMs'),
  };
}

function applyReasoningEvent(turn: ChatTurn, type: string, evt: AguiSseEvent): ChatTurn {
  const delta = strField(evt, 'delta');
  const isEnd = type.endsWith('_END');
  if (!delta && !isEnd) {
    return turn;
  }
  const { parts, tracePart, traceIdx } = ensureOpenTracePart(turn);
  tracePart.reasoning = {
    id: tracePart.reasoning?.id ?? `reason-${turn.id}`,
    text: (tracePart.reasoning?.text ?? '') + delta,
    isStreaming: !isEnd,
  };
  parts[traceIdx] = tracePart;
  return { ...turn, parts };
}

function ensureOpenTracePart(turn: ChatTurn): {
  parts: TurnPart[];
  tracePart: Extract<TurnPart, { kind: 'trace' }>;
  traceIdx: number;
} {
  const parts = [...turn.parts];
  const lastIdx = parts.length - 1;
  if (lastIdx >= 0 && parts[lastIdx].kind === 'trace') {
    const cur = parts[lastIdx] as Extract<TurnPart, { kind: 'trace' }>;
    return { parts, tracePart: { ...cur, tools: [...cur.tools] }, traceIdx: lastIdx };
  }
  const created: Extract<TurnPart, { kind: 'trace' }> = {
    kind: 'trace',
    id: `trace-${turn.id}-${parts.length}`,
    tools: [],
    reasoning: null,
  };
  parts.push(created);
  return { parts, tracePart: created, traceIdx: parts.length - 1 };
}

function appendAssistantText(turn: ChatTurn, delta: string): ChatTurn {
  if (!delta) {
    return turn;
  }
  const parts = [...turn.parts];
  const last = parts[parts.length - 1];
  if (last && last.kind === 'text') {
    parts[parts.length - 1] = { ...last, text: last.text + delta };
  } else {
    parts.push({ kind: 'text', id: `text-${turn.id}-${parts.length}`, text: delta });
  }
  return { ...turn, parts };
}

function applyCustomEvent(turn: ChatTurn, evt: AguiSseEvent): ChatTurn {
  if (strField(evt, 'name') !== 'MESSAGE_SAVED') {
    return turn;
  }
  const val = evt.value;
  if (!val || typeof val !== 'object') {
    return turn;
  }
  const mid = (val as Record<string, unknown>).messageId;
  return mid !== undefined && mid !== null && String(mid) !== ''
    ? { ...turn, backendMessageId: String(mid) }
    : turn;
}

function finalizeTurn(turn: ChatTurn): ChatTurn {
  const parts = turn.parts.map((part): TurnPart => {
    if (part.kind !== 'trace') {
      return part;
    }
    const tools = part.tools.map((t): ToolCallActivity =>
      t.status === 'running' ? { ...t, status: 'complete', outputText: '', durationMs: 0 } : t,
    );
    const reasoning = part.reasoning ? { ...part.reasoning, isStreaming: false } : null;
    return { ...part, tools, reasoning };
  });
  return { ...turn, parts, isStreaming: false };
}
