import { LOG_API, LOG_LEVEL_COLORS, FRONTEND_SEVERITY_COLORS } from '@/pages/log/LogSearch/constants';
import request from '@/utils/request';
import { RequestMethod } from '@/store/common';
import { AccessTokenKey } from '@/utils/constant';
import type { LogQueryParams, LogEntry, LogQueryStreamItem, FieldNameItem } from '@/pages/log/LogSearch/types';

export const getAuthHeaders = (): Record<string, string> => {
  const token = localStorage.getItem(AccessTokenKey);
  return token
    ? { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }
    : { 'Content-Type': 'application/json' };
};

/**
 * 解析 Stream 响应
 */
async function parseStreamResponse(
  reader: ReadableStreamDefaultReader<Uint8Array>,
  signal?: AbortSignal,
): Promise<{ logs: LogEntry[]; hasMore: boolean }> {
  const decoder = new TextDecoder();
  const logs: LogEntry[] = [];
  let buffer = '';
  let hasMore = false;

  try {
    while (true) {
      if (signal?.aborted) {
        // 静默处理 reader.cancel 的 promise，避免未捕获的 AbortError
        reader.cancel().catch(() => {});
        return { logs, hasMore };
      }

      const { done, value } = await reader.read();

      if (done) break;

      buffer += decoder.decode(value, { stream: true });

      // 按行分割，处理完整的 JSON 对象
      const lines = buffer.split('\n');
      buffer = lines.pop() || ''; // 保留不完整的最后一行

      for (const line of lines) {
        if (line.trim()) {
          try {
            const item: LogQueryStreamItem = JSON.parse(line);
            hasMore = item.hasMore ?? false;
            if (item.log) {
              // 将 idx 合并到 log 对象中
              logs.push({ ...item.log, idx: item.idx });
            }
          } catch (e) {
            console.warn('Failed to parse log line:', line);
          }
        }
      }
    }
  } catch (error: any) {
    // 请求被主动取消时静默返回已收集的结果，避免抛出未捕获的 AbortError
    if (signal?.aborted || error?.name === 'AbortError') {
      reader.cancel().catch(() => {});
      return { logs, hasMore };
    }
    throw error;
  }

  // 处理最后的 buffer
  if (buffer.trim()) {
    try {
      const item: LogQueryStreamItem = JSON.parse(buffer);
      hasMore = item.hasMore ?? false;
      if (item.log) {
        // 将 idx 合并到 log 对象中
        logs.push({ ...item.log, idx: item.idx });
      }
    } catch (e) {
      // ignore
    }
  }

  return { logs, hasMore };
}

/**
 * 查询日志列表 (Stream 响应处理)
 *
 * 接口返回 NDJSON Stream，每行是一个 JSON 对象
 * 请求方式: POST，参数通过 JSON 编码
 */
export async function queryLogs(params: LogQueryParams): Promise<{
  logs: LogEntry[];
  hasMore: boolean;
}> {
  const response = await fetch(LOG_API.QUERY, {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  const reader = response.body?.getReader();
  if (!reader) {
    throw new Error('No response body');
  }

  return parseStreamResponse(reader);
}

/**
 * 查询日志 (支持中断)
 * 请求方式: POST，参数通过 JSON 编码
 */
export async function queryLogsWithAbort(params: LogQueryParams, signal?: AbortSignal): Promise<{ logs: LogEntry[]; hasMore: boolean }> {
  try {
    const response = await fetch(LOG_API.QUERY, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(params),
      signal,
    });

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    const reader = response.body?.getReader();
    if (!reader) {
      throw new Error('No response body');
    }

    return await parseStreamResponse(reader, signal);
  } catch (error: any) {
    // 请求被主动取消（abort）时，静默返回空结果，不重新抛出 AbortError，
    // 避免产生未捕获的 Promise 拒绝（Uncaught (in promise) AbortError: signal is aborted without reason）
    if (signal?.aborted || error?.name === 'AbortError') {
      return { logs: [], hasMore: false };
    }
    throw error;
  }
}

/** 字段列表查询参数 */
interface FieldNamesParams {
  query: string;
  start: number;
  end: number;
}

/** 字段列表响应 */
interface FieldNamesResponse {
  code?: string;
  message?: string;
  success?: boolean;
  data?: {
    values?: FieldNameItem[];
  };
}

/**
 * 查询日志可用字段列表
 * POST /api/n9e/log/field_names
 */
export async function getFieldNames(params: FieldNamesParams): Promise<FieldNamesResponse> {
  const response = await fetch(LOG_API.FIELD_NAMES, {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  return response.json();
}

/** 直方图查询参数 */
interface HistogramParams {
  query: string;
  start: number;
  end: number;
  field?: string;
  step: number;
  /** 前端/后端日志区分：frontend 为前端监控，severity 颜色按 FRONTEND_SEVERITY_COLORS 区分 */
  feType?: 'frontend' | 'backend';
}

/** 直方图响应 Hit 项 */
interface HistogramHit {
  fields: { [key: string]: string }; // { severity: "DEBUG" } 或 {}
  timestamps: number[]; // 毫秒时间戳
  values: number[];
  total: number;
}

/** 直方图响应 */
interface HistogramResponse {
  code?: string;
  message?: string;
  success?: boolean;
  data?: {
    hits?: HistogramHit[];
  };
}

/** 直方图系列数据 */
interface HistogramSeries {
  name: string;
  data: [number, number][];
  color?: string;
}

/** 直方图完整数据 */
interface HistogramData {
  series: HistogramSeries[];
  isStacked: boolean;
  totalHits?: number;
}

/**
 * 转换直方图响应数据为系列格式
 * @param feType frontend 时 severity 颜色按 FRONTEND_SEVERITY_COLORS（前端监控错误类型）区分
 */
function transformHistogramData(response: HistogramResponse, feType: 'frontend' | 'backend' = 'backend'): HistogramData {
  const hits = response.data?.hits || [];

  // 计算总命中数：累加所有 hits 的 total
  const totalHits = hits.reduce((sum, hit) => sum + (hit.total || 0), 0);

  // 检测是否有 field 分组
  const hasField = hits.some((hit) => Object.keys(hit.fields).length > 0);

  if (!hasField || hits.length === 0) {
    // 简单柱状图：单系列
    const firstHit = hits[0];
    if (!firstHit) {
      return { series: [], isStacked: false, totalHits: 0 };
    }

    return {
      series: [
        {
          name: '日志数量',
          data: firstHit.timestamps.map((ts, i) => [ts, firstHit.values[i]]),
        },
      ],
      isStacked: false,
      totalHits,
    };
  }

  // 堆叠柱状图：多系列（按 severity 分组）
  return {
    series: hits.map((hit) => {
      const fieldValue = Object.values(hit.fields)[0] || 'Unknown';
      const severityKey = fieldValue?.toString().toUpperCase();
      // 前端监控日志的 severity 取值与后端不同，需按 FRONTEND_SEVERITY_COLORS 区分颜色
      const colorMap = feType === 'frontend' ? FRONTEND_SEVERITY_COLORS : LOG_LEVEL_COLORS;
      const color = colorMap[severityKey] || colorMap[fieldValue] || '#d9d9d9';

      return {
        name: fieldValue,
        data: hit.timestamps.map((ts, i) => [ts, hit.values[i]]),
        color,
      };
    }),
    isStacked: true,
    totalHits,
  };
}

/**
 * 查询日志趋势直方图数据
 * POST /api/n9e/log/hitstat
 */
export async function getLogHistogram(params: HistogramParams): Promise<{
  success: boolean;
  data: HistogramData;
  message?: string;
}> {
  try {
    const response = await fetch(LOG_API.HISTOGRAM, {
      method: 'POST',
      headers: getAuthHeaders(),
      body: JSON.stringify(params),
    });

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    const result: HistogramResponse = await response.json();

    console.log('📊 直方图原始响应:', result);
    const transformed = transformHistogramData(result, params.feType);
    console.log('📊 转换后数据:', transformed);

    return {
      success: result.success ?? true,
      data: transformed,
      message: result.message,
    };
  } catch (error: any) {
    return {
      success: false,
      data: { series: [], isStacked: false },
      message: error.message || '查询失败',
    };
  }
}

/** 字段值枚举查询参数 */
interface FieldValuesParams {
  query: string;
  start: number;
  end: number;
  field: string;
  limit: number;
}

/** 字段值枚举响应 */
interface FieldValuesResponse {
  code?: string;
  message?: string;
  success?: boolean;
  data?: {
    values?: { value: string; hits?: number }[];
  };
}

/**
 * 查询字段的所有取值
 * POST /api/n9e/log/field_values
 */
export async function getFieldValues(params: FieldValuesParams): Promise<FieldValuesResponse> {
  const response = await fetch(LOG_API.FIELD_VALUES, {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  return response.json();
}

interface StreamParams {
  query: string;
  start: number;
  end: number;
}

export const getLogStreams = function (data: StreamParams) {
  return request(`/api/n9e/log/streams`, {
    method: RequestMethod.Post,
    data,
  });
};

/** 日志聚类查询参数 */
export interface LogClusterParams {
  query: string;
  start: number;
  end: number;
  /** 下钻 tag 字段列表 */
  tags?: string[];
  /** 排序方向: asc | desc */
  order?: 'asc' | 'desc';
  page?: number;
  pageSize?: number;
}

/** 日志聚类条目 */
export interface LogClusterItem {
  /** 日志条数 */
  count: number;
  /** 代码位置 */
  location?: string;
  /** 日志模板 */
  template: string;
  /** 日志查询语句 */
  logQl?: string;
}

/**
 * 查询日志正文聚类会话
 * POST /api/n9e/log/init-session-key
 */
export async function getLogSessionKey(params: LogClusterParams): Promise<any> {
  const response = await fetch('/api/n9e/log/template/init_session_key', {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  return response.json();
}

export async function getLogSessionTotal(params: any): Promise<any> {
  const response = await fetch('/api/n9e/log/template/load_more', {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  return response.json();
}

/**
 * 查询日志正文聚类
 * POST /api/n9e/log/query-with-format
 */
export async function getLogSessionQuery(params: any): Promise<any> {
  const response = await fetch('/api/n9e/log/template/page', {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  return response.json();
}

export async function getLogTemplateField(params: any): Promise<any> {
  const response = await fetch('/api/n9e/log/template/field_values', {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(params),
  });

  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  return response.json();
}
