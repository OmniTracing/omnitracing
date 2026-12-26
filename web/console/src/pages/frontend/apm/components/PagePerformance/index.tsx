import React, { useState, useEffect, useMemo, useRef } from 'react';
import { Card, Empty, Spin, Tooltip } from 'antd';
import { ArrowUpOutlined, ArrowDownOutlined, QuestionCircleOutlined } from '@ant-design/icons';
import { timeRangeUnix } from '@/components/TimeRangePicker';
import { fetchInstantMetric } from '@/pages/frontend/services/metrics';
import * as echarts from 'echarts';
import styles from './index.module.less';

const LABEL = `service_name=~"$service", service_namespace=~"$namespace"`;

/**
 * 页面性能看板
 * 基于 fe_page_performance_*（页面加载各阶段）与 fe_web_vitals_*（核心 Web 指标）两类 Prometheus histogram 指标：
 *   - 各阶段平均耗时 = sum(increase(_sum)) / sum(increase(_count))
 *   - 达标率（Core Web Vitals 良好占比）= sum(increase(_bucket{le="阈值"})) / sum(increase(_count))
 *   - 3s 开率 = sum(increase(firstScreenTiming_bucket{le="3000"})) / sum(increase(firstScreenTiming_count))
 *   - 采样数量 = sum(increase(fe_page_performance_log_cnt))
 */

/** 页面加载阶段定义（顺序即瀑布图从上到下的顺序） */
const PHASES = [
  { key: 'dnsLookup', label: 'DNS查询', color: '#5b8ff9' },
  { key: 'tcp', label: 'TCP连接', color: '#61ddaa' },
  { key: 'ssl', label: 'SSL建连', color: '#65789b' },
  { key: 'ttfb', label: '首字节', color: '#f6bd16' },
  { key: 'contentDownload', label: '内容传输', color: '#7262fd' },
  { key: 'domParse', label: 'DOM解析', color: '#78d3f8' },
  { key: 'resourceDownload', label: '资源加载', color: '#ff9845' },
] as const;

type PhaseKey = (typeof PHASES)[number]['key'];

const NICE_AXIS_STEPS = [1, 2, 2.5, 5, 10];

function computeAdaptiveAxisScale(totalMs: number): { max: number; interval: number; useSeconds: boolean } {
  const padded = Math.max(totalMs * 1.15, 100);
  const rawStep = padded / 8;
  const magnitude = Math.pow(10, Math.floor(Math.log10(rawStep)));
  const normalized = rawStep / magnitude;
  const factor = NICE_AXIS_STEPS.find((s) => normalized <= s) ?? 10;
  const interval = Math.max(10, factor * magnitude);
  const max = Math.ceil(padded / interval) * interval;
  return { max, interval, useSeconds: max >= 5000 };
}

function formatAxisTick(value: number, useSeconds: boolean): string {
  if (value === 0) return '0';
  if (useSeconds) return `${Number((value / 1000).toFixed(2))}s`;
  return `${Math.round(value)}ms`;
}

/** Core Web Vitals 定义（scale 用于把上报的毫秒值转成展示单位；goodLe 为 web-vitals 良好阈值对应的 bucket 边界） */
const WEB_VITALS = [
  { key: 'LCP', label: 'LCP', unit: 's', scale: 1000, goodLe: '2500', desc: '最大内容绘制：视口内最大内容元素渲染完成的时间' },
  { key: 'INP', label: 'INP', unit: 'ms', scale: 1, goodLe: '200', desc: '交互到下次绘制：用户交互到页面响应的延迟' },
  {
    key: 'CLS',
    label: 'CLS',
    unit: '',
    scale: 1,
    goodLe: '0.1',
    needsImprovementLe: '0.25',
    desc: '累积布局偏移：页面生命周期内意外布局偏移的累计分值',
  },
  { key: 'FCP', label: 'FCP', unit: 's', scale: 1000, goodLe: '1800', desc: '首次内容绘制：浏览器首次绘制任意文本/图片的时间' },
] as const;

type VitalKey = (typeof WEB_VITALS)[number]['key'];

/** 阶段平均耗时(ms) */
const phaseAvgQl = (metric: string, rangeStr: string, offsetStr = '') =>
  `sum(increase(${metric}_sum{${LABEL}}[${rangeStr}]${offsetStr})) / clamp_min(sum(increase(${metric}_count{${LABEL}}[${rangeStr}]${offsetStr})), 0.001)`;

/** Web Vitals 平均值(ms / 原始单位) */
const webVitalAvgQl = (name: string, rangeStr: string, offsetStr = '') =>
  `sum(increase(fe_web_vitals_${name}_sum{${LABEL}}[${rangeStr}]${offsetStr})) / clamp_min(sum(increase(fe_web_vitals_${name}_count{${LABEL}}[${rangeStr}]${offsetStr})), 0.001)`;

/** Web Vitals 达标率（<= 阈值 的样本占比） */
const vitalGoodRateQl = (name: string, le: string, rangeStr: string, offsetStr = '') =>
  `sum(increase(fe_web_vitals_${name}_bucket{${LABEL},le=\"${le}\"}[${rangeStr}]${offsetStr})) / clamp_min(sum(increase(fe_web_vitals_${name}_count{${LABEL}}[${rangeStr}]${offsetStr})), 0.001)`;

/** 采样数量（页面性能日志数） */
const sampleCountQl = (rangeStr: string, offsetStr = '') => `sum(increase(fe_page_performance_log_cnt{${LABEL}}[${rangeStr}]${offsetStr}))`;

/** 3s 开率：首屏时间 <= 3000ms 的样本占比 */
const threeSecRateQl = (rangeStr: string, offsetStr = '') =>
  `sum(increase(fe_page_performance_firstScreenTiming_bucket{${LABEL},le=\"3000\"}[${rangeStr}]${offsetStr})) / clamp_min(sum(increase(fe_page_performance_firstScreenTiming_count{${LABEL}}[${rangeStr}]${offsetStr})), 0.001)`;
interface Snapshot {
  /** 各阶段平均耗时(ms) */
  phases: Partial<Record<PhaseKey, number | null>>;
  /** 首屏时间(ms) */
  firstScreen: number | null;
  /** Web Vitals 平均值（上报原始单位，LCP/FCP 为 ms，CLS 为原始小数） */
  webVitals: Partial<Record<VitalKey, number | null>>;
  /** Web Vitals 达标率(0~1) */
  vitalGoodRate: Partial<Record<VitalKey, number | null>>;
  /** CLS 需改进区间占比(0.1 < CLS <= 0.25)，0~1 */
  clsNeedsImprovement: number | null;
  /** 采样数量 */
  sampleCount: number | null;
  /** 3s 开率 (0~1) */
  threeSecRate: number | null;
}

interface WaterfallRenderApi {
  value: (idx: number) => number | string;
  coord: (val: [number, number]) => [number, number];
}

function renderWaterfallItem(_params: unknown, api: WaterfallRenderApi) {
  const categoryIndex = Number(api.value(0));
  const start = Number(api.value(1));
  const end = Number(api.value(2));
  const color = String(api.value(4));
  const yCategory = api.coord([0, categoryIndex])[1];
  const xStart = api.coord([start, categoryIndex])[0];
  const xEnd = api.coord([end, categoryIndex])[0];
  const barHeight = 18;
  const dur = end - start;
  return {
    type: 'group',
    children: [
      {
        type: 'rect',
        shape: { x: xStart, y: yCategory - barHeight / 2, width: Math.max(xEnd - xStart, 1), height: barHeight, r: 2 },
        style: { fill: color },
      },
      {
        type: 'text',
        style: {
          x: xEnd + 6,
          y: yCategory,
          text: dur <= 0 ? '0.00ms' : `${dur.toFixed(2)}ms`,
          textVerticalAlign: 'middle',
          fill: '#3867d6',
          fontSize: 12,
        },
      },
    ],
  };
}

function buildWaterfallOption(current: Snapshot | null): echarts.EChartsCoreOption {
  if (!current) return {};
  const rows = PHASES.map((p) => ({ label: p.label, color: p.color, duration: current.phases[p.key] ?? 0 }));
  let cumulative = 0;
  const rowData = rows.map((r) => {
    const start = cumulative;
    const end = cumulative + r.duration;
    cumulative += r.duration;
    return { ...r, start, end };
  });
  const fs = current.firstScreen;
  const categories = fs != null ? [...rows.map((r) => r.label), '首屏时间'] : rows.map((r) => r.label);
  const { max: maxX, interval: axisInterval, useSeconds } = computeAdaptiveAxisScale(Math.max(cumulative, fs ?? 0, 1));
  const renderData = fs != null ? [...rowData, { label: '首屏时间', color: '#f5222d', start: 0, end: fs }] : rowData;
  const data = renderData.map((d, idx) => ({
    value: [idx, d.start, d.end, d.label, d.color],
    itemStyle: { color: d.color },
    label: { show: true, formatter: `${d.end - d.start <= 0 ? 0 : (d.end - d.start).toFixed(2)}ms` },
  }));

  return {
    title: { text: '页面加载瀑布图', left: 10, top: 4, textStyle: { fontSize: 14, fontWeight: 600, color: 'rgba(0,0,0,0.85)' } },
    grid: { left: 90, right: 95, top: 50, bottom: 30, containLabel: false },
    tooltip: {
      trigger: 'item',
      formatter: (params: { value: [number, number, number, string] }) => {
        const [, start, end, name] = params.value;
        return `<b>${name}</b><br/>开始: ${start.toFixed(2)}ms<br/>结束: ${end.toFixed(2)}ms<br/>耗时: ${(end - start).toFixed(2)}ms`;
      },
    },
    xAxis: {
      type: 'value',
      min: 0,
      max: maxX,
      interval: axisInterval,
      axisLabel: { formatter: (val: number) => formatAxisTick(val, useSeconds), hideOverlap: true, color: '#5f6673', fontSize: 12 },
      splitLine: { show: true, lineStyle: { color: '#f0f0f0' } },
      axisLine: { show: false },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'category',
      data: categories,
      inverse: true,
      axisLabel: { color: '#5f6673', fontSize: 12 },
      axisLine: { lineStyle: { color: '#d9d9d9' } },
      axisTick: { show: false },
      splitLine: { show: false },
    },
    series: [{ type: 'custom', renderItem: renderWaterfallItem, encode: { x: [1, 2], y: 0 }, data }],
  };
}

const EMPTY_SNAPSHOT: Snapshot = {
  phases: {},
  firstScreen: null,
  webVitals: {},
  vitalGoodRate: {},
  clsNeedsImprovement: null,
  sampleCount: null,
  threeSecRate: null,
};

/** 查询指定时间范围内的全部页面性能指标快照 */
const fetchSnapshot = async (service: string, namespace: string, rangeStr: string, start: number, end: number, offsetStr = ''): Promise<Snapshot> => {
  const buildQl = (expr: string) => expr.replace(/\$service/g, service).replace(/\$namespace/g, namespace);

  const phaseKeys = PHASES.map((p) => p.key);
  const [phaseValues, firstScreen, webVitalValues, goodRateValues, clsGood, clsNeeds, sampleCount, threeSecRate] = await Promise.all([
    Promise.all(phaseKeys.map((k) => fetchInstantMetric(buildQl(phaseAvgQl(`fe_page_performance_${k}`, rangeStr, offsetStr)), start, end))),
    fetchInstantMetric(buildQl(phaseAvgQl('fe_page_performance_firstScreenTiming', rangeStr, offsetStr)), start, end),
    Promise.all(WEB_VITALS.map((v) => fetchInstantMetric(buildQl(webVitalAvgQl(v.key, rangeStr, offsetStr)), start, end))),
    Promise.all(WEB_VITALS.map((v) => fetchInstantMetric(buildQl(vitalGoodRateQl(v.key, v.goodLe, rangeStr, offsetStr)), start, end))),
    fetchInstantMetric(buildQl(vitalGoodRateQl('CLS', '0.1', rangeStr, offsetStr)), start, end),
    fetchInstantMetric(buildQl(vitalGoodRateQl('CLS', '0.25', rangeStr, offsetStr)), start, end),
    fetchInstantMetric(buildQl(sampleCountQl(rangeStr, offsetStr)), start, end),
    fetchInstantMetric(buildQl(threeSecRateQl(rangeStr, offsetStr)), start, end),
  ]);

  const phases: Partial<Record<PhaseKey, number | null>> = {};
  phaseKeys.forEach((k, i) => (phases[k] = phaseValues[i]));

  const webVitals: Partial<Record<VitalKey, number | null>> = {};
  WEB_VITALS.forEach((v, i) => (webVitals[v.key] = webVitalValues[i]));

  const vitalGoodRate: Partial<Record<VitalKey, number | null>> = {};
  WEB_VITALS.forEach((v, i) => (vitalGoodRate[v.key] = goodRateValues[i]));

  const clsNeedsImprovement = clsGood != null && clsNeeds != null ? Math.max((clsNeeds ?? 0) - (clsGood ?? 0), 0) : null;

  return { phases, firstScreen, webVitals, vitalGoodRate, clsNeedsImprovement, sampleCount, threeSecRate };
};

/** 环比百分比：(当前 - 前1天) / |前1天| * 100，无法计算返回 null */
const calcTrend = (cur: number | null, prev: number | null): number | null => {
  if (cur == null || prev == null || prev === 0) return null;
  return ((cur - prev) / Math.abs(prev)) * 100;
};

/** 累加若干阶段平均耗时（串行模型），任一阶段缺失则整体返回 null */
const sumPhases = (phases: Partial<Record<PhaseKey, number | null>>, keys: PhaseKey[]): number | null => {
  const vals = keys.map((k) => phases[k]).filter((v): v is number => v != null);
  if (vals.length === 0) return null;
  return vals.reduce((a, b) => a + b, 0);
};

/** 环比展示组件 */
const Trend: React.FC<{ cur: number | null; prev: number | null }> = ({ cur, prev }) => {
  const pct = calcTrend(cur, prev);
  if (pct == null) return <span className={styles.trendEmpty}>对比前1天 -</span>;
  const up = pct >= 0;
  return (
    <span className={styles.trendLine}>
      对比前1天{' '}
      <span className={up ? styles.trendUp : styles.trendDown}>
        {up ? <ArrowUpOutlined /> : <ArrowDownOutlined />}
        {Math.abs(pct).toFixed(2)}%
      </span>
    </span>
  );
};

const PagePerformance: React.FC<{ filter: any; active?: boolean }> = ({ filter, active = false }) => {
  const [loading, setLoading] = useState(true);
  const [current, setCurrent] = useState<Snapshot | null>(null);
  const [previous, setPrevious] = useState<Snapshot | null>(null);

  useEffect(() => {
    if (!active) {
      setLoading(false);
      return;
    }
    if (!filter?.fe_service_name || !filter?.namespace || !filter?.range) {
      setCurrent(null);
      setPrevious(null);
      setLoading(false);
      return;
    }
    const { start, end } = timeRangeUnix(filter.range);
    const rangeStr = `${end - start}s`;

    setLoading(true);
    Promise.all([
      fetchSnapshot(filter.fe_service_name, filter.namespace, rangeStr, start, end, ''),
      fetchSnapshot(filter.fe_service_name, filter.namespace, rangeStr, start, end, ' offset 1d'),
    ])
      .then(([cur, prev]) => {
        console.log('当前快照:', cur);
        console.log('前1天快照:', prev);
        setCurrent(cur);
        setPrevious(prev);
      })
      .finally(() => setLoading(false));
  }, [active, filter?.fe_service_name, filter?.namespace, JSON.stringify(filter?.range)]);

  // 派生指标：DOM Ready 耗时（前 6 阶段之和）、页面完全加载耗时（7 阶段之和）
  const domReady = useMemo(
    () => (current ? sumPhases(current.phases, ['dnsLookup', 'tcp', 'ssl', 'ttfb', 'contentDownload', 'domParse']) : null),
    [current],
  );
  // 页面完全加载耗时 = 各阶段耗时之和；物理上完全加载一定晚于首屏，
  // 若指标口径导致「阶段之和 < 首屏时间」（典型因各阶段为均值、首屏为独立测量且含 JS 执行等额外耗时），
  // 取两者较大值兜底，避免出现「完全加载早于首屏」的逻辑矛盾。
  const fullLoad = useMemo(() => {
    if (!current) return null;
    const sum = sumPhases(
      current.phases,
      PHASES.map((p) => p.key),
    );
    return sum;
  }, [current]);
  const prevDomReady = useMemo(
    () => (previous ? sumPhases(previous.phases, ['dnsLookup', 'tcp', 'ssl', 'ttfb', 'contentDownload', 'domParse']) : null),
    [previous],
  );
  const prevFullLoad = useMemo(() => {
    if (!previous) return null;
    const sum = sumPhases(
      previous.phases,
      PHASES.map((p) => p.key),
    );
    if (sum == null) return previous.firstScreen;
    if (previous.firstScreen == null) return sum;
    return Math.max(sum, previous.firstScreen);
  }, [previous]);

  // 瀑布图（甘特图）echarts custom 系列配置
  const waterfallOption = useMemo<echarts.EChartsCoreOption>(() => buildWaterfallOption(current), [current]);

  // echarts 容器 ref 及渲染
  const waterfallRef = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!waterfallRef.current || !current) return;
    let chart: echarts.ECharts | null = null;
    const raf = requestAnimationFrame(() => {
      if (!waterfallRef.current) return;
      chart = echarts.init(waterfallRef.current);
      chart.setOption(waterfallOption);
    });
    const handleResize = () => chart?.resize();
    window.addEventListener('resize', handleResize);
    return () => {
      cancelAnimationFrame(raf);
      window.removeEventListener('resize', handleResize);
      chart?.dispose();
    };
  }, [waterfallOption, current]);

  if (!active) {
    return <div />;
  }

  if (!filter?.fe_service_name || !filter?.namespace || !filter?.range) {
    return (
      <div className={styles.emptyWrap}>
        <Empty description='请先选择应用与命名空间' />
      </div>
    );
  }

  if (loading && !current) {
    return (
      <div className={styles.loadingWrap}>
        <Spin />
      </div>
    );
  }

  if (!current || (current.sampleCount == null && current.firstScreen == null)) {
    return (
      <div className={styles.emptyWrap}>
        <Empty description='暂无页面性能数据，请确认已接入前端 SDK' />
      </div>
    );
  }

  return (
    <Spin spinning={loading}>
      <div className={styles.page}>
        {/* 瀑布图 */}
        <Card className={styles.block} size='small'>
          <div ref={waterfallRef} style={{ height: 360 }} />
        </Card>

        {/* Core Web Vitals */}
        <Card className={styles.block} size='small' title='Core Web Vitals （平均值）'>
          <div className={styles.vitalGrid}>
            {WEB_VITALS.map((v) => {
              const raw = current.webVitals[v.key] ?? null;
              const display = raw == null ? '-' : `${(raw / v.scale).toFixed(2)}${v.unit}`;
              const rate = current.vitalGoodRate[v.key] ?? null;
              return (
                <div key={v.key} className={styles.vitalCard}>
                  <div className={styles.vitalLabel}>
                    {v.label}
                    <Tooltip title={v.desc}>
                      <QuestionCircleOutlined className={styles.tipIcon} />
                    </Tooltip>
                  </div>
                  <div className={styles.vitalValue}>{display}</div>
                </div>
              );
            })}
          </div>
        </Card>

        {/* 加载指标 */}
        <Card className={styles.block} size='small'>
          <div className={styles.loadGrid}>
            <div className={styles.loadCard}>
              <div className={styles.loadLabel}>
                首屏时间
                <Tooltip title='页面首屏内容可见所消耗的耗时'>
                  <QuestionCircleOutlined className={styles.tipIcon} />
                </Tooltip>
              </div>
              <div className={styles.loadValueRow}>
                <span className={styles.loadValue}>{current.firstScreen == null ? '-' : current.firstScreen.toFixed(2)}</span>
                <span className={styles.loadUnit}>ms</span>
              </div>
              <Trend cur={current.firstScreen} prev={previous?.firstScreen ?? null} />
            </div>
            <div className={styles.loadCard}>
              <div className={styles.loadLabel}>
                首字节
                <Tooltip title='TTFB：从请求到收到服务器第一字节的耗时'>
                  <QuestionCircleOutlined className={styles.tipIcon} />
                </Tooltip>
              </div>
              <div className={styles.loadValueRow}>
                <span className={styles.loadValue}>{current.phases.ttfb == null ? '-' : (current.phases.ttfb as number).toFixed(2)}</span>
                <span className={styles.loadUnit}>ms</span>
              </div>
              <Trend cur={current.phases.ttfb ?? null} prev={previous?.phases.ttfb ?? null} />
            </div>
            <div className={styles.loadCard}>
              <div className={styles.loadLabel}>
                DOM Ready耗时
                <Tooltip title='HTML 解析完成、DOM 树构建就绪的耗时'>
                  <QuestionCircleOutlined className={styles.tipIcon} />
                </Tooltip>
              </div>
              <div className={styles.loadValueRow}>
                <span className={styles.loadValue}>{domReady == null ? '-' : domReady.toFixed(2)}</span>
                <span className={styles.loadUnit}>ms</span>
              </div>
              <Trend cur={domReady} prev={prevDomReady} />
            </div>
            {/* 指标待排查准确性 */}
            {/* <div className={styles.loadCard}>
            <div className={styles.loadLabel}>
              页面完全加载耗时
              <Tooltip title='全部资源（含图片/脚本）加载完成的总耗时'>
                <QuestionCircleOutlined className={styles.tipIcon} />
              </Tooltip>
            </div>
            <div className={styles.loadValueRow}>
              <span className={styles.loadValue}>{fullLoad == null ? '-' : fullLoad.toFixed(2)}</span>
              <span className={styles.loadUnit}>ms</span>
            </div>
            <Trend cur={fullLoad} prev={prevFullLoad} />
          </div> */}
            <div className={styles.loadCard}>
              <div className={styles.loadLabel}>
                采样数量
                <Tooltip title='上报的页面性能日志总条数'>
                  <QuestionCircleOutlined className={styles.tipIcon} />
                </Tooltip>
              </div>
              <div className={styles.loadValueRow}>
                <span className={styles.loadValue}>{current.sampleCount == null ? '-' : Math.round(current.sampleCount).toLocaleString()}</span>
                <span className={styles.loadUnit}>个</span>
              </div>
              <Trend cur={current.sampleCount} prev={previous?.sampleCount ?? null} />
            </div>
            <div className={styles.loadCard}>
              <div className={styles.loadLabel}>
                3s开率
                <Tooltip title='首屏时间 ≤ 3s 的页面占比'>
                  <QuestionCircleOutlined className={styles.tipIcon} />
                </Tooltip>
              </div>
              <div className={styles.loadValueRow}>
                <span className={styles.loadValue}>{current.threeSecRate == null ? '-' : (current.threeSecRate * 100).toFixed(3)}</span>
                <span className={styles.loadUnit}>%</span>
              </div>
              <Trend cur={current.threeSecRate} prev={previous?.threeSecRate ?? null} />
            </div>
            <div className={styles.loadCard}>
              <div className={styles.loadLabel}>
                INP
                <Tooltip title='交互到下次绘制：用户交互到页面响应的延迟'>
                  <QuestionCircleOutlined className={styles.tipIcon} />
                </Tooltip>
              </div>
              <div className={styles.loadValueRow}>
                <span className={styles.loadValue}>{current.webVitals.INP == null ? '-' : (current.webVitals.INP as number).toFixed(2)}</span>
                <span className={styles.loadUnit}>ms</span>
              </div>
              <Trend cur={current.webVitals.INP ?? null} prev={previous?.webVitals.INP ?? null} />
            </div>
          </div>
        </Card>
      </div>
    </Spin>
  );
};

export default PagePerformance;
