import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createAiSession,
  deleteAiSession,
  deleteAiSessionMessages,
  getAiMessagePage,
  getAiSessionPage,
  getIncidentAnalysisStatus,
  submitIncidentAnalysis,
  updateAiSession,
  type ChatFeedbackType,
  type IAiMessage,
  type IAiSession,
} from '@/services/customAi';
import { streamAguiSse } from './sse';
import { applyAguiEventToTurn } from './turnReducer';
import type { ChatTurn, DetectedPageContext, FeedbackMap, SendPromptEventDetail } from './types';

const SESSION_TITLE_MAX_LEN = 18;

export interface SendOverrideOptions {
  msgType?: string;
  incidentId?: string;
  includePageContext?: boolean;
}

function buildSessionTitle(content: string): string {
  const clean = content.trim().replace(/\s+/g, ' ');
  if (!clean) return '新排障会话';
  return clean.length > SESSION_TITLE_MAX_LEN ? `${clean.slice(0, SESSION_TITLE_MAX_LEN)}…` : clean;
}

function unwrapDataField<T>(raw: unknown): T | null {
  if (!raw || typeof raw !== 'object') return null;
  const rec = raw as Record<string, unknown>;
  return rec.data && typeof rec.data === 'object' ? (rec.data as T) : (raw as T);
}

function mapSavedMessagesToTurns(list: IAiMessage[]): ChatTurn[] {
  return [...list]
    .sort((a, b) => a.seqNo - b.seqNo)
    .map((m) => ({
      id: String(m.messageId ?? m.id),
      role: m.senderType === 'USER' ? 'user' : 'assistant',
      parts: [{ kind: 'text', id: `hist-${m.id}`, text: m.content || '' }],
      backendMessageId: m.senderType === 'AI' ? String(m.messageId ?? m.id) : '',
      isStreaming: false,
      hasError: false,
      createdAt: m.createdAt ? new Date(m.createdAt).getTime() : Date.now(),
    }));
}

function buildInitialTurnPair(content: string): { userTurn: ChatTurn; assistantTurn: ChatTurn } {
  const now = Date.now();
  const userTurnId = `user-${now}`;
  const assistantTurnId = `assistant-${now + 1}`;
  return {
    userTurn: {
      id: userTurnId,
      role: 'user',
      parts: [{ kind: 'text', id: `txt-${userTurnId}`, text: content }],
      backendMessageId: '',
      isStreaming: false,
      hasError: false,
      createdAt: now,
    },
    assistantTurn: {
      id: assistantTurnId,
      role: 'assistant',
      parts: [],
      backendMessageId: '',
      isStreaming: true,
      hasError: false,
      createdAt: now,
    },
  };
}

function useSessionCatalog(currentUser: string) {
  const [sessions, setSessions] = useState<IAiSession[]>([]);
  const [sessionsLoading, setSessionsLoading] = useState(false);

  const fetchSessions = useCallback(async () => {
    if (!currentUser) return;
    setSessionsLoading(true);
    try {
      const res = await getAiSessionPage({ cursor: 0, size: 50 });
      const list = unwrapDataField<{ list?: IAiSession[] }>(res)?.list;
      setSessions(Array.isArray(list) ? list : []);
    } catch (err) {
      console.warn('[Davis] fetch sessions failed', err);
      setSessions([]);
    } finally {
      setSessionsLoading(false);
    }
  }, [currentUser]);

  const renameSession = useCallback(
    async (sessionId: number, title: string) => {
      await updateAiSession({ sessionId, title, updateBy: currentUser });
      await fetchSessions();
    },
    [currentUser, fetchSessions],
  );

  return { sessions, sessionsLoading, fetchSessions, renameSession };
}

function useActiveThreadState(currentUser: string, fetchSessions: () => Promise<void>) {
  const [currentSessionId, setCurrentSessionId] = useState<number | null>(null);
  const [turns, setTurns] = useState<ChatTurn[]>([]);
  const [streaming, setStreaming] = useState(false);
  const [feedbackMap, setFeedbackMap] = useState<FeedbackMap>({});
  const sessionIdRef = useRef<number | null>(null);
  const hasTitledSessionRef = useRef(false);
  const abortRef = useRef<AbortController | null>(null);

  const stopStreaming = useCallback(() => {
    abortRef.current?.abort();
    abortRef.current = null;
    setStreaming(false);
    setTurns((prev) => prev.map((t) => (t.isStreaming ? { ...t, isStreaming: false } : t)));
  }, []);

  const resetThread = useCallback(
    (sid: number | null, titled: boolean) => {
      stopStreaming();
      sessionIdRef.current = sid;
      hasTitledSessionRef.current = titled;
      setCurrentSessionId(sid);
      setFeedbackMap({});
    },
    [stopStreaming],
  );

  const startNewSession = useCallback(() => {
    resetThread(null, false);
    setTurns([]);
  }, [resetThread]);

  const loadSessionMessages = useCallback(
    async (sid: number) => {
      resetThread(sid, true);
      setTurns(mapSavedMessagesToTurns(await fetchSessionMessagesSafe(sid)));
    },
    [resetThread],
  );

  const ensureSessionId = useCallback(
    (firstPrompt: string) =>
      allocateOrReuseSession({ firstPrompt, currentUser, sessionIdRef, hasTitledSessionRef, setCurrentSessionId, fetchSessions }),
    [currentUser, fetchSessions],
  );

  return {
    currentSessionId, turns, setTurns, streaming, setStreaming, feedbackMap, setFeedbackMap,
    sessionIdRef, abortRef, stopStreaming, startNewSession, loadSessionMessages, ensureSessionId,
  };
}

type ActiveThread = ReturnType<typeof useActiveThreadState>;

async function dispatchPromptTurn(params: {
  content: string;
  currentUser: string;
  activeContext: DetectedPageContext | null;
  thread: ActiveThread;
  fetchSessions: () => Promise<void>;
  overrideOpts?: SendOverrideOptions;
}) {
  const { content, currentUser, activeContext, thread, fetchSessions, overrideOpts } = params;
  const { userTurn, assistantTurn } = buildInitialTurnPair(content);
  thread.setTurns((prev) => [...prev, userTurn, assistantTurn]);
  thread.setStreaming(true);
  const controller = new AbortController();
  thread.abortRef.current = controller;
  await runStreamingRequest({
    content, currentUser, activeContext, overrideOpts, assistantTurnId: assistantTurn.id,
    controller, ensureSessionId: thread.ensureSessionId, setTurns: thread.setTurns,
    onCompleted: () => void fetchSessions(),
  });
  if (thread.abortRef.current === controller) thread.abortRef.current = null;
  thread.setStreaming(false);
}

export function useDavisWorkspace(currentUser: string, activeContext: DetectedPageContext | null) {
  const [open, setOpen] = useState(false);
  const catalog = useSessionCatalog(currentUser);
  const thread = useActiveThreadState(currentUser, catalog.fetchSessions);

  const sendPrompt = useCallback(
    async (rawPrompt: string, overrideOpts?: SendOverrideOptions) => {
      const content = rawPrompt.trim();
      if (!content || thread.streaming) return;
      await dispatchPromptTurn({ content, currentUser, activeContext, thread, fetchSessions: catalog.fetchSessions, overrideOpts });
    },
    [activeContext, catalog.fetchSessions, currentUser, thread],
  );

  const removeSession = useCallback(
    async (sessionId: number) => {
      await deleteAiSessionMessages(sessionId).catch((err) => console.warn('[Davis] delete messages', err));
      await deleteAiSession({ sessionId });
      if (thread.sessionIdRef.current === sessionId) thread.startNewSession();
      await catalog.fetchSessions();
    },
    [catalog, thread],
  );

  const recordFeedback = useCallback(
    (mid: string, type: ChatFeedbackType) => thread.setFeedbackMap((prev) => ({ ...prev, [mid]: type })),
    [thread],
  );

  useEffect(() => {
    if (open) void catalog.fetchSessions();
  }, [open, catalog.fetchSessions]);

  useExternalSendPromptListener({ setOpen, loadSessionMessages: thread.loadSessionMessages, startNewSession: thread.startNewSession, sendPrompt });

  return {
    open, setOpen, ...catalog, currentSessionId: thread.currentSessionId, turns: thread.turns,
    streaming: thread.streaming, feedbackMap: thread.feedbackMap, selectSession: thread.loadSessionMessages,
    startNewSession: thread.startNewSession, sendPrompt, stopStreaming: thread.stopStreaming, removeSession, recordFeedback,
  };
}

async function fetchSessionMessagesSafe(sessionId: number): Promise<IAiMessage[]> {
  try {
    const res = await getAiMessagePage({ sessionId, cursor: 0, size: 200 });
    const list = unwrapDataField<{ list?: IAiMessage[] }>(res)?.list;
    return Array.isArray(list) ? list : [];
  } catch (err) {
    console.warn('[Davis] load session messages failed', err);
    return [];
  }
}

async function allocateOrReuseSession(params: {
  firstPrompt: string;
  currentUser: string;
  sessionIdRef: React.MutableRefObject<number | null>;
  hasTitledSessionRef: React.MutableRefObject<boolean>;
  setCurrentSessionId: (sid: number) => void;
  fetchSessions: () => Promise<void>;
}): Promise<number> {
  let sid = params.sessionIdRef.current;
  if (!sid) {
    const created = await createAiSession({ createdBy: params.currentUser });
    sid = unwrapDataField<{ sessionId?: number }>(created)?.sessionId ?? null;
    if (!sid) throw new Error('未获取到有效会话 ID');
    params.sessionIdRef.current = sid;
    params.setCurrentSessionId(sid);
  }
  if (!params.hasTitledSessionRef.current) {
    params.hasTitledSessionRef.current = true;
    void updateAiSession({ sessionId: sid, title: buildSessionTitle(params.firstPrompt), updateBy: params.currentUser })
      .then(() => params.fetchSessions())
      .catch((err) => console.warn('[Davis] update title failed', err));
  }
  return sid;
}

async function runStreamingRequest(params: {
  content: string;
  currentUser: string;
  activeContext: DetectedPageContext | null;
  overrideOpts?: SendOverrideOptions;
  assistantTurnId: string;
  controller: AbortController;
  ensureSessionId: (prompt: string) => Promise<number>;
  setTurns: React.Dispatch<React.SetStateAction<ChatTurn[]>>;
  onCompleted: () => void;
}) {
  try {
    const sid = await params.ensureSessionId(params.content);
    const body = buildAskRequestBody(sid, params.currentUser, params.content, params.activeContext, params.overrideOpts);
    await streamAguiSse('/api/observation/ai/chat/ask', body, {
      signal: params.controller.signal,
      onEvent: (evt) => {
        params.setTurns((prev) => prev.map((t) => (t.id === params.assistantTurnId ? applyAguiEventToTurn(t, evt) : t)));
      },
    });
    params.onCompleted();
  } catch (err) {
    if (!params.controller.signal.aborted) {
      const errMsg = err instanceof Error ? err.message : '请求失败';
      params.setTurns((prev) =>
        prev.map((t) =>
          t.id === params.assistantTurnId
            ? { ...t, parts: [...t.parts, { kind: 'text', id: `err-${t.id}`, text: `> ⚠️ ${errMsg}` }], isStreaming: false, hasError: true }
            : t,
        ),
      );
    }
  } finally {
    params.setTurns((prev) => prev.map((t) => (t.id === params.assistantTurnId ? { ...t, isStreaming: false } : t)));
  }
}

function buildAskRequestBody(
  sessionId: number,
  sender: string,
  content: string,
  activeContext: DetectedPageContext | null,
  opts?: SendOverrideOptions,
): Record<string, unknown> {
  const body: Record<string, unknown> = { sessionId, sender, content };
  if (opts?.msgType) body.msgType = opts.msgType;
  const ext: Record<string, unknown> = {};
  if (opts?.incidentId) ext.incidentId = opts.incidentId;
  if (opts?.includePageContext !== false && activeContext) ext.pageContext = activeContext.payload;
  if (Object.keys(ext).length > 0) body.ext = ext;
  return body;
}

function useExternalSendPromptListener(actions: {
  setOpen: (open: boolean) => void;
  loadSessionMessages: (sid: number) => Promise<void>;
  startNewSession: () => void;
  sendPrompt: (prompt: string, opts?: SendOverrideOptions) => Promise<void>;
}) {
  const { setOpen, loadSessionMessages, startNewSession, sendPrompt } = actions;
  useEffect(() => {
    const onExternal = async (e: Event) => {
      const detail = (e as CustomEvent<SendPromptEventDetail>).detail;
      if (!detail) return;
      setOpen(true);
      await handleExternalIncidentDispatch(detail, { loadSessionMessages, startNewSession, sendPrompt });
    };
    window.addEventListener('customai:sendPrompt', onExternal as EventListener);
    return () => window.removeEventListener('customai:sendPrompt', onExternal as EventListener);
  }, [loadSessionMessages, sendPrompt, setOpen, startNewSession]);
}

async function resolveIncidentActionType(incidentId?: string): Promise<string> {
  if (!incidentId) return '';
  try {
    const statusRes = await getIncidentAnalysisStatus({ incidentId });
    return unwrapDataField<{ actionType?: string }>(statusRes)?.actionType || '';
  } catch (err) {
    console.warn('[Davis] query incident status failed', err);
    return '';
  }
}

function parseLinkSessionId(raw?: number | string): number | null {
  if (raw === undefined || raw === '') return null;
  const parsed = Number(raw);
  return Number.isNaN(parsed) ? null : parsed;
}

async function loadSubmittedIncidentReport(
  incidentId: string | undefined,
  fromLink: boolean | undefined,
  loadSessionMessages: (sid: number) => Promise<void>,
) {
  if (fromLink || !incidentId) return;
  const subRes = await submitIncidentAnalysis({ incidentId });
  const sid = unwrapDataField<{ sessionId?: number }>(subRes)?.sessionId;
  if (sid) await loadSessionMessages(sid);
}

async function handleExternalIncidentDispatch(
  detail: SendPromptEventDetail,
  actions: {
    loadSessionMessages: (sid: number) => Promise<void>;
    startNewSession: () => void;
    sendPrompt: (prompt: string, opts?: SendOverrideOptions) => Promise<void>;
  },
) {
  const linkSid = parseLinkSessionId(detail.sessionId);
  if (linkSid !== null) {
    await actions.loadSessionMessages(linkSid);
  }

  const actionType = await resolveIncidentActionType(detail.incidentId);
  if (actionType === 'VIEW_RESULT') {
    await loadSubmittedIncidentReport(detail.incidentId, detail.fromLink, actions.loadSessionMessages);
    return;
  }

  if (actionType === 'NORMAL_CHAT' || linkSid === null) {
    actions.startNewSession();
  }
  if (detail.prompt) {
    const msgType = actionType === 'ATTACH_STREAM' ? 'ATTACH_STREAM' : undefined;
    await actions.sendPrompt(detail.prompt, { msgType, incidentId: detail.incidentId });
  }
}
