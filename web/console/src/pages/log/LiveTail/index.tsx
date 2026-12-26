import React, { useState, useRef, useEffect, useCallback, useMemo } from 'react';
import { Button, Space, message, Select } from 'antd';
import { PlayCircleOutlined, PauseCircleOutlined } from '@ant-design/icons';
import LogList from '../LogSearch/components/LogList';
import QueryBuilder from '../LogSearch/components/QueryBuilder';
import { useFieldConfig } from '../LogSearch/hooks/useFieldConfig';
import { buildLogQuery, buildFieldFilter } from '../LogSearch/utils';
import { LogFilter, LogEntry, LogQueryStreamItem } from '../LogSearch/types';
import { getAuthHeaders } from '@/services/log';
import styles from './index.module.less';

interface LiveTailProps {
  filter: LogFilter;
  active?: boolean;
  /** 前端/后端日志区分：frontend 取 fe_service_name，backend 取 service_name */
  feType?: 'frontend' | 'backend';
}

const LiveTail: React.FC<LiveTailProps> = ({ filter, active = false, feType = 'backend' }) => {
  // 前端日志取 fe_service_name，后端日志取 service_name（参考 LogSearch）
  const serviceName = useMemo(() => {
    return feType === 'frontend' ? filter.fe_service_name || '' : filter.service_name;
  }, [feType, filter.fe_service_name, filter.service_name]);

  // 归一化 filter：保证传给子 hooks 的 service_name 字段是正确值
  const normalizedFilter = useMemo(
    () => ({
      ...filter,
      service_name: serviceName,
    }),
    [filter, serviceName],
  );

  const [query, setQuery] = useState('');
  const [timeRange, setTimeRange] = useState('now');
  const [logs, setLogs] = useState<LogEntry[]>([]);
  const [isTailing, setIsTailing] = useState(false);
  const [logRate, setLogRate] = useState(0);
  const isTailingRef = useRef(false);
  const abortControllerRef = useRef<AbortController | null>(null);
  const lastLogTimeRef = useRef<number>(Date.now());
  const logCountRef = useRef(0);
  const { selectedFields, allFields, getFieldValuesAsync } = useFieldConfig({ filter: normalizedFilter });
  const queryRef = useRef(query);

  useEffect(() => {
    queryRef.current = query;
  }, [query]);

  useEffect(() => {
    const timer = setInterval(() => {
      if (isTailingRef.current) {
        setLogRate(logCountRef.current);
        logCountRef.current = 0;
      } else {
        setLogRate(0);
        logCountRef.current = 0;
      }
    }, 1000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    return () => {
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
      }
    };
  }, []);

  const handleStop = useCallback(() => {
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
      abortControllerRef.current = null;
    }
    isTailingRef.current = false;
    setIsTailing(false);
  }, []);

  // 当 filter 变化时，重置状态
  useEffect(() => {
    setLogs([]);
    handleStop();
    lastLogTimeRef.current = Date.now();
  }, [normalizedFilter, handleStop]);

  const startTailing = useCallback(
    async (startTime: number, keepLogs: boolean) => {
      if (isTailingRef.current) return;

      // 必填字段检查
      if (!normalizedFilter.service_name || !normalizedFilter.namespace) {
        message.warning('请先选择服务和命名空间');
        return;
      }

      console.log('Start live tail', startTime);

      if (!keepLogs) {
        setLogs([]);
      }

      isTailingRef.current = true;
      setIsTailing(true);
      const controller = new AbortController();
      abortControllerRef.current = controller;

      try {
        const fullQuery = buildLogQuery(normalizedFilter, queryRef.current);
        const params = {
          query: fullQuery,
          limit: 100,
          start: startTime,
        };

        const response = await fetch('/api/n9e/log/tail', {
          method: 'POST',
          headers: getAuthHeaders(),
          body: JSON.stringify(params),
          signal: controller.signal,
        });

        if (!response.ok) {
          throw new Error(`HTTP error! status: ${response.status}`);
        }

        const reader = response.body?.getReader();
        if (!reader) return;

        const decoder = new TextDecoder();
        let buffer = '';

        while (true) {
          const { done, value } = await reader.read();
          if (done) break;

          const chunk = decoder.decode(value, { stream: true });
          buffer += chunk;
          const lines = buffer.split('\n');
          buffer = lines.pop() || '';

          const newLogs: LogEntry[] = [];
          for (const line of lines) {
            if (!line.trim()) continue;
            try {
              const item = JSON.parse(line) as LogQueryStreamItem;
              if (item.log) {
                console.log('New log', item);
                newLogs.push({ ...item.log, idx: item.idx });
              }
            } catch (e) {
              console.error('Parse error', e);
            }
          }

          if (newLogs.length > 0) {
            logCountRef.current += newLogs.length;
            // 更新 lastLogTimeRef
            const lastLog = newLogs[newLogs.length - 1];
            if (lastLog._time) {
              const t = new Date(Number(lastLog._time)).getTime();
              if (!isNaN(t)) {
                lastLogTimeRef.current = t;
              }
            }

            // 新日志追加到列表尾部
            setLogs((prev) => {
              const updatedLogs = [...prev, ...newLogs];
              return updatedLogs.slice(-2000); // 保留最新的 2000 条
            });
          }
        }
      } catch (error: any) {
        if (error.name !== 'AbortError') {
          console.error('Live tail failed:', error);
          message.error('实时日志连接断开: ' + error.message);
        }
      } finally {
        if (abortControllerRef.current === controller) {
          isTailingRef.current = false;
          setIsTailing(false);
          abortControllerRef.current = null;
        }
      }
    },
    [normalizedFilter],
  );

  const handleRestart = useCallback(() => {
    let startTime = Date.now();
    switch (timeRange) {
      case '5m':
        startTime -= 5 * 60 * 1000;
        break;
      case '10m':
        startTime -= 10 * 60 * 1000;
        break;
      case '15m':
        startTime -= 15 * 60 * 1000;
        break;
      case '30m':
        startTime -= 30 * 60 * 1000;
        break;
      case '1h':
        startTime -= 60 * 60 * 1000;
        break;
      default:
        break;
    }

    if (isTailingRef.current) {
      handleStop();
      // 稍微延迟一下再开始，确保之前的请求被取消
      setTimeout(() => {
        startTailing(startTime, false);
      }, 100);
    } else {
      startTailing(startTime, false);
    }
  }, [handleStop, startTailing, timeRange]);

  const handleResume = useCallback(() => {
    startTailing(lastLogTimeRef.current, true);
  }, [startTailing]);

  useEffect(() => {
    if (active) {
      handleRestart();
    } else {
      handleStop();
    }
  }, [active, handleRestart, handleStop]);

  const handleAddFilter = useCallback((field: string, value: string) => {
    const newFilter = buildFieldFilter(field, value);

    setQuery((prev) => {
      if (!prev) return newFilter;
      return `${prev} AND ${newFilter}`;
    });
  }, []);

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <QueryBuilder
          query={query}
          onQueryChange={setQuery}
          onSearch={handleRestart}
          placeholder='输入查询语句，例如: severity:ERROR，按 Enter 开始/重启'
          allFields={allFields}
          getFieldValuesAsync={getFieldValuesAsync}
          className={styles.queryBuilder}
        />
        {isTailing && <span style={{ color: '#888', marginRight: 8 }}>{logRate} logs/s</span>}
        <Select
          value={timeRange}
          onChange={setTimeRange}
          style={{ width: 120, marginRight: 10 }}
          options={[
            { label: '当前时间', value: 'now' },
            { label: '5分钟前', value: '5m' },
            { label: '10分钟前', value: '10m' },
            { label: '15分钟前', value: '15m' },
            { label: '30分钟前', value: '30m' },
            { label: '1小时前', value: '1h' },
          ]}
        />
        <Space>
          <Button type='primary' icon={<PlayCircleOutlined />} onClick={handleRestart}>
            查询
          </Button>
          {isTailing ? (
            <Button danger icon={<PauseCircleOutlined />} onClick={handleStop}>
              暂停
            </Button>
          ) : (
            <Button icon={<PlayCircleOutlined />} onClick={handleResume}>
              恢复
            </Button>
          )}
        </Space>
      </div>
      <div className={styles.content}>
        <LogList
          logs={logs}
          selectedFields={selectedFields}
          query={query}
          loading={false}
          hasMore={true}
          onAddFilter={handleAddFilter}
          autoScrollToBottom={true}
          style={{ marginTop: 0 }}
          active={active}
        />
      </div>
    </div>
  );
};

export default LiveTail;
