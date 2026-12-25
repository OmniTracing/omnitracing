import React, { useRef, useCallback, useMemo, useState, useEffect, useContext } from 'react';
import VirtualList from 'rc-virtual-list';
import { Empty, Spin, Radio } from 'antd';
import { SortAscendingOutlined, SortDescendingOutlined } from '@ant-design/icons';
import LogItem from '@/pages/log/LogSearch/components/LogList/LogItem';
import ContextDrawer from '@/pages/log/LogSearch/components/ContextDrawer';
import FieldControl from '@/pages/log/LogSearch/components/FieldControl';
import type { LogEntry, LogFilter } from '@/pages/log/LogSearch/types';
import { extractKeywords } from '@/pages/log/LogSearch/utils';
import { useFieldConfig } from '@/pages/log/LogSearch/hooks/useFieldConfig';
import { SIDER_DEFAULT_FIELDS, DEFAULT_VISIBLE_FIELDS } from '@/pages/log/LogSearch/constants';
import { queryLogsWithAbort } from '@/services/log';
import { CommonStateContext } from '@/App';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import styles from './LogList.module.less';

/** 列表项预估高度（收起状态） */
const ITEM_HEIGHT = 32;
/** 滚动到底部触发加载的阈值 */
const SCROLL_THRESHOLD = 100;

/** 生成日志项唯一 key：使用 idx + _time */
const getLogKey = (log: LogEntry) => `${log.idx ?? ''}-${log._time ?? ''}`;

interface LogListProps {
  traceID?: string;
  traceStartTime?: number;
  traceEndTime?: number;
  /** 查询语句，用于提取高亮关键词 */
  query: string;
  loading?: boolean;
  hasMore?: boolean;
  onLoadMore?: () => void;
  /** 查看上下文回调 (Phase 7 实现) */
  onViewContext?: (log: LogEntry) => void;
  /** 查看 Trace 回调 (Phase 7 实现) */
  onViewTrace?: (traceId: string) => void;
  /** 日志数据变化回调，用于获取Trace Logs数据 */
  onLogsChange?: (logs: LogEntry[]) => void;
  /** 排序方式：1 倒序，0 升序 */
  sortType?: number;
  /** 排序变化回调 */
  onSortChange?: (val: number) => void;
  /** 是否显示左侧字段过滤面板，默认 false */
  showFieldControl?: boolean;
  /** 添加过滤条件回调 */
  onAddFilter?: (field: string, value: string) => void;
  showOperation?: boolean;
  /** 前端/后端日志展示模式 */
  feType?: 'frontend' | 'backend';
  /** 无论字段面板如何配置，都追加到摘要行展示的字段 */
  additionalVisibleFields?: string[];
}

const LogList: React.FC<LogListProps> = ({
  traceID,
  traceStartTime,
  traceEndTime,
  query,
  loading = false,
  hasMore = false,
  onLoadMore,
  onViewContext,
  onViewTrace,
  onLogsChange,
  sortType: propsSortType,
  onSortChange,
  showFieldControl = false,
  onAddFilter,
  showOperation = true,
  feType = 'backend',
  additionalVisibleFields = [],
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const loadingRef = useRef(false);
  const abortControllerRef = useRef<AbortController | null>(null);
  const { commonHeader } = useContext(CommonStateContext);
  const [logs, setLogs] = useState<LogEntry[]>([]);
  const [internalLoading, setInternalLoading] = useState(false);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [internalHasMore, setInternalHasMore] = useState(false);
  const [offset, setOffset] = useState(0);
  const [internalSortType, setInternalSortType] = useState(1); // 1: desc, 0: asc
  const [contextDrawerVisible, setContextDrawerVisible] = useState(false);
  const [currentContextLog, setCurrentContextLog] = useState<LogEntry | null>(null);

  // 统一使用 useFieldConfig 管理字段配置
  const {
    allFields: rawAllFields,
    selectedFields: rawSelectedFields,
    updateSelectedFields,
  } = useFieldConfig({
    filter: commonHeader,
    active: true,
  });

  const selectedFields = useMemo(() => {
    const fields = rawSelectedFields.length > 0 ? rawSelectedFields : DEFAULT_VISIBLE_FIELDS;
    return [...fields, ...additionalVisibleFields.filter((field) => !fields.includes(field))];
  }, [rawSelectedFields, additionalVisibleFields]);

  // 当接口返回为空时，使用默认字段作为兜底
  const allFields = useMemo(() => {
    if (rawAllFields.length > 0) return rawAllFields;
    return SIDER_DEFAULT_FIELDS.map((field) => ({ value: field, hits: 0 }));
  }, [rawAllFields]);

  const sortType = propsSortType !== undefined ? propsSortType : internalSortType;

  // 组件卸载时取消请求
  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  // 展开状态管理：存储已展开项的 key
  const [expandedKeys, setExpandedKeys] = useState<Set<string>>(new Set());

  // 获取日志数据
  const fetchLogs = useCallback(
    async (loadMore = false) => {
      // if (!traceID) return;

      if (loadMore && loadingRef.current) return;

      console.log('fetchLogs');

      if (!loadMore) {
        abortControllerRef.current?.abort();
        abortControllerRef.current = new AbortController();
        setIsRefreshing(true);
      }

      loadingRef.current = true;
      setInternalLoading(true);

      try {
        const currentOffset = loadMore ? offset : 0;
        const parseTime = parseRange(commonHeader.range);
        const start = moment(parseTime.start).valueOf() * 1000;
        const end = moment(parseTime.end).valueOf() * 1000;

        const params = {
          limit: 100,
          offset: currentOffset,
          start: Math.floor((traceStartTime || start) / 1000),
          end: Math.floor((traceEndTime || end) / 1000),
          query: query || `trace_id:${traceID}`,
          // query 由外部传入，已包含 trace_id 条件
          sortType,
        };

        const res = await queryLogsWithAbort(params, !loadMore ? abortControllerRef.current?.signal : undefined);

        // 请求被取消时静默返回，不更新状态（新请求会接管）
        if (!loadMore && abortControllerRef.current?.signal.aborted) {
          return;
        }

        // 先更新状态，然后通知父组件
        const newLogs = loadMore ? [...logs, ...res.logs] : res.logs;

        if (loadMore) {
          setLogs(newLogs);
          if (onLogsChange) onLogsChange(newLogs);
        } else {
          setLogs(newLogs);
          if (onLogsChange) onLogsChange(newLogs);
        }

        setInternalHasMore(res.hasMore);
        setOffset(currentOffset + res.logs.length);
        loadingRef.current = false;
        setInternalLoading(false);
        if (!loadMore) setIsRefreshing(false);
      } catch (error) {
        if ((error as Error).name === 'AbortError') return;
        console.error('Failed to fetch logs:', error);
        loadingRef.current = false;
        setInternalLoading(false);
        if (!loadMore) setIsRefreshing(false);
      }
    },
    [traceID, traceStartTime, traceEndTime, commonHeader, offset, sortType, logs, onLogsChange, query],
  );

  // 初始加载
  useEffect(() => {
    console.log('initial load', traceID || query);
    if (traceID || query) {
      fetchLogs(false);
    }
  }, [traceID, traceStartTime, traceEndTime, sortType, query]);

  // 滚动加载处理
  const handleScroll = useCallback(
    (e: React.UIEvent<HTMLDivElement>) => {
      const target = e.currentTarget;
      const { scrollTop, scrollHeight, clientHeight } = target;

      if (scrollHeight - scrollTop - clientHeight < SCROLL_THRESHOLD && internalHasMore && !loadingRef.current) {
        fetchLogs(true);
      }
    },
    [internalHasMore, fetchLogs],
  );

  // 切换展开状态
  const handleExpandChange = useCallback((key: string, expanded: boolean) => {
    setExpandedKeys((prev) => {
      const next = new Set(prev);
      if (expanded) {
        next.add(key);
      } else {
        next.delete(key);
      }
      return next;
    });
  }, []);

  // 提取高亮关键词
  const keywords = useMemo(() => extractKeywords(query), [query]);

  const handleViewContext = useCallback(
    (log: LogEntry) => {
      setCurrentContextLog(log);
      setContextDrawerVisible(true);
      onViewContext?.(log);
    },
    [onViewContext],
  );

  const isLoading = loading || internalLoading;
  const hasMoreData = hasMore !== undefined ? hasMore : internalHasMore;

  return (
    <div className={styles.logList} style={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
      <div style={{ flex: 1, overflow: 'hidden', display: 'flex' }}>
        {showFieldControl && (
          <FieldControl allFields={allFields} selectedFields={selectedFields} onChange={updateSelectedFields} disableDropdown defaultCollapsed />
        )}
        <div ref={containerRef} onScroll={handleScroll} style={{ flex: 1, overflow: 'auto' }}>
          <Spin spinning={isRefreshing || (isLoading && logs.length === 0)} tip='加载中...'>
            {logs.length === 0 && !isLoading ? (
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description='暂无日志' />
            ) : (
              <div>
                {logs.map((log, index) => {
                  const itemKey = getLogKey(log);
                  const isExpanded = expandedKeys.has(itemKey);
                  return (
                    <LogItem
                      key={isExpanded ? `${itemKey}-expanded` : itemKey}
                      log={log}
                      index={index}
                      selectedFields={selectedFields}
                      keywords={keywords}
                      keywordMap={{}}
                      expanded={isExpanded}
                      showTraceTag={false}
                      onExpandChange={(expanded) => handleExpandChange(itemKey, expanded)}
                      onViewContext={handleViewContext}
                      onViewTrace={onViewTrace}
                      onAddFilter={onAddFilter}
                      showOperation={showOperation}
                      feType={feType}
                    />
                  );
                })}
                {hasMoreData && <div style={{ textAlign: 'center', padding: '10px', color: '#999' }}>滚动加载更多...</div>}
              </div>
            )}
          </Spin>
        </div>
      </div>
      <ContextDrawer
        open={contextDrawerVisible}
        onClose={() => setContextDrawerVisible(false)}
        log={currentContextLog}
        allFields={allFields}
        selectedFields={selectedFields}
        updateSelectedFields={updateSelectedFields}
      />
    </div>
  );
};

export default LogList;
