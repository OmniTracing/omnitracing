import { useState, useEffect, useCallback, useRef } from 'react';
import { getLogStreams } from '@/services/log';
import type { LogFilter } from '../types';

interface UseLogStreamsOptions {
  filter: LogFilter;
}

interface UseLogStreamsResult {
  streams: string[];
  loading: boolean;
  reload: () => Promise<void>;
}

export const useLogStreams = ({ filter }: UseLogStreamsOptions): UseLogStreamsResult => {
  const [streams, setStreams] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);
  const loadingRef = useRef(false);

  const loadStreams = useCallback(async () => {
    const { service_name, namespace, range } = filter;

    if (!service_name || !namespace || !range) {
      return;
    }

    if (loadingRef.current) {
      return;
    }
    loadingRef.current = true;
    setLoading(true);

    try {
      const query = `service.name:"${service_name}" service.namespace:"${namespace}"`;
      const now = new Date().getTime();

      const res = await getLogStreams({
        query,
        start: now - 5 * 60 * 1000,
        end: now,
      });

      // 兼容不同的返回结构
      const data = res.data?.values;
      if (Array.isArray(data)) {
        setStreams(data);
      } else {
        setStreams([]);
      }
    } catch (error) {
      console.error('加载日志流失败:', error);
    } finally {
      setLoading(false);
      loadingRef.current = false;
    }
  }, [filter.service_name, filter.namespace, filter.range]);

  useEffect(() => {
    loadStreams();
  }, [loadStreams]);

  return {
    streams,
    loading,
    reload: loadStreams,
  };
};
