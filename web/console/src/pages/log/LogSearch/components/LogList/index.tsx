import React, { useRef, useCallback, useMemo, useState, useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import VirtualList, { ListRef } from 'rc-virtual-list';
import { Empty, Spin, Button, Tooltip } from 'antd';
import { VerticalAlignBottomOutlined } from '@ant-design/icons';
import LogItem from './LogItem';
import ContextDrawer from '../ContextDrawer';
import TraceDrawer from '../../../../tracePage/components/Drawer';
import SessionDrawer from '@/pages/frontend/apm/components/Session/components/Drawer';
import FullLinkLogsDrawer from '../FullLinkLogsDrawer';
import { updateCurrentUrlWithParams, getParamsFromUrl } from '@/utils';
import type { LogEntry, FieldNameItem } from '../../types';
import { extractKeywords, extractKeywordMap } from '../../utils';
import styles from './index.module.less';

/** 列表项预估高度（收起状态） */
const ITEM_HEIGHT = 32;
/** 滚动到底部触发加载的阈值 */
const SCROLL_THRESHOLD = 100;

/** 生成日志项唯一 key：使用 idx + _time */
const getLogKey = (log: LogEntry) => `${log.idx ?? ''}-${log._time ?? ''}`;

interface FooterItem {
  _type: 'FOOTER';
}

type ListItem = LogEntry | FooterItem;

interface LogListProps {
  logs: LogEntry[];
  /** 已选字段列表（有序），用于收起状态显示 */
  selectedFields: string[];
  /** 查询语句，用于提取高亮关键词 */
  query: string;
  loading?: boolean;
  refreshing?: boolean;
  hasMore?: boolean;
  onLoadMore?: () => void;
  /** 查看上下文回调 (Phase 7 实现) */
  onViewContext?: (log: LogEntry) => void;
  /** 查看 Trace 回调 (Phase 7 实现) */
  onViewTrace?: (traceId: string) => void;
  /** 添加过滤条件回调 */
  onAddFilter?: (field: string, value: string) => void;
  /** 从本次检索中排除回调 */
  onExcludeFilter?: (field: string, value: string) => void;
  /** 所有可用字段（用于上下文 Drawer 的显示字段功能） */
  allFields?: FieldNameItem[];
  /** 更新已选字段 */
  updateSelectedFields?: (fields: string[]) => void;
  /** 异步获取字段值（用于上下文 Drawer 的 QueryBuilder） */
  getFieldValuesAsync?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
  /** 是否自动滚动到底部 (用于 Live Tail) */
  autoScrollToBottom?: boolean;
  /** 自定义样式 */
  style?: React.CSSProperties;
  /** 前端/后端日志区分：frontend 为前端监控，severity 颜色按前端日志区分 */
  feType?: 'frontend' | 'backend';
  /** 命名空间，用于打开 Session Drawer */
  namespace?: string;
  /** 打开 Session 链路时实时计算时间范围（毫秒时间戳），解决相对时间不更新的问题 */
  getSessionTimeRange?: () => { start_time: number; end_time: number } | undefined;
  /** 当前列表是否激活（隐藏面板不响应 URL 驱动弹窗） */
  active?: boolean;
}

const LogList: React.FC<LogListProps> = ({
  logs,
  selectedFields,
  query,
  loading = false,
  refreshing = false,
  hasMore = false,
  onLoadMore,
  onViewContext,
  onViewTrace,
  onAddFilter,
  onExcludeFilter,
  autoScrollToBottom = false,
  style,
  allFields = [],
  updateSelectedFields = () => {},
  getFieldValuesAsync,
  feType = 'backend',
  namespace,
  getSessionTimeRange,
  active = true,
}) => {
  const location = useLocation();
  const containerRef = useRef<HTMLDivElement>(null);
  const wrapperRef = useRef<HTMLDivElement>(null);
  const loadingRef = useRef(false);
  const listRef = useRef<ListRef>(null);
  const lastScrollTopRef = useRef(0);

  // 展开状态管理：存储已展开项的 key
  const [expandedKeys, setExpandedKeys] = useState<Set<string>>(new Set());
  const [traceDrawerOpen, setTraceDrawerOpen] = useState(false);
  const [traceId, setTraceId] = useState<string | null>(null);
  const [sessionDrawerOpen, setSessionDrawerOpen] = useState(false);
  const [sessionId, setSessionId] = useState<string | null>(null);
  // 打开 Session 时实时解析的时间范围（避免相对时间 now-7d 被缓存导致不更新）
  const [sessionTimeRange, setSessionTimeRange] = useState<{ start_time: number; end_time: number } | undefined>(undefined);
  // 用 ref 持有最新的 getSessionTimeRange，供 URL 恢复 effect 实时调用（避免闭包捕获过期引用）
  const getSessionTimeRangeRef = useRef(getSessionTimeRange);
  const [fullLinkLogsDrawerVisible, setFullLinkLogsDrawerVisible] = useState(false);
  const [currentFullLinkTraceId, setCurrentFullLinkTraceId] = useState<string | null>(null);
  const [currentFullLinkLogTime, setCurrentFullLinkLogTime] = useState<string | undefined>(undefined);
  const [contextDrawerVisible, setContextDrawerVisible] = useState(false);
  const [currentContextLog, setCurrentContextLog] = useState<LogEntry | null>(null);
  // 智能滚动状态：默认开启
  const [shouldAutoScroll, setShouldAutoScroll] = useState(true);
  const shouldAutoScrollRef = useRef(true);

  useEffect(() => {
    getSessionTimeRangeRef.current = getSessionTimeRange;
  }, [getSessionTimeRange]);

  // 同步 state 到 ref，以便在 setTimeout 中获取最新状态
  useEffect(() => {
    shouldAutoScrollRef.current = shouldAutoScroll;
  }, [shouldAutoScroll]);

  // 当日志清空时，重置自动滚动状态
  useEffect(() => {
    if (logs.length === 0) {
      setShouldAutoScroll(true);
    }
  }, [logs.length]);

  useEffect(() => {
    if (!active) return;

    const query = getParamsFromUrl() as Record<string, any>;
    if (query.traceId) {
      setTraceId(query.traceId as string);
      setTraceDrawerOpen(true);
    } else {
      setTraceDrawerOpen(false);
      setTraceId(null);
    }
    if (query.sessionId) {
      setSessionId(query.sessionId as string);
      setSessionTimeRange(getSessionTimeRangeRef.current?.());
      setSessionDrawerOpen(true);
    } else {
      setSessionDrawerOpen(false);
      setSessionId(null);
    }
  }, [location.search, active]);

  // 动态计算 VirtualList 容器高度
  const [listHeight, setListHeight] = useState<number>(500);

  // 构造列表数据，包含 Footer
  const listData = useMemo(() => {
    const data: ListItem[] = [...logs];
    if ((loading && logs.length > 0) || (!hasMore && logs.length > 0 && !loading)) {
      data.push({ _type: 'FOOTER' });
    }
    return data;
  }, [logs, loading, hasMore]);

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

  // 监听容器尺寸变化，动态更新 VirtualList 高度
  useEffect(() => {
    const wrapper = wrapperRef.current;
    if (!wrapper) return;

    const resizeObserver = new ResizeObserver((entries) => {
      entries.forEach((entry) => {
        const { height } = entry.contentRect;
        setListHeight(height);
      });
    });

    resizeObserver.observe(wrapper);

    return () => {
      resizeObserver.disconnect();
    };
  }, []);

  // 提取高亮关键词
  const keywords = useMemo(() => extractKeywords(query), [query]);
  // 按字段隔离的关键词映射，用于精确高亮对应字段的 value
  const keywordMap = useMemo(() => extractKeywordMap(query), [query]);

  // 滚动到底部时加载更多
  const handleScroll = useCallback(
    (e: React.UIEvent<HTMLElement>) => {
      const target = e.currentTarget;
      const { scrollTop, scrollHeight, clientHeight } = target;

      // 如果开启了自动滚动功能，检测用户是否离开了底部
      if (autoScrollToBottom) {
        const isScrollingUp = scrollTop < lastScrollTopRef.current;
        lastScrollTopRef.current = scrollTop;

        // 容差 50px
        const isAtBottom = scrollHeight - scrollTop - clientHeight <= 50;

        if (isAtBottom) {
          if (!shouldAutoScroll) {
            setShouldAutoScroll(true);
          }
        } else if (isScrollingUp) {
          if (shouldAutoScroll) {
            setShouldAutoScroll(false);
          }
        }
      }

      if (!hasMore || loading || loadingRef.current || !onLoadMore) return;

      // 距离底部小于阈值时触发加载
      if (scrollHeight - scrollTop - clientHeight < SCROLL_THRESHOLD) {
        loadingRef.current = true;
        onLoadMore();
        // 延迟重置，避免重复触发
        setTimeout(() => {
          loadingRef.current = false;
        }, 500);
      }
    },
    [hasMore, loading, onLoadMore, autoScrollToBottom, shouldAutoScroll],
  );

  // 自动滚动到底部
  useEffect(() => {
    if (autoScrollToBottom && listRef.current && logs.length > 0) {
      // 只有当应该自动滚动时才执行
      console.log('autoScrollToBottom', autoScrollToBottom, shouldAutoScroll);
      if (shouldAutoScroll) {
        // 使用 setTimeout 确保在渲染后滚动
        setTimeout(() => {
          // 再次检查 ref，防止在延迟期间用户手动向上滚动
          if (shouldAutoScrollRef.current) {
            listRef.current?.scrollTo({
              index: listData.length - 1,
              align: 'bottom',
            });
          }
        }, 50);
      }
    }
  }, [logs, autoScrollToBottom, listData, shouldAutoScroll]); // 依赖 logs 和 listData 本身

  const handleViewTrace = useCallback(
    (traceId: string) => {
      updateCurrentUrlWithParams({ traceId }, false);
      setTraceId(traceId);
      setTraceDrawerOpen(true);
      onViewTrace?.(traceId);
    },
    [onViewTrace],
  );

  const handleViewSession = useCallback((sid: string) => {
    updateCurrentUrlWithParams({ sessionId: sid }, false);
    setSessionId(sid);
    setSessionTimeRange(getSessionTimeRangeRef.current?.());
    setSessionDrawerOpen(true);
  }, []);

  const handleViewFullLinkLogs = useCallback((traceId: string, logTime?: string) => {
    setCurrentFullLinkTraceId(traceId);
    setCurrentFullLinkLogTime(logTime);
    setFullLinkLogsDrawerVisible(true);
  }, []);

  const handleViewContext = useCallback(
    (log: LogEntry) => {
      setCurrentContextLog(log);
      setContextDrawerVisible(true);
      onViewContext?.(log);
    },
    [onViewContext],
  );

  const handleScrollToBottom = useCallback(() => {
    if (listRef.current && listData.length > 0) {
      listRef.current.scrollTo({ index: listData.length - 1, align: 'bottom' });
      setShouldAutoScroll(true);
    }
  }, [listData.length]);

  return (
    <div className={styles.logList} ref={containerRef} style={style}>
      {autoScrollToBottom && !shouldAutoScroll && (
        <Tooltip title='返回底部'>
          <Button
            type='primary'
            shape='circle'
            icon={<VerticalAlignBottomOutlined />}
            onClick={handleScrollToBottom}
            style={{
              position: 'absolute',
              bottom: 24,
              right: 24,
              zIndex: 10,
              boxShadow: '0 2px 8px rgba(0,0,0,0.2)',
            }}
          />
        </Tooltip>
      )}
      <div className={styles.virtualListWrapper} ref={wrapperRef}>
        {!loading && !refreshing && logs.length === 0 ? (
          <div className={styles.empty}>
            <Empty description='暂无日志数据' />
          </div>
        ) : (
          <Spin spinning={refreshing || (loading && logs.length === 0)} tip='加载中...'>
            <VirtualList
              ref={listRef}
              data={listData}
              height={listHeight}
              itemHeight={ITEM_HEIGHT}
              itemKey={(item: ListItem) => {
                if ('_type' in item && item._type === 'FOOTER') return 'list-footer';
                const log = item as LogEntry;
                const key = getLogKey(log);
                // 将展开状态加入 key，让 rc-virtual-list 重新测量高度
                return expandedKeys.has(key) ? `${key}-expanded` : key;
              }}
              onScroll={handleScroll}
              className={styles.virtualList}
            >
              {(item: ListItem, index: number) => {
                if ('_type' in item && item._type === 'FOOTER') {
                  return (
                    <div key='list-footer'>
                      {loading && (
                        <div className={styles.loadingMore}>
                          <Spin size='small' />
                          <span>加载中...</span>
                        </div>
                      )}
                      {!hasMore && !loading && <div className={styles.noMore}>没有更多数据了</div>}
                    </div>
                  );
                }
                const log = item as LogEntry;
                const itemKey = getLogKey(log);
                const isExpanded = expandedKeys.has(itemKey);
                return (
                  <LogItem
                    key={isExpanded ? `${itemKey}-expanded` : itemKey}
                    log={log}
                    index={index}
                    selectedFields={selectedFields}
                    keywords={keywords}
                    keywordMap={keywordMap}
                    expanded={isExpanded}
                    onExpandChange={(expanded) => handleExpandChange(itemKey, expanded)}
                    onViewContext={handleViewContext}
                    onViewTrace={handleViewTrace}
                    onViewSession={handleViewSession}
                    onViewFullLinkLogs={handleViewFullLinkLogs}
                    onAddFilter={onAddFilter}
                    onExcludeFilter={onExcludeFilter}
                    feType={feType}
                  />
                );
              }}
            </VirtualList>
          </Spin>
        )}
      </div>
      <TraceDrawer
        open={traceDrawerOpen}
        traceId={traceId ?? ''}
        onClose={() => {
          updateCurrentUrlWithParams({ traceId: null }, false);
          setTraceDrawerOpen(false);
        }}
      />
      {feType === 'frontend' && (
        <SessionDrawer
          open={sessionDrawerOpen}
          traceId={sessionId ?? ''}
          traceType='frontend'
          namespace={namespace}
          restoreLinkedTrace
          start_time={sessionTimeRange?.start_time}
          end_time={sessionTimeRange?.end_time}
          onClose={() => {
            updateCurrentUrlWithParams({ sessionId: null }, false);
            setSessionDrawerOpen(false);
          }}
        />
      )}
      <ContextDrawer
        open={contextDrawerVisible}
        onClose={() => setContextDrawerVisible(false)}
        log={currentContextLog}
        allFields={allFields}
        selectedFields={selectedFields}
        updateSelectedFields={updateSelectedFields}
        getFieldValuesAsync={getFieldValuesAsync}
      />
      <FullLinkLogsDrawer
        open={fullLinkLogsDrawerVisible}
        traceId={currentFullLinkTraceId}
        logTime={currentFullLinkLogTime}
        onClose={() => setFullLinkLogsDrawerVisible(false)}
        allFields={allFields}
        getFieldValuesAsync={getFieldValuesAsync}
      />
    </div>
  );
};

export default LogList;
