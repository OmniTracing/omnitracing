import request from '@/utils/request';
import { RequestMethod } from '@/store/common';

/**
 * CustomAi 智能体：会话 & 消息记录相关接口
 * 后端接口来自 YAPI: OmniTracing OpenAPI
 * 均为 Java 侧接口(alerthub 网关),响应结构 { code, message, data },由 request 拦截器解包 data
 */

/** 会话对象 */
export interface IAiSession {
  id: number;
  sessionId: number;
  title: string;
  createdBy: string;
  updatedBy?: string;
  createdAt: string;
  updatedAt: string;
  isDeleted?: number;
}

/** 消息对象 */
export interface IAiMessage {
  id: number;
  messageId: number;
  sessionId: number;
  /** USER / AI */
  senderType: 'USER' | 'AI';
  /** 用户发送时为用户名,AI 发送时为 Knot */
  sender: string;
  /** 线程内消息序号 */
  seqNo: number;
  /** 消息正文 */
  content: string;
  createdAt: string;
  updatedAt: string;
  isDeleted?: number;
}

/** 通用游标分页返回 */
export interface ICursorPage<T> {
  list: T[];
  nextCursor: number | null;
  hasMore: boolean;
}

/** 1. 游标分页查询指定创建人的会话列表 */
export const getAiSessionPage = (params: { cursor?: number; size?: number }) => {
  return request<ICursorPage<IAiSession>>(`/api/observation/ai/measure/relation/page`, {
    method: RequestMethod.Get,
    params: {
      cursor: 0,
      size: 20,
      ...params,
    },
  });
};

/**
 * 1.1 创建新会话(YAPI 277688)
 * 在用户发起首次提问前调用,拿到 sessionId 后再进入 /chat/ask SSE 流
 */
export const createAiSession = (data: { createdBy: string }) => {
  return request<IAiSession>(`/api/observation/ai/measure/relation/create`, {
    method: RequestMethod.Post,
    data,
  });
};

/** 2. 保存消息记录(messageId 由后端自动生成) */
export const saveAiMessage = (data: { sessionId: number; senderType: 'USER' | 'AI'; sender: string; seqNo: number; content: string }) => {
  return request<IAiMessage>(`/api/observation/ai/measure/record/save`, {
    method: RequestMethod.Post,
    data,
  });
};

/** 3. 游标分页查询指定会话下的消息列表 */
export const getAiMessagePage = (params: { sessionId: number; cursor?: number; size?: number }) => {
  return request<ICursorPage<IAiMessage>>(`/api/observation/ai/measure/record/page`, {
    method: RequestMethod.Get,
    params: {
      cursor: 0,
      size: 100,
      ...params,
    },
  });
};

/** 4. 逻辑删除单条消息 */
export const deleteAiMessage = (messageId: number) => {
  return request(`/api/observation/ai/measure/record/${messageId}`, {
    method: RequestMethod.Delete,
  });
};

/** 5. 逻辑删除指定会话下的所有消息 */
export const deleteAiSessionMessages = (sessionId: number) => {
  return request(`/api/observation/ai/measure/record/session/${sessionId}`, {
    method: RequestMethod.Delete,
  });
};

export const deleteAiSession = (data: { sessionId: number }) => {
  return request<IAiSession>(`/api/observation/ai/measure/relation/delete`, {
    method: RequestMethod.Post,
    data,
  });
};

/**
 * 6. 更新会话信息(重命名会话标题)
 * 若后端接口路径不一致,请在这里对齐 YAPI 定义
 */
export const updateAiSession = (data: { sessionId: number; title: string; updateBy?: string }) => {
  return request<IAiSession>(`/api/observation/ai/measure/relation/updateTitle`, {
    method: RequestMethod.Post,
    data,
  });
};

/**
 * 7. 查询故障分析状态(YAPI 277716)
 * 前端根据返回的 actionType 决定后续行为:
 * - VIEW_RESULT   -> 调用消息查询接口(查看历史结论)
 * - WATCH_STREAM  -> 建立 SSE 连接观看实时分析
 * - NEW_CHAT      -> 发起新会话,用户自行提问(不走 Kafka 链路)
 */
export interface IIncidentAnalysisStatus {
  incidentId?: string;
  actionType?: 'VIEW_RESULT' | 'WATCH_STREAM' | 'NEW_CHAT';
  conversationId?: string;
  traceId?: string;
}

export const getIncidentAnalysisStatus = (params: { incidentId: string }) => {
  return request<IIncidentAnalysisStatus>(`/api/observation/ai/incident/analysis/status`, {
    method: RequestMethod.Get,
    params,
  });
};

/**
 * 8. 提交诊断分析报告到对话记录中(YAPI 277934)
 * 场景:非链接触发(fromLink=false)且 status 返回 VIEW_RESULT 时,
 * 需要先把已有诊断报告 submit 到一次会话中,再基于返回的 sessionId 加载消息列表
 * 返回 data.sessionId,前端用其后续建立 SSE 连接或查询消息
 */
export interface IIncidentAnalysisSubmit {
  sessionId?: number;
}

export const submitIncidentAnalysis = (data: { incidentId: string }) => {
  return request<IIncidentAnalysisSubmit>(`/api/observation/ai/incident/analysis/submit`, {
    method: RequestMethod.Post,
    data,
  });
};

/**
 * 9. 提交对话反馈(YAPI 277922)
 * 相同用户对相同消息采用 upsert 语义,仅保留最新反馈,并返回最新统计。
 * - feedbackType:LIKE 点赞 / DISLIKE 点踩
 * - feedbackContent:反馈文本(点踩场景建议填写)
 * - feedbackUser:反馈用户标识,通常为用户名
 */
export type ChatFeedbackType = 'LIKE' | 'DISLIKE';

export interface IChatFeedbackStats {
  likeCount?: number;
  dislikeCount?: number;
}

export const submitChatFeedback = (data: {
  messageId: string;
  sessionId: number;
  feedbackType: ChatFeedbackType;
  feedbackContent?: string;
  feedbackUser: string;
}) => {
  return request<IChatFeedbackStats>(`/api/observation/ai/chat/feedback`, {
    method: RequestMethod.Post,
    data,
  });
};
