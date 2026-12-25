/** 日志模块 filter 参数 (从 APM 看板传入) */
export interface LogFilter {
  service_name: string;
  /** 前端监控的服务名（feType='frontend' 时以此字段为准） */
  fe_service_name?: string;
  namespace: string;
  range?: {
    start: string | number;
    end: string | number;
  };
  instance?: string;
}

/** 日志查询参数 */
export interface LogQueryParams {
  query: string;
  start: number;
  end: number;
  limit: number;
  offset: number;
  /** 排序方式 0: asc 1: desc */
  sortType?: number;
}

/** 日志条目 (单条日志) */
export interface LogEntry {
  /** 日志索引 (用于唯一标识) */
  idx?: number;
  _time?: string;
  _stream_id?: string;
  _stream?: string;
  _msg?: string;
  severity?: string;
  'service.name'?: string;
  'service.namespace'?: string;
  'service.instance.id'?: string;
  'eagleeye.version'?: string;
  /** 其他动态字段 */
  [key: string]: any;
}

/** 日志查询响应 (stream 单条) */
export interface LogQueryStreamItem {
  idx?: number;
  hasMore?: boolean;
  log?: LogEntry;
}

/** 字段配置 */
export interface FieldConfig {
  name: string;
  visible: boolean;
  order: number;
  hits?: number;
}

/** 直方图数据 bucket（已废弃，保留兼容） */
export interface HistogramBucket {
  timestamp: number;
  count: number;
}

/** 直方图系列数据 */
export interface HistogramSeries {
  name: string; // 系列名称（如 "DEBUG", "INFO"）
  data: [number, number][]; // [[timestamp(ms), count], ...]
  color?: string; // 可选颜色
}

/** 直方图完整数据 */
export interface HistogramData {
  series: HistogramSeries[]; // 系列数组
  isStacked: boolean; // 是否堆叠
  totalHits?: number; // 总命中数（所有 hits 的 total 之和）
}

/** 直方图响应数据 Hit 项 */
export interface HistogramHit {
  fields: { [key: string]: string }; // { severity: "DEBUG" } 或 {}
  timestamps: number[]; // 毫秒时间戳
  values: number[];
  total: number;
}

/** 字段名列表项 */
export interface FieldNameItem {
  value: string;
  hits: number;
}

/** 排序方向 */
export type SortDirection = 'forward' | 'backward';
