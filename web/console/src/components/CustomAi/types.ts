import type { ChatFeedbackType } from '@/services/customAi';

interface ToolCallBase {
  id: string;
  toolName: string;
  argsText: string;
}

export type ToolCallActivity =
  | (ToolCallBase & {
      status: 'running';
    })
  | (ToolCallBase & {
      status: 'complete';
      outputText: string;
      durationMs: number;
    })
  | (ToolCallBase & {
      status: 'error';
      outputText: string;
      durationMs: number;
    });

export interface ReasoningActivity {
  id: string;
  text: string;
  isStreaming: boolean;
}

export type TurnPart =
  | {
      kind: 'trace';
      id: string;
      tools: ToolCallActivity[];
      reasoning: ReasoningActivity | null;
    }
  | {
      kind: 'text';
      id: string;
      text: string;
    };

export interface ChatTurn {
  id: string;
  role: 'user' | 'assistant';
  parts: TurnPart[];
  backendMessageId: string;
  isStreaming: boolean;
  hasError: boolean;
  createdAt: number;
}

export type PageContextKind = 'incident' | 'service' | 'trace' | 'logs' | 'metrics' | 'frontend' | 'general';

export interface DetectedPageContext {
  signature: string;
  kind: PageContextKind;
  label: string;
  detail: string;
  payload: Record<string, string>;
}

export interface StarterSuggestion {
  title: string;
  description: string;
  prompt: string;
}

export interface SendPromptEventDetail {
  prompt: string;
  incidentId?: string;
  sessionId?: number | string;
  fromLink?: boolean;
}

export type FeedbackMap = Record<string, ChatFeedbackType>;
