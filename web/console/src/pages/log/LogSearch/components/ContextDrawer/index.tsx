import React, { useState, useEffect, useRef, useCallback, useMemo, useLayoutEffect } from 'react';
import { Drawer, Select, Spin, message, Space, Input, Button } from 'antd';

import moment from 'moment';
import QueryBuilder from '../QueryBuilder';
import VirtualList, { ListRef } from 'rc-virtual-list';
import { LogEntry, FieldNameItem } from '../../types';
import { queryLogsWithAbort } from '@/services/log';
import LogItem from '../LogList/LogItem';
import FieldControl from '../FieldControl';
import { extractKeywords, extractKeywordMap, buildFieldFilter } from '../../utils';
import styles from './index.module.less';

interface ContextDrawerProps {
  open: boolean;
  onClose: () => void;
  log: LogEntry | null;
  /** 所有可用字段（来自父组件 useFieldConfig），不传时内部自行维护 */
  allFields?: FieldNameItem[];
  /** 已选显示字段（来自父组件 useFieldConfig），不传时内部自行维护 */
  selectedFields?: string[];
  /** 更新已选字段，不传时内部自行维护 */
  updateSelectedFields?: (fields: string[]) => void;
  /** 异步获取字段值（来自 useFieldConfig） */
  getFieldValuesAsync?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
}

const TIME_OPTIONS = [
  { label: '1小时', value: 1 },
  { label: '2小时', value: 2 },
  { label: '12小时', value: 12 },
  { label: '24小时', value: 24 },
  { label: '48小时', value: 48 },
];

const UP_TIME_OPTIONS = TIME_OPTIONS.map((opt) => ({ label: `-${opt.label}`, value: opt.value }));
const DOWN_TIME_OPTIONS = TIME_OPTIONS.map((opt) => ({ label: `+${opt.label}`, value: opt.value }));

/** 全局自增 uid，保证每条加载的日志 key 唯一 */
let _uidCounter = 0;
const assignUid = (log: LogEntry) => {
  if (!(log as any)._uid) {
    (log as any)._uid = ++_uidCounter;
  }
};

/** 生成日志项唯一 key：使用 _uid */
const getLogKey = (log: LogEntry) => `${(log as any)._uid ?? log.idx ?? ''}-${log._time ?? ''}`;

interface HeaderItem {
  _type: 'HEADER';
}

interface FooterItem {
  _type: 'FOOTER';
}

type ListItem = LogEntry | HeaderItem | FooterItem;

const ContextDrawer: React.FC<ContextDrawerProps> = ({
  open,
  onClose,
  log,
  allFields: propAllFields,
  selectedFields: propSelectedFields,
  updateSelectedFields: propUpdateSelectedFields,
  getFieldValuesAsync,
}) => {
  const [internalAllFields, setInternalAllFields] = useState<FieldNameItem[]>([]);
  const [internalSelectedFields, setInternalSelectedFields] = useState<string[]>([]);

  // 优先使用外部传入的字段配置，否则使用内部状态
  const allFields = propAllFields ?? internalAllFields;
  const selectedFields = propSelectedFields ?? internalSelectedFields;
  const updateSelectedFields = propUpdateSelectedFields ?? setInternalSelectedFields;
  const [logs, setLogs] = useState<LogEntry[]>([]);
  const [loadingUp, setLoadingUp] = useState(false);
  const [loadingDown, setLoadingDown] = useState(false);
  const [rangeUp, setRangeUp] = useState(1); // 上文时间范围（小时）
  const [rangeDown, setRangeDown] = useState(1); // 下文时间范围（小时）
  const [offsetUp, setOffsetUp] = useState(0);
  const [offsetDown, setOffsetDown] = useState(0);
  const offsetUpRef = useRef(0);
  const offsetDownRef = useRef(0);
  const loadingUpRef = useRef(false);
  const loadingDownRef = useRef(false);
  const listRef = useRef<ListRef>(null);
  const [hasMoreUp, setHasMoreUp] = useState(true);
  const [hasMoreDown, setHasMoreDown] = useState(true);
  const [expandedKeys, setExpandedKeys] = useState<Set<string>>(new Set());
  const [searchKeyword, setSearchKeyword] = useState('');
  const [debouncedKeyword, setDebouncedKeyword] = useState('');
  const searchDebounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const [listHeight, setListHeight] = useState<number>(500);
  const [needScrollToMiddle, setNeedScrollToMiddle] = useState(false);
  const scrollContainerRef = useRef<HTMLElement | null>(null);
  const previousScrollHeightRef = useRef(0);
  const isPrependingRef = useRef(false);
  const addedCountRef = useRef(0);

  useLayoutEffect(() => {
    if (isPrependingRef.current && listRef.current && addedCountRef.current > 0) {
      // 滚动到原来的第一条数据的位置
      // 原来的第一条数据现在的索引是 addedCountRef.current (因为 logs 前面加了 addedCountRef.current 条)
      // 在 listData 中，还需要 +1 (Header)
      const targetIndex = addedCountRef.current + 1;

      listRef.current.scrollTo({
        index: targetIndex,
        align: 'top',
      });
      isPrependingRef.current = false;
      addedCountRef.current = 0;
    }
  }, [logs]);

  // 获取日志时间的毫秒时间戳
  const getLogTime = useCallback((logEntry: LogEntry | null) => {
    if (!logEntry || !logEntry._time) return 0;
    const time = logEntry._time;

    // 如果是 ISO 字符串
    if (typeof time === 'string' && isNaN(Number(time))) {
      return moment(time).valueOf();
    }

    // 如果是数字或数字字符串
    const num = Number(time);
    if (!isNaN(num)) {
      if (num > 10000000000000000) {
        // 纳秒 (17位以上)
        return Math.floor(num / 1000000);
      }
      if (num > 10000000000000) {
        // 微秒 (14-16位)
        return Math.floor(num / 1000);
      }
      if (num < 10000000000) {
        // 秒 (10位)
        return num * 1000;
      }
      return Math.floor(num); // 毫秒
    }
    return moment(time).valueOf();
  }, []);

  // 初始化
  useEffect(() => {
    if (open && log) {
      assignUid(log);
      setLogs([log]);
      setHasMoreUp(true);
      setHasMoreDown(true);
      setOffsetUp(0);
      setOffsetDown(0);
      offsetUpRef.current = 0;
      offsetDownRef.current = 0;
      setExpandedKeys(new Set());
      setSearchKeyword('');
      setDebouncedKeyword('');
      if (searchDebounceRef.current) {
        clearTimeout(searchDebounceRef.current);
        searchDebounceRef.current = null;
      }

      loadingUpRef.current = false;
      loadingDownRef.current = false;

      // 可以在这里立即加载一次上下文，或者等待用户滚动
      // 为了更好的体验，建议立即加载一页上文和一页下文
      // 使用 setTimeout 确保状态更新后再执行
      setTimeout(async () => {
        await Promise.all([loadContext(log, 'up', true), loadContext(log, 'down', true)]);
        setNeedScrollToMiddle(true);
      }, 0);
    } else {
      setLogs([]);
      setOffsetUp(0);
      setOffsetDown(0);
      offsetUpRef.current = 0;
      offsetDownRef.current = 0;
      setExpandedKeys(new Set());
      setSearchKeyword('');
      setDebouncedKeyword('');
      if (searchDebounceRef.current) {
        clearTimeout(searchDebounceRef.current);
        searchDebounceRef.current = null;
      }
    }
  }, [open, log]);

  // 滚动到中间
  useEffect(() => {
    if (needScrollToMiddle && listRef.current && logs.length > 0) {
      const index = logs.findIndex((l) => l === log);
      if (index !== -1) {
        // +1 因为有 Header
        // 先滚动到顶部，确保元素被渲染
        listRef.current.scrollTo({ index: index + 1, align: 'top' });

        // 延迟一下，等待渲染完成后，通过 DOM 操作滚动到中间
        setTimeout(() => {
          const activeRow = document.getElementById('active-log-row');
          if (activeRow) {
            activeRow.scrollIntoView({ block: 'center' });
          }
        }, 100);

        setNeedScrollToMiddle(false);
      }
    }
  }, [needScrollToMiddle, logs, log]);

  // 监听 range 变化，允许继续加载
  useEffect(() => {
    if (open && log) {
      setHasMoreUp(true);
      // 如果当前已经在顶部，尝试加载
      // 注意：使用 VirtualList 后，获取 scrollTop 需要通过 listRef 或原生 dom
      // 这里简化处理，只要 range 变化且没有正在加载，就尝试加载一次
      if (!loadingUpRef.current) {
        loadContext(log, 'up');
      }
    }
  }, [rangeUp]);

  useEffect(() => {
    if (open && log) {
      setHasMoreDown(true);
      // 同理，简化处理
      if (!loadingDownRef.current) {
        loadContext(log, 'down');
      }
    }
  }, [rangeDown]);

  const resizeObserverRef = useRef<ResizeObserver | null>(null);

  const onWrapperResize = useCallback((node: HTMLDivElement | null) => {
    if (resizeObserverRef.current) {
      resizeObserverRef.current.disconnect();
      resizeObserverRef.current = null;
    }

    if (node) {
      const observer = new ResizeObserver((entries) => {
        requestAnimationFrame(() => {
          if (!Array.isArray(entries) || !entries.length) return;
          const { height } = entries[0].contentRect;
          setListHeight(height);
        });
      });
      observer.observe(node);
      resizeObserverRef.current = observer;
    }
  }, []);

  // 清理 observer
  useEffect(() => {
    return () => {
      if (resizeObserverRef.current) {
        resizeObserverRef.current.disconnect();
      }
    };
  }, []);

  // 添加过滤条件到当前上下文搜索框
  const handleAddFilter = useCallback(
    (field: string, value: string) => {
      const newFilter = buildFieldFilter(field, value);
      const next = searchKeyword ? `${searchKeyword} AND ${newFilter}` : newFilter;
      handleSearchChange(next);
    },
    [searchKeyword],
  );

  // 从本次检索中排除（选中文本右键菜单触发）
  const handleExcludeFilter = useCallback(
    (field: string, value: string) => {
      const excludeFilter = `NOT ${buildFieldFilter(field, value)}`;
      const next = searchKeyword ? `${searchKeyword} AND ${excludeFilter}` : excludeFilter;
      handleSearchChange(next);
    },
    [searchKeyword],
  );

  // 只更新输入值，不触发搜索
  const handleSearchChange = (value: string) => {
    setSearchKeyword(value);
  };

  // 点击搜索按钮或按 Enter 时才触发搜索
  const handleSearch = () => {
    if (searchDebounceRef.current) clearTimeout(searchDebounceRef.current);
    setDebouncedKeyword(searchKeyword.trim());
  };

  // debouncedKeyword 变化时重置并重新加载
  useEffect(() => {
    if (!open || !log) return;
    setLogs([log]);
    setHasMoreUp(true);
    setHasMoreDown(true);
    setOffsetUp(0);
    setOffsetDown(0);
    offsetUpRef.current = 0;
    offsetDownRef.current = 0;
    loadingUpRef.current = false;
    loadingDownRef.current = false;
    setTimeout(async () => {
      await Promise.all([loadContext(log, 'up', true, debouncedKeyword), loadContext(log, 'down', true, debouncedKeyword)]);
      setNeedScrollToMiddle(true);
    }, 0);
  }, [debouncedKeyword]);

  const loadContext = async (baseLog: LogEntry, direction: 'up' | 'down', isInitial = false, keyword = debouncedKeyword) => {
    if (!log || !log._stream_id) return;

    const isUp = direction === 'up';
    if (isUp && loadingUpRef.current) return;
    if (!isUp && loadingDownRef.current) return;

    if (isUp) {
      setLoadingUp(true);
      loadingUpRef.current = true;
    } else {
      setLoadingDown(true);
      loadingDownRef.current = true;
    }

    const getContent = (log: LogEntry) => `${log._time ?? ''}-${log._msg ?? ''}`;

    try {
      // 时间范围计算
      // 始终基于 baseLog (即选中的那条日志) 进行计算，通过 offset 分页
      const logTime = getLogTime(log);

      if (!logTime) {
        console.error('Invalid log time', log);
        return;
      }

      const rangeMs = (isUp ? rangeUp : rangeDown) * 3600 * 1000;
      let start, end;

      if (isUp) {
        start = logTime - rangeMs;
        end = logTime;
      } else {
        start = logTime;
        end = logTime + rangeMs;
      }

      // 如果时间范围无效，则停止
      if (start >= end) {
        if (isUp) setHasMoreUp(false);
        else setHasMoreDown(false);
        return;
      }

      // 使用 offset 分页
      const currentOffset = isInitial ? 0 : isUp ? offsetUpRef.current : offsetDownRef.current;

      // 构建查询语句：stream_id 精确匹配 + 可选关键词
      const baseQuery = `_stream_id: "${log._stream_id}"`;
      const queryStr = keyword ? `${baseQuery} AND ${keyword}` : baseQuery;

      const res = await queryLogsWithAbort({
        query: queryStr,
        start: start,
        end: end,
        limit: 30,
        offset: currentOffset,
        sortType: isUp ? 1 : 0, // 上文倒序，下文升序
      });

      if (res.logs.length === 0) {
        if (isUp) {
          setHasMoreUp(false);
          isPrependingRef.current = false;
        } else {
          setHasMoreDown(false);
        }
      } else {
        // 更新 offset
        if (isUp) {
          const newOffset = offsetUpRef.current + res.logs.length;
          setOffsetUp(newOffset);
          offsetUpRef.current = newOffset;
        } else {
          const newOffset = offsetDownRef.current + res.logs.length;
          setOffsetDown(newOffset);
          offsetDownRef.current = newOffset;
        }

        setLogs((prev) => {
          // 去重逻辑：过滤掉已存在的 _time + _msg
          const existKeys = new Set(prev.map((l) => getContent(l)));
          const newLogs = res.logs.filter((l) => !existKeys.has(getContent(l)));
          // 给每条新日志分配唯一 uid
          newLogs.forEach(assignUid);

          if (newLogs.length === 0) {
            if (isUp) isPrependingRef.current = false;
            return prev;
          }

          if (isUp) {
            // 上文是倒序返回的（离当前最近的在前），需要反转顺序拼接到头部
            // console.log('isUp', [...newLogs.reverse(), ...prev]);
            addedCountRef.current = newLogs.length;
            isPrependingRef.current = true;
            return [...newLogs.reverse(), ...prev];
          } else {
            return [...prev, ...newLogs];
          }
        });
      }
    } catch (error) {
      console.error('Failed to load context logs:', error);
      message.error('加载上下文失败');
      if (isUp) isPrependingRef.current = false;
    } finally {
      // 延迟重置 loading 状态，防止滚动过快触发多次请求
      setTimeout(() => {
        if (isUp) {
          setLoadingUp(false);
          loadingUpRef.current = false;
        } else {
          setLoadingDown(false);
          loadingDownRef.current = false;
        }
      }, 300);
    }
  };

  const handleScroll = (e: React.UIEvent<HTMLElement>) => {
    const target = e.currentTarget;
    if (!scrollContainerRef.current) {
      scrollContainerRef.current = target;
    }
    const { scrollTop, scrollHeight, clientHeight } = target;

    if (scrollTop < 10 && hasMoreUp && !loadingUpRef.current) {
      // 滚动到顶部，加载上文
      previousScrollHeightRef.current = scrollHeight;
      isPrependingRef.current = true;
      loadContext(log!, 'up');
    } else if (scrollHeight - scrollTop - clientHeight < 50 && hasMoreDown && !loadingDownRef.current) {
      // 滚动到底部，加载下文
      loadContext(log!, 'down');
    }
  };

  const renderHeader = () => {
    const logTimeMs = getLogTime(log);
    const timeStr = logTimeMs ? moment(logTimeMs).format('YYYY-MM-DD HH:mm:ss') : '-';

    return (
      <div className={styles.header}>
        <div className={styles.title}>日志上下文</div>
        <Space size='small'>
          <div style={{ width: 600 }}>
            <QueryBuilder
              query={searchKeyword}
              onQueryChange={handleSearchChange}
              onSearch={handleSearch}
              placeholder='搜索日志内容'
              allFields={allFields}
              getFieldValuesAsync={getFieldValuesAsync}
            />
          </div>
          <Space.Compact>
            <Select value={rangeUp} onChange={setRangeUp} options={UP_TIME_OPTIONS} style={{ width: 100 }} placeholder='上文范围' />
            <Input value={timeStr} style={{ width: '160px' }} disabled></Input>
            <Select value={rangeDown} onChange={setRangeDown} options={DOWN_TIME_OPTIONS} style={{ width: 100 }} placeholder='下文范围' />
          </Space.Compact>
        </Space>
      </div>
    );
  };

  // 构造列表数据
  const listData = useMemo(() => {
    const data: ListItem[] = [];
    // Header Item (上文加载状态)
    data.push({ _type: 'HEADER' });
    // Logs
    data.push(...logs);
    // Footer Item (下文加载状态)
    data.push({ _type: 'FOOTER' });
    return data;
  }, [logs]);

  // 计算 baseIndex (当前选中日志在 logs 中的索引)
  const baseIndex = useMemo(() => {
    return logs.findIndex((l) => l === log);
  }, [logs, log]);

  return (
    <Drawer
      title={renderHeader()}
      placement='right'
      width='80%'
      onClose={onClose}
      open={open}
      bodyStyle={{ overflow: 'hidden', display: 'flex', flexDirection: 'column' }}
      headerStyle={{ padding: '10px 20px' }}
      className={styles.drawer}
    >
      <div style={{ flex: 1, overflow: 'hidden', display: 'flex' }}>
        <FieldControl allFields={allFields} selectedFields={selectedFields} onChange={updateSelectedFields} disableDropdown defaultCollapsed />
        <div ref={onWrapperResize} className={styles.logContainer} style={{ flex: 1, overflow: 'hidden' }}>
          <VirtualList
            ref={listRef}
            data={listData}
            height={listHeight}
            itemHeight={30} // 预估高度
            itemKey={(item) => {
              if ('_type' in item) {
                return item._type;
              }
              const logItem = item as LogEntry;
              const key = getLogKey(logItem);
              return expandedKeys.has(key) ? `${key}-expanded` : key;
            }}
            onScroll={handleScroll}
          >
            {(item: ListItem, index: number) => {
              if ('_type' in item) {
                if (item._type === 'HEADER') {
                  return (
                    <div key='header'>
                      {loadingUp && <div className={styles.loading}>加载上文...</div>}
                      {!hasMoreUp && <div className={styles.divider}>已加载全部上文</div>}
                    </div>
                  );
                }
                if (item._type === 'FOOTER') {
                  return (
                    <div key='footer'>
                      {!hasMoreDown && <div className={styles.divider}>已加载全部下文</div>}
                      {loadingDown && <div className={styles.loading}>加载下文...</div>}
                    </div>
                  );
                }
                return null;
              }

              const logItem = item as LogEntry;
              // 注意：index 是在 listData 中的索引，需要减去 Header 的 1
              // 实际 log 在 logs 数组中的索引 = index - 1
              const logIndex = index - 1;
              const offset = logIndex - baseIndex;
              const itemKey = getLogKey(logItem);
              const isExpanded = expandedKeys.has(itemKey);

              return (
                <div
                  key={isExpanded ? `${itemKey}-expanded` : itemKey}
                  id={logItem === log ? 'active-log-row' : undefined}
                  className={styles.logRow}
                  style={{
                    display: 'flex',
                    backgroundColor: logItem === log ? '#f0f6ff' : undefined,
                    borderBottom: '1px solid #f0f0f0',
                  }}
                >
                  <div
                    style={{
                      minWidth: 40,
                      textAlign: 'right',
                      marginRight: 10,
                      flexShrink: 0,
                      color: '#444',
                      userSelect: 'none',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'end',
                    }}
                  >
                    {offset > 0 ? `+${offset}` : offset}
                  </div>
                  <div style={{ flex: 1, overflow: 'hidden' }}>
                    <LogItem
                      log={logItem}
                      index={logIndex}
                      selectedFields={selectedFields}
                      keywords={extractKeywords(debouncedKeyword)}
                      keywordMap={extractKeywordMap(debouncedKeyword)}
                      expanded={isExpanded}
                      onAddFilter={handleAddFilter}
                      onExcludeFilter={handleExcludeFilter}
                      onExpandChange={(expanded) => {
                        console.log('onExpandChange', itemKey);
                        setExpandedKeys((prev) => {
                          const next = new Set(prev);
                          if (expanded) {
                            next.add(itemKey);
                          } else {
                            next.delete(itemKey);
                          }
                          return next;
                        });
                      }}
                      showOperation={false} // 上下文中不显示操作菜单
                      showTraceTag={false}
                      style={{
                        backgroundColor: logItem === log ? 'transparent' : undefined,
                      }}
                    />
                  </div>
                </div>
              );
            }}
          </VirtualList>
        </div>
      </div>
    </Drawer>
  );
};

export default ContextDrawer;
