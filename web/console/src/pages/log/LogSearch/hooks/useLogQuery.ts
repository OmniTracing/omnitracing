import { useState, useCallback, useRef, useEffect } from 'react';
import { message } from 'antd';
import { timeRangeUnix } from '@/components/TimeRangePicker';
import { queryLogsWithAbort } from '@/services/log';
import type { LogEntry, LogFilter, LogQueryParams } from '../types';
import { DEFAULT_LOG_LIMIT } from '../constants';
import { buildLogQuery } from '../utils';

interface UseLogQueryOptions {
  filter: LogFilter;
  sortType?: number;
}

interface UseLogQueryResult {
  logs: LogEntry[];
  loading: boolean;
  refreshing: boolean;
  hasMore: boolean;
  query: (queryStr: string) => Promise<void>;
  loadMore: (queryStr: string) => Promise<void>;
  reset: () => void;
}

export const useLogQuery = ({ filter, sortType }: UseLogQueryOptions): UseLogQueryResult => {
  const [logs, setLogs] = useState<LogEntry[]>([]);
  const [loading, setLoading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [hasMore, setHasMore] = useState(false);
  const [offset, setOffset] = useState(0);

  // 用于存储当前查询的时间范围，确保滚动加载时时间范围一致
  const currentQueryRangeRef = useRef<{ start: number; end: number } | null>(null);

  // 用于取消请求
  const abortControllerRef = useRef<AbortController | null>(null);

  // 组件卸载时取消请求
  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  // 构建查询参数
  const buildParams = useCallback(
    (queryStr: string, currentOffset: number, timeRange?: { start: number; end: number }): LogQueryParams => {
      /**
       * query 参数格式: 空格分隔的键值对字符串（非 JSON）
       * 示例: `_msg: DUBBO_INVOKE service.name: "auth-service" service.namespace: "uat"`
       * 格式: `字段名: 值` 或 `字段名: "带引号的值"`
       */
      // 使用通用函数构建查询语句
      const fullQuery = buildLogQuery(filter, queryStr);

      if (timeRange) {
        return {
          query: fullQuery,
          start: timeRange.start,
          end: timeRange.end,
          limit: DEFAULT_LOG_LIMIT,
          offset: currentOffset,
          sortType,
        };
      }

      // 转换时间范围为 Unix 时间戳（毫秒）
      if (!filter.range) {
        console.warn('filter.range is undefined, using default time range');
        const now = Date.now();
        return {
          query: fullQuery,
          start: now - 3600000, // 1 hour ago
          end: now,
          limit: DEFAULT_LOG_LIMIT,
          offset: currentOffset,
          sortType,
        };
      }

      const { start, end } = timeRangeUnix({
        start: filter.range.start as any,
        end: filter.range.end as any,
      });

      return {
        query: fullQuery,
        start: start * 1000,
        end: end * 1000,
        limit: DEFAULT_LOG_LIMIT,
        offset: currentOffset,
        sortType,
      };
    },
    [filter, sortType],
  );

  // 执行查询
  const query = useCallback(
    async (queryStr: string) => {
      // 取消之前的请求
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      // 重置状态
      setOffset(0);
      setLoading(true);
      setRefreshing(true);

      try {
        const params = buildParams(queryStr, 0);
        // 锁定时间范围
        currentQueryRangeRef.current = { start: params.start, end: params.end };

        const result = await queryLogsWithAbort(params, controller.signal);

        // 请求被取消时静默返回，不更新状态（新请求会接管）
        if (controller.signal.aborted) {
          return;
        }

        setLogs(result.logs);
        setHasMore(result.hasMore);
        setOffset(result.logs.length);
      } catch (error) {
        if ((error as Error).name === 'AbortError') {
          // 请求被取消，不重置 loading 状态（新请求会接管）
          return;
        }
        console.error('查询日志失败:', error);
        message.error('查询失败，请稍后重试');
      } finally {
        // 仅当当前请求未被取消时才重置 loading 状态
        // 避免被 abort 的请求覆盖新请求的 loading 状态
        if (!controller.signal.aborted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [buildParams],
  );

  // 加载更多
  const loadMore = useCallback(
    async (queryStr: string) => {
      if (loading || !hasMore) return;

      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;

      setLoading(true);

      try {
        const params = buildParams(queryStr, offset, currentQueryRangeRef.current || undefined);
        const result = await queryLogsWithAbort(params, controller.signal);

        // 请求被取消时静默返回，不更新状态（新请求会接管）
        if (controller.signal.aborted) {
          return;
        }

        setLogs((prev) => [...prev, ...result.logs]);
        setHasMore(result.hasMore);
        setOffset((prev) => prev + result.logs.length);
      } catch (error) {
        if ((error as Error).name === 'AbortError') {
          return;
        }
        console.error('加载更多日志失败:', error);
        message.error('加载失败，请稍后重试');
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    },
    [buildParams, loading, hasMore, offset],
  );

  // 重置状态
  const reset = useCallback(() => {
    abortControllerRef.current?.abort();
    setLogs([]);
    setLoading(false);
    setHasMore(false);
    setOffset(0);
    currentQueryRangeRef.current = null;
  }, []);

  return {
    logs,
    loading,
    refreshing,
    hasMore,
    query,
    loadMore,
    reset,
  };
};
