import React, { useState, useCallback, useEffect, useRef, useMemo, useContext } from 'react';
import moment from 'moment';
import { useLocation } from 'react-router-dom';
import { parseRange } from '@/components/TimeRangePicker';
import { CommonStateContext } from '@/App';
import SearchBar from './components/SearchBar';
import FieldControl from './components/FieldControl';
import { FRONTEND_QUICK_FILTERS } from './components/QueryBuilder';
import ContentArea from './components/ContentArea';
import { useLogQuery } from './hooks/useLogQuery';
import { useFieldConfig } from './hooks/useFieldConfig';
import { useHistogramUndo } from './hooks/useHistogramUndo';
import { LogFilter, HistogramData } from './types';
import { DEFAULT_DIRECTION } from './constants';
import { calculateHistogramStep, buildLogQuery, buildFieldFilter } from './utils';
import { getLogHistogram } from '@/services/log';
import styles from './index.module.less';
import { updateCurrentUrlWithParams } from '@/utils';

interface LogModuleProps {
  filter: LogFilter;
  active?: boolean;
  /** 前端/后端日志区分：frontend 为前端监控，QueryBuilder 展示 type/level 快捷筛选 */
  feType?: 'frontend' | 'backend';
}

const LogModule: React.FC<LogModuleProps> = ({ filter, active = true, feType = 'backend' }) => {
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);
  const location = useLocation();

  // 根据 feType 推导正确的服务名：前端日志取 fe_service_name，后端日志取 service_name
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

  // 从 URL 参数中读取初始查询语句
  const initialQuery = useMemo(() => {
    const params = new URLSearchParams(location.search);
    return params.get('logQuery') ?? '';
  }, []);

  // 查询语句（输入框状态）
  const [query, setQuery] = useState(initialQuery);
  // 已执行的查询语句（用于 filter 变化时自动查询）
  const [executedQuery, setExecutedQuery] = useState(initialQuery);
  // 用 ref 同步保存最新的 executedQuery，供 useFieldConfig 立即读取（避免 state 异步问题）
  const executedQueryRef = useRef(initialQuery);

  // 直方图
  const [histogramData, setHistogramData] = useState<HistogramData>({
    series: [],
    isStacked: false,
  });
  const [histogramLoading, setHistogramLoading] = useState(false);
  const [histogramVisible, setHistogramVisible] = useState(false);
  const histogramVisibleRef = useRef(histogramVisible);
  useEffect(() => {
    histogramVisibleRef.current = histogramVisible;
  }, [histogramVisible]);

  const [histogramDrillDown, setHistogramDrillDown] = useState(true); // 分level下钻开关
  const [totalHits, setTotalHits] = useState<number | undefined>(undefined); // 总命中数

  // 排序方向
  const [direction, setDirection] = useState<'forward' | 'backward'>(DEFAULT_DIRECTION);

  // 搜索触发序号：点击查询时自增，作为强制触发信号。
  // 即使查询条件与上次完全相同，也需要重新查询（例如相对时间 now-1h 每次都应取最新时间）
  const [searchNonce, setSearchNonce] = useState(0);

  // 监听外部 logQuery 参数变化（如从总览卡片点击跳转日志查询），同步更新查询语句
  // 规则：只要 URL 带了 logQuery，就以 URL 为准（StatCard 条件优先级最高）
  // 额外监听 location.key + active，避免「同一 search 重复跳转」或「先切 tab 后应用 URL」场景漏同步。
  useEffect(() => {
    if (!active) return;

    const params = new URLSearchParams(location.search);
    const logQuery = params.get('logQuery');
    if (logQuery === null) return;
    if (logQuery === executedQueryRef.current) return;

    executedQueryRef.current = logQuery;
    setQuery(logQuery);
    setExecutedQuery(logQuery);
    setSearchNonce((n) => n + 1);
  }, [location.search, location.key, active]);

  // 初始化时间范围 (添加安全检查)
  const initialRange = useRef({
    start: filter.range?.start ?? 'now-1h',
    end: filter.range?.end ?? 'now',
  });

  // 记录缩放目标 range，用于防止循环更新
  const zoomTargetRange = useRef<{ start: string | number; end: string | number } | null>(null);
  // 记录内部变更的目标 range，用于防止重置撤销历史
  const internalChangeTarget = useRef<{ start: string | number; end: string | number } | null>(null);

  // 撤销历史管理
  const { pushRange, undo, canUndo, resetHistory } = useHistogramUndo(initialRange.current);

  // 使用日志查询 Hook
  const {
    logs,
    loading,
    refreshing,
    hasMore,
    query: executeQuery,
    loadMore,
  } = useLogQuery({
    filter: normalizedFilter,
    sortType: direction === 'forward' ? 0 : 1,
  });

  // 使用字段配置 Hook
  const {
    allFields,
    selectedFields,
    updateSelectedFields,
    loading: fieldLoading,
    getFieldValuesAsync,
  } = useFieldConfig({ filter: normalizedFilter, active, executedQueryRef, executedQuery, feType });

  // 查询直方图数据
  const loadHistogram = useCallback(async () => {
    if (!normalizedFilter.range) return;

    const visible = histogramVisibleRef.current;
    if (visible) {
      setHistogramLoading(true);
    }
    try {
      const { start, end } = parseRange({
        start: normalizedFilter.range.start as any,
        end: normalizedFilter.range.end as any,
      });
      const startTs = moment(start).unix();
      const endTs = moment(end).unix();

      // 同步更新直方图 xAxis 时间范围
      setRange({ start: startTs, end: endTs });

      // 计算步长
      const step = calculateHistogramStep(
        startTs,
        endTs,
        (normalizedFilter as any).minstep, // 从 filter 获取全局步长
      );

      // 使用通用函数构建查询语句（包含 filter 和已执行的 query）
      // 直接读取 ref，避免 executedQuery state 变化导致 loadHistogram 重新创建，进而触发多余的 useEffect
      const histogramQuery = buildLogQuery(normalizedFilter, executedQueryRef.current);

      const result = await getLogHistogram({
        query: histogramQuery,
        start: startTs * 1000,
        end: endTs * 1000,
        field: histogramDrillDown ? 'severity' : undefined,
        step: step,
        feType,
      });

      if (result.success) {
        setHistogramData(result.data);
        // 提取总命中数
        setTotalHits(result.data.totalHits);
      } else {
        console.error('查询直方图失败:', result.message);
        setHistogramData({ series: [], isStacked: false });
        setTotalHits(undefined);
      }
    } catch (error) {
      console.error('查询直方图异常:', error);
      setHistogramData({ series: [], isStacked: false });
      setTotalHits(undefined);
    } finally {
      if (histogramVisibleRef.current) {
        setHistogramLoading(false);
      }
    }
  }, [normalizedFilter, histogramDrillDown, executedQueryRef, feType]);

  // 用 ref 持有最新的 loadHistogram，避免其引用变化（filter/直方图开关变更导致重建）引发的 effect 重复执行
  const loadHistogramRef = useRef(loadHistogram);
  useEffect(() => {
    loadHistogramRef.current = loadHistogram;
  }, [loadHistogram]);

  // 直方图可见性变化时，查询数据（仅处理显示/隐藏切换）
  // filter 变化时的刷新逻辑已统一在下面的 useEffect 中处理
  useEffect(() => {
    if (!active) return;
    if (histogramVisible && filter.range && serviceName && filter.namespace) {
      loadHistogramRef.current();
    }
  }, [histogramVisible, filter.range, serviceName, filter.namespace, active]);
  // 注意：只监听 histogramVisible，filter 变化由统一的 useEffect 处理

  // 拖选时间区间回调
  const handleHistogramRangeSelect = useCallback(
    (start: number, end: number) => {
      // 记录到撤销历史
      pushRange({ start, end });

      const newRange = {
        start: moment.unix(start).format('YYYY-MM-DD HH:mm:ss'),
        end: moment.unix(end).format('YYYY-MM-DD HH:mm:ss'),
      };

      // 记录缩放目标 range
      zoomTargetRange.current = newRange;
      // 记录内部变更目标
      internalChangeTarget.current = newRange;

      console.log('拖选时间区间:', { start, end });

      setCommonHeader({
        ...commonHeader,
        range: newRange,
      });
    },
    [pushRange, commonHeader, setCommonHeader],
  );

  // 撤销操作回调
  const handleHistogramUndo = useCallback(() => {
    const prevRange = undo();
    if (prevRange) {
      console.log('撤销到:', prevRange);

      const newRange = {
        start: typeof prevRange.start === 'number' ? moment.unix(prevRange.start).format('YYYY-MM-DD HH:mm:ss') : prevRange.start,
        end: typeof prevRange.end === 'number' ? moment.unix(prevRange.end).format('YYYY-MM-DD HH:mm:ss') : prevRange.end,
      };

      // 记录内部变更目标
      internalChangeTarget.current = newRange;

      setCommonHeader({
        ...commonHeader,
        range: newRange,
      });
    }
  }, [undo, commonHeader, setCommonHeader]);

  // 监听 filter 关键字段变化 / 搜索触发，使用上次执行的查询语句自动查询
  useEffect(() => {
    if (!active) return;
    const { namespace, range } = filter;

    // 必填字段检查
    if (!serviceName || !namespace || !range) {
      return;
    }

    // 触发日志查询（使用已执行的查询语句）
    executeQuery(executedQuery);

    // 检查是否是缩放引起的时间变化
    const isZooming =
      zoomTargetRange.current && moment(range.start).isSame(zoomTargetRange.current.start) && moment(range.end).isSame(zoomTargetRange.current.end);

    if (!isZooming) {
      loadHistogramRef.current();
    }
  }, [serviceName, filter.namespace, filter.range, executeQuery, executedQuery, active, searchNonce]);

  // 监听排序方向变化，触发查询（query 内容用 ref 读取，避免依赖 executedQuery 在搜索时重复触发）
  useEffect(() => {
    if (!active) return;
    executeQuery(executedQueryRef.current);
  }, [direction, executeQuery, active]);

  // 监听外部时间变更，清空撤销历史
  useEffect(() => {
    if (!filter.range) return;

    const newRange = {
      start: filter.range.start,
      end: filter.range.end,
    };

    // 检查是否是内部变更（缩放或撤销）
    const isInternal =
      internalChangeTarget.current &&
      (filter.range.start === internalChangeTarget.current.start || moment(filter.range.start).isSame(internalChangeTarget.current.start)) &&
      (filter.range.end === internalChangeTarget.current.end || moment(filter.range.end).isSame(internalChangeTarget.current.end));

    if (isInternal) {
      initialRange.current = newRange;
      return;
    }

    // 判断是否是外部变更
    let isDifferent = false;
    if (typeof newRange.start === 'number' && typeof initialRange.current.start === 'number') {
      isDifferent = Math.abs(newRange.start - initialRange.current.start) > 1;
    } else {
      isDifferent = String(newRange.start) !== String(initialRange.current.start);
    }

    if (!isDifferent) {
      if (typeof newRange.end === 'number' && typeof initialRange.current.end === 'number') {
        isDifferent = Math.abs(newRange.end - initialRange.current.end) > 1;
      } else {
        isDifferent = String(newRange.end) !== String(initialRange.current.end);
      }
    }

    if (isDifferent) {
      resetHistory(newRange);
      initialRange.current = newRange;
    }
  }, [filter.range, resetHistory]);

  // 处理查询
  const handleSearch = useCallback(() => {
    updateCurrentUrlWithParams({ logQuery: query || null });

    // 同步更新 ref，确保 useFieldConfig / loadHistogram 立即拿到最新值
    executedQueryRef.current = query;
    // 更新已执行的查询语句，由下方统一的 useEffect 去执行 executeQuery + loadHistogram
    setExecutedQuery(query);
    // 自增搜索序号，作为强制触发信号：即使查询条件与上次完全相同（如相对时间 now-1h），
    // 也能用最新时间重新发起查询，避免 useEffect 因依赖未变而不执行
    setSearchNonce((n) => n + 1);
  }, [query]);

  // 处理加载更多（使用已执行的查询语句）
  const handleLoadMore = useCallback(() => {
    loadMore(executedQuery);
  }, [loadMore, executedQuery]);

  // 处理 Tail 模式 (Phase 6 实现)
  const handleTail = useCallback(() => {
    console.log('Tail mode - Phase 6');
  }, []);

  // 添加过滤条件到查询语句
  const handleAddFilter = useCallback((field: string, value: string) => {
    const newFilter = buildFieldFilter(field, value);

    setQuery((prev) => {
      if (!prev) return newFilter;
      return `${prev} AND ${newFilter}`;
    });
  }, []);

  // 从本次检索中排除（选中文本右键菜单触发）
  const handleExcludeFilter = useCallback((field: string, value: string) => {
    const excludeFilter = `NOT ${buildFieldFilter(field, value)}`;

    setQuery((prev) => {
      if (!prev) return excludeFilter;
      return `${prev} AND ${excludeFilter}`;
    });
  }, []);

  // 移除过滤条件（取消 checkbox 时）
  const handleRemoveFilter = useCallback((field: string, value: string) => {
    const filterStr = buildFieldFilter(field, value);
    setQuery((prev) => {
      // 移除 " AND filterStr" 或 "filterStr AND " 或 "filterStr"
      let next = prev
        .replace(new RegExp(`\\s*AND\\s+${filterStr.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}`, 'g'), '')
        .replace(new RegExp(`${filterStr.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\s*AND\\s*`, 'g'), '')
        .replace(new RegExp(`^${filterStr.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`, 'g'), '')
        .trim();
      return next;
    });
  }, []);

  // 直方图 xAxis 时间范围，跟随每次查询实时解析（避免相对时间如 'now' 被 memo 缓存导致不更新）
  const [range, setRange] = useState<{ start: number; end: number } | undefined>(undefined);

  // 前端日志打开 Session 链路所需的时间范围（毫秒时间戳），由 filter.range 解析得到。
  const getSessionTimeRange = useCallback(() => {
    if (!filter.range) return undefined;
    try {
      const { start, end } = parseRange({
        start: filter.range.start as any,
        end: filter.range.end as any,
      });
      return {
        start_time: moment(start).valueOf(),
        end_time: moment(end).valueOf(),
      };
    } catch {
      return undefined;
    }
  }, [filter.range]);

  return (
    <div className={styles.logModule}>
      <SearchBar
        query={query}
        onQueryChange={setQuery}
        onSearch={handleSearch}
        onTail={handleTail}
        loading={loading}
        tailDisabled={true}
        allFields={allFields}
        getFieldValuesAsync={getFieldValuesAsync}
        quickFilters={feType === 'frontend' ? FRONTEND_QUICK_FILTERS : undefined}
      />
      <div className={styles.content}>
        <FieldControl
          allFields={allFields}
          selectedFields={selectedFields}
          onChange={updateSelectedFields}
          loading={fieldLoading}
          onFetchValues={getFieldValuesAsync}
          onAddFilter={handleAddFilter}
          onRemoveFilter={handleRemoveFilter}
          refreshTrigger={`${executedQuery}|${serviceName}|${filter.namespace}|${JSON.stringify(filter.range)}`}
        />
        <ContentArea
          logs={logs}
          loading={loading}
          refreshing={refreshing}
          selectedFields={selectedFields}
          query={query}
          histogramData={histogramData}
          histogramLoading={histogramLoading}
          histogramVisible={histogramVisible}
          onHistogramVisibleChange={setHistogramVisible}
          histogramDrillDown={histogramDrillDown}
          onHistogramDrillDownChange={setHistogramDrillDown}
          direction={direction}
          onDirectionChange={setDirection}
          hasMore={hasMore}
          onLoadMore={handleLoadMore}
          onHistogramRangeSelect={handleHistogramRangeSelect}
          onHistogramUndo={handleHistogramUndo}
          canHistogramUndo={canUndo}
          totalHits={totalHits}
          range={range}
          onAddFilter={handleAddFilter}
          onExcludeFilter={handleExcludeFilter}
          allFields={allFields}
          updateSelectedFields={updateSelectedFields}
          getFieldValuesAsync={getFieldValuesAsync}
          feType={feType}
          namespace={filter.namespace}
          getSessionTimeRange={getSessionTimeRange}
          active={active}
        />
      </div>
    </div>
  );
};

export default LogModule;
