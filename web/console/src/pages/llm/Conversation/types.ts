/** 与后端 storage/es/llmstore 的会话视图保持一致；时间为微秒字符串 */
export interface LLMMessage {
  role: 'user' | 'agent' | string;
  role_name: string;
  content: string;
  truncated?: boolean;
}

export interface LLMConversationTrace {
  id: string;
  duration: string;
  start_time: string;
  end_time: string;
  user_id: string;
  msgs: LLMMessage[];
  input_tokens: string;
  output_tokens: string;
  agent_id: string;
  agent_name: string;
  tags: Record<string, string>;
  cache_read_tokens: string;
  cache_creation_tokens: string;
  cached_input_tokens: string;
}

export interface LLMConversation {
  id: string;
  start_time: string;
  end_time: string;
  traces: LLMConversationTrace[];
  truncated?: boolean;
}

/** 列表行：先由会话检索得到 id，再由会话详情补全 detail */
export interface ConversationRow {
  id: string;
  loaded: boolean;
  detail?: LLMConversation;
}

export type ConversationStatus = 'all' | 'success' | 'error';
export type ConversationOrder = 'desc' | 'asc';

/** 左侧过滤器表单值 */
export interface ConversationSearchValues {
  conversation_id?: string;
  trace_id?: string;
  agent_id?: string;
  agent_name?: string;
  user_id?: string;
  input?: string;
  status?: ConversationStatus;
  time?: { start?: string; end?: string };
  tags?: { name: string; values: string[] }[];
  order?: ConversationOrder;
}

export interface ConversationScope {
  namespace: string;
  service_name: string;
  start_time: number;
  end_time: number;
}
