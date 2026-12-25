import React from 'react';
import ControlBar from '../ControlBar';
import LogList from '../LogList';
import { LogEntry, HistogramData, SortDirection, FieldNameItem } from '../../types';
import styles from './index.module.less';

interface ContentAreaProps {
  logs: LogEntry[];
  loading: boolean;
  refreshing?: boolean;
  /** 已选字段列表（有序） */
  selectedFields: string[];
  /** 查询语句，用于高亮关键词 */
  query: string;
  histogramData: HistogramData;
  histogramLoading?: boolean;
  histogramVisible: boolean;
  onHistogramVisibleChange: (visible: boolean) => void;
  histogramDrillDown: boolean;
  onHistogramDrillDownChange: (drillDown: boolean) => void;
  direction: SortDirection;
  onDirectionChange: (direction: SortDirection) => void;
  hasMore: boolean;
  onLoadMore?: () => void;
  /** 直方图拖选回调 */
  onHistogramRangeSelect?: (start: number, end: number) => void;
  /** 撤销回调 */
  onHistogramUndo?: () => void;
  /** 是否可撤销 */
  canHistogramUndo?: boolean;
  /** 查看上下文回调 (Phase 7 实现) */
  onViewContext?: (log: LogEntry) => void;
  /** 查看 Trace 回调 (Phase 7 实现) */
  onViewTrace?: (traceId: string) => void;
  /** 总命中数（从直方图数据提取） */
  totalHits?: number;
  onDownload?: () => void;
  range?: {
    start: number;
    end: number;
  };
  /** 添加过滤条件回调 */
  onAddFilter?: (field: string, value: string) => void;
  /** 从本次检索中排除回调 */
  onExcludeFilter?: (field: string, value: string) => void;
  /** 所有可用字段（用于上下文 Drawer 的显示字段功能） */
  allFields: FieldNameItem[];
  /** 更新已选字段 */
  updateSelectedFields: (fields: string[]) => void;
  /** 异步获取字段值（用于上下文 Drawer 的 QueryBuilder） */
  getFieldValuesAsync?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
  /** 前端/后端日志区分：frontend 为前端监控，severity 颜色按前端日志区分 */
  feType?: 'frontend' | 'backend';
  /** 命名空间，用于打开 Session Drawer */
  namespace?: string;
  /** 打开 Session 链路时实时计算时间范围（毫秒时间戳），解决相对时间不更新的问题 */
  getSessionTimeRange?: () => { start_time: number; end_time: number } | undefined;
  /** 当前列表是否激活（隐藏面板不响应 URL 驱动弹窗） */
  active?: boolean;
}

const ContentArea: React.FC<ContentAreaProps> = ({
  logs,
  loading,
  refreshing,
  selectedFields,
  query,
  histogramData,
  histogramLoading = false,
  histogramVisible,
  onHistogramVisibleChange,
  histogramDrillDown,
  onHistogramDrillDownChange,
  direction,
  onDirectionChange,
  hasMore,
  onLoadMore,
  onHistogramRangeSelect,
  onHistogramUndo,
  canHistogramUndo = false,
  onViewContext,
  onViewTrace,
  totalHits,
  onDownload,
  range,
  onAddFilter,
  onExcludeFilter,
  allFields,
  updateSelectedFields,
  getFieldValuesAsync,
  feType = 'backend',
  namespace,
  getSessionTimeRange,
  active = true,
}) => {
  return (
    <div className={styles.contentArea}>
      <ControlBar
        histogramVisible={histogramVisible}
        onHistogramVisibleChange={onHistogramVisibleChange}
        histogramDrillDown={histogramDrillDown}
        onHistogramDrillDownChange={onHistogramDrillDownChange}
        direction={direction}
        onDirectionChange={onDirectionChange}
        totalCount={logs.length}
        totalHits={totalHits}
        histogramData={histogramData}
        histogramLoading={histogramLoading}
        onHistogramRangeSelect={onHistogramRangeSelect}
        onHistogramUndo={onHistogramUndo}
        canHistogramUndo={canHistogramUndo}
        onDownload={onDownload}
        range={range}
      />
      <LogList
        logs={logs}
        loading={loading}
        refreshing={refreshing}
        selectedFields={selectedFields}
        query={query}
        hasMore={hasMore}
        onLoadMore={onLoadMore}
        onViewContext={onViewContext}
        onViewTrace={onViewTrace}
        onAddFilter={onAddFilter}
        onExcludeFilter={onExcludeFilter}
        allFields={allFields}
        updateSelectedFields={updateSelectedFields}
        getFieldValuesAsync={getFieldValuesAsync}
        feType={feType}
        namespace={namespace}
        getSessionTimeRange={getSessionTimeRange}
        active={active}
      />
    </div>
  );
};

export default ContentArea;
