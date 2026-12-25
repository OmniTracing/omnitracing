import { timeRangeUnix } from '@/components/TimeRangePicker';
import { GetMetricRange } from '@/services/metric';

/**
 * 前端监控 —— 指标公共模块
 * 供「数据总览(Overview)」与「应用列表(appList)」等页面复用，
 * 统一指标类型、PromQL 模板、即时查询与展示值计算逻辑。
 */

export type FeMetricKey =
  | 'pv'
  | 'uv'
  | 'firstScreen'
  | 'jsError'
  | 'jsErrorRate'
  | 'apiCount'
  | 'apiSuccessRate'
  | 'apiFailCount'
  | 'apiDuration'
  | 'staticCount'
  | 'staticSuccessRate'
  | 'staticFailCount'
  | 'staticDuration';

/** 前端监控指标字段（值缺失时为 null） */
export type FeMetrics = Record<FeMetricKey, number | null>;

/** 指标空值常量（初始状态 / 参数不完整时的兜底） */
export const EMPTY_FE_METRICS: FeMetrics = {
  pv: null,
  uv: null,
  firstScreen: null,
  jsError: null,
  jsErrorRate: null,
  apiCount: null,
  apiSuccessRate: null,
  apiFailCount: null,
  apiDuration: null,
  staticCount: null,
  staticSuccessRate: null,
  staticFailCount: null,
  staticDuration: null,
};

/** 即时查询单个指标，返回标量数值（失败或空值返回 null） */
export const fetchInstantMetric = async (query: string, start: number, end: number): Promise<number | null> => {
  try {
    const step = Math.max(end - start, 1);
    const res = await GetMetricRange({ query, start, end, step });
    const values = res?.data?.result?.[0]?.values ?? [];
    const latest = values[values.length - 1]?.[1];
    if (latest === undefined || latest === null || latest === '') return null;
    const num = Number(latest);
    return Number.isFinite(num) ? num : null;
  } catch (err) {
    console.error('获取指标失败:', query, err);
    return null;
  }
};

/** 即时查询向量指标，返回每条序列的 labels + 数值（失败时返回空数组） */
export interface InstantVectorPoint {
  labels: Record<string, string>;
  value: number;
}

export const fetchInstantVector = async (query: string, start: number, end: number): Promise<InstantVectorPoint[]> => {
  try {
    const step = Math.max(end - start, 1);
    const res = await GetMetricRange({ query, start, end, step });
    const list = res?.data?.result || [];
    return list
      .map((item: any) => {
        const raw = item?.values?.[item?.values?.length - 1]?.[1];
        const num = Number(raw);
        return {
          labels: item?.metric || {},
          value: Number.isFinite(num) ? num : NaN,
        };
      })
      .filter((item: InstantVectorPoint) => Number.isFinite(item.value));
  } catch (err) {
    console.error('获取向量指标失败:', query, err);
    return [];
  }
};

export type RangeMetricPoint = [number, number | null];

/** 将 Prometheus query_range values 转为时间序列点（毫秒时间戳） */
export const normalizeRangeValues = (values: [number, string][]): RangeMetricPoint[] => {
  return values
    .map(([ts, v]) => {
      const num = Number(v);
      return [ts * 1000, Number.isFinite(num) ? num : null] as RangeMetricPoint;
    })
    .sort((a, b) => a[0] - b[0]);
};

/** 范围查询单个指标（取第一条序列） */
export const fetchRangeMetric = async (query: string, start: number, end: number, step: number): Promise<RangeMetricPoint[]> => {
  try {
    const res = await GetMetricRange({ query, start, end, step });
    const values = res?.data?.result?.[0]?.values ?? [];
    return normalizeRangeValues(values);
  } catch (err) {
    console.error('获取范围指标失败:', query, err);
    return [];
  }
};

/** 统一 step 计算：优先使用 realStep，其次按区间动态估算 */
export const resolveRangeStep = (realStep: any, start: number, end: number, fallbackPoints = 720): number => {
  const parsed = Number(realStep);
  if (Number.isFinite(parsed) && parsed > 0) {
    return Math.max(Math.floor(parsed), 1);
  }
  return Math.max(Math.floor((end - start) / fallbackPoints), 1);
};

/** 前端监控通用标签匹配 */
export const buildFeLabelMatcher = (service: string, namespace: string): string => `service_name=~"${service}", service_namespace=~"${namespace}"`;

/** PV 趋势图 PromQL：窗口与 step 对齐，确保跨页面口径一致 */
export const buildPvTrendQuery = (label: string, step: number): string => {
  const windowSec = Math.max(Math.floor(step), 60);
  return `sum(increase(fe_pv_log_cnt{${label}}[${windowSec}s]))`;
};

/** 标签过滤模板：$service / $namespace / $__range 为占位符，由 fetchMetrics 统一替换 */
const LABEL = `service_name=~"$service", service_namespace=~"$namespace"`;

/** 生成指标 PromQL 模板（以 Overview 口径为准） */
export const buildMetricQls = (): Record<keyof FeMetrics, string> => ({
  pv: `sum(increase(fe_pv_log_cnt{${LABEL}}[$__range]))`,
  uv: `sum(increase(fe_pv_uv_cnt_1d{${LABEL}}[$__range]))`,
  firstScreen: `sum(rate(fe_page_performance_firstScreenTiming_sum{${LABEL}}[$__range])) / sum(rate(fe_page_performance_firstScreenTiming_count{${LABEL}}[$__range]))`,
  jsError: `sum(increase(fe_normal_js_err_cnt{${LABEL}}[$__range]))`,
  jsErrorRate: `sum(increase(fe_normal_js_err_cnt{${LABEL}}[$__range])) / sum(increase(fe_normal_log_cnt{${LABEL}}[$__range]))`,
  apiCount: `sum(increase(fe_api_log_cnt{${LABEL}}[$__range]))`,
  apiSuccessRate: `1 - sum(increase(fe_api_status_err_cnt{${LABEL}}[$__range])) / sum(increase(fe_api_log_cnt{${LABEL}}[$__range]))`,
  apiFailCount: `sum(increase(fe_api_status_err_cnt{${LABEL}}[$__range]))`,
  apiDuration: `sum(increase(fe_api_duration_sum{${LABEL}}[$__range])) / sum(increase(fe_api_duration_count{${LABEL}}[$__range]))`,
  staticCount: `sum(increase(fe_assets_speed_log_cnt{${LABEL}}[$__range]))`,
  staticSuccessRate: `sum(increase(fe_assets_speed_status_succ_cnt{${LABEL}}[$__range])) / sum(increase(fe_assets_speed_log_cnt{${LABEL}}[$__range]))`,
  staticFailCount: `sum(increase(fe_assets_speed_log_cnt{${LABEL}}[$__range])) - sum(increase(fe_assets_speed_status_succ_cnt{${LABEL}}[$__range]))`,
  staticDuration: `sum(increase(fe_assets_speed_duration_sum{${LABEL}}[$__range])) / sum(increase(fe_assets_speed_duration_count{${LABEL}}[$__range]))`,
});

/** 根据 service / namespace / range 并行拉取全部指标 */
export const fetchMetrics = async (service: string, namespace: string, range: any): Promise<FeMetrics> => {
  if (!service || !namespace || !range) return EMPTY_FE_METRICS;
  const { start, end } = timeRangeUnix(range);
  const rangeStr = `${end - start}s`;
  const buildQl = (expr: string) =>
    expr
      .replace(/\$service/g, service)
      .replace(/\$namespace/g, namespace)
      .replace(/\$__range/g, rangeStr);

  const qls = buildMetricQls();
  const entries = await Promise.all(Object.entries(qls).map(async ([key, ql]) => [key, await fetchInstantMetric(buildQl(ql), start, end)] as const));
  return Object.fromEntries(entries) as unknown as FeMetrics;
};

/** 展示值计算：缺失回退 0，成功率 / 错误率为 0~1 小数，需乘 100 转百分比 */
export const buildMetricsDisplay = (metrics: FeMetrics) => ({
  pv: metrics.pv ?? 0,
  uv: metrics.uv ?? 0,
  firstScreen: metrics.firstScreen ?? 0,
  jsError: metrics.jsError ?? 0,
  jsErrorRate: metrics.jsErrorRate !== null ? metrics.jsErrorRate * 100 : 0,
  apiCount: metrics.apiCount ?? 0,
  apiSuccessRate: metrics.apiSuccessRate !== null ? metrics.apiSuccessRate * 100 : 0,
  apiFailCount: metrics.apiFailCount ?? 0,
  apiDuration: metrics.apiDuration ?? 0,
  staticCount: metrics.staticCount ?? 0,
  staticSuccessRate: metrics.staticSuccessRate !== null ? metrics.staticSuccessRate * 100 : 0,
  staticFailCount: metrics.staticFailCount ?? 0,
  staticDuration: metrics.staticDuration ?? 0,
});
