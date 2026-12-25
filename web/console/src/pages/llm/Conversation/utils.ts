import _ from 'lodash';
import { LLMConversation, LLMConversationTrace, ConversationSearchValues } from './types';

/** 微秒字符串 → 毫秒 */
export const usToMs = (us?: string): number => {
  const n = Number(us);
  return Number.isFinite(n) ? Math.floor(n / 1000) : 0;
};

export const spanMs = (start?: string, end?: string): number => {
  const s = usToMs(start);
  const e = usToMs(end);
  return e > s ? e - s : 0;
};

export const toNumber = (v?: string): number => {
  const n = Number(v);
  return Number.isFinite(n) ? n : 0;
};

/** 依据合并后的标签判断会话 Trace 是否出错（与后端状态检索口径一致） */
export const isTraceError = (trace: LLMConversationTrace): boolean => {
  const tags = trace.tags || {};
  return tags.error === 'true' || tags['otel.status_code'] === 'ERROR';
};

export const isConversationError = (conv: LLMConversation): boolean => conv.traces.some(isTraceError);

export const uniqueValues = (values: (string | undefined)[]): string[] => _.uniq(values.filter((v): v is string => !!v));

export const sumTokens = (conv: LLMConversation) =>
  conv.traces.reduce(
    (acc, t) => {
      acc.input += toNumber(t.input_tokens);
      acc.output += toNumber(t.output_tokens);
      return acc;
    },
    { input: 0, output: 0 },
  );

export const formatCount = (n: number): string => {
  if (n >= 1e6) return `${(n / 1e6).toFixed(1)}M`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(1)}K`;
  return String(n);
};

/** 从 OpenAI 风格的消息 JSON 中提取可读文本，解析失败时返回原文 */
const extractFromValue = (value: any): string => {
  if (value === null || value === undefined) return '';
  if (typeof value === 'string') return value;
  if (Array.isArray(value)) {
    return value
      .map((item) => extractFromValue(item))
      .filter(Boolean)
      .join('\n');
  }
  if (typeof value === 'object') {
    if (value.message) return extractFromValue(value.message);
    if (typeof value.content === 'string') return value.content;
    if (Array.isArray(value.content)) {
      return value.content
        .map((part) => (typeof part === 'string' ? part : part?.text || ''))
        .filter(Boolean)
        .join('\n');
    }
    if (typeof value.text === 'string') return value.text;
    return JSON.stringify(value);
  }
  return String(value);
};

export const extractMessageText = (content?: string): string => {
  if (!content) return '';
  const trimmed = content.trim();
  if (!(trimmed.startsWith('{') || trimmed.startsWith('['))) return content;
  try {
    return extractFromValue(JSON.parse(trimmed)) || content;
  } catch (e) {
    return content;
  }
};

/** 将表单值转换为会话检索请求参数，空值不下发 */
export const buildSearchParams = (values: ConversationSearchValues) => {
  const params: Record<string, any> = {
    status: values.status || 'all',
    order: values.order || 'desc',
  };
  (['conversation_id', 'trace_id', 'agent_id', 'agent_name', 'user_id', 'input'] as const).forEach((key) => {
    const v = values[key]?.trim();
    if (v) params[key] = v;
  });
  const tags = (values.tags || []).filter((t) => t?.name && t.values?.length);
  if (tags.length) params.tags = tags;
  const gte = Number(values.time?.start);
  const lte = Number(values.time?.end);
  if (values.time?.start && Number.isFinite(gte) && gte > 0) params.duration_gte = gte;
  if (values.time?.end && Number.isFinite(lte) && lte > 0) params.duration_lte = lte;
  return params;
};
