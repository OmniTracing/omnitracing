import React, { useState, useEffect, useMemo } from 'react';
import { useHistory, useLocation } from 'react-router-dom';
import { Card, Select, Button, Tooltip } from 'antd';
import { ArrowUpOutlined, ArrowDownOutlined, ArrowRightOutlined, CopyOutlined, QuestionCircleOutlined } from '@ant-design/icons';
import PageLayout from '@/components/pageLayout';
import { timeRangeUnix } from '@/components/TimeRangePicker';
import {
  fetchMetrics,
  buildMetricsDisplay,
  FeMetrics,
  EMPTY_FE_METRICS,
  fetchRangeMetric,
  resolveRangeStep,
  buildFeLabelMatcher,
  buildPvTrendQuery,
} from '@/pages/frontend/services/metrics';
import { getUvStats } from '@/services/trace';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import styles from './index.module.less';

/**
 * 前端监控 —— 数据总览
 * 数据已接入真实指标接口。
 */

// ======================== 通用图表组件 ========================

interface IChartProps {
  options: Highcharts.Options;
  height?: number;
}

const Chart: React.FC<IChartProps> = ({ options, height = 240 }) => {
  const mergedOptions: Highcharts.Options = {
    chart: {
      height,
      backgroundColor: 'transparent',
      spacing: [10, 10, 10, 10],
    },
    credits: { enabled: false },
    exporting: { enabled: false },
    ...options,
    title: {
      align: 'left',
      style: { fontSize: '14px', fontWeight: '600', color: 'rgba(0,0,0,0.85)' },
      ...(typeof options.title === 'object' ? options.title : {}),
    },
  };
  return <HighchartsReact highcharts={Highcharts} options={mergedOptions} />;
};

// ======================== 子组件 ========================

/** 数据总览指标卡片 */
interface IStatCardProps {
  title: string;
  tip?: string;
  value?: React.ReactNode;
  unit?: string;
  trend?: number;
  trendDesc?: React.ReactNode;
  extra?: React.ReactNode;
  children?: React.ReactNode;
  onClick?: () => void;
  clickable?: boolean;
  /** 可点击卡片右上角箭头的悬浮提示 */
  clickHint?: string;
}

const StatCard: React.FC<IStatCardProps> = ({ title, tip, value, unit, trend, trendDesc, extra, children, onClick, clickable, clickHint }) => {
  const handleKeyDown = (event: React.KeyboardEvent<HTMLDivElement>) => {
    if (!clickable || !onClick) return;
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      onClick();
    }
  };

  return (
    <div
      className={`${styles.statCard}${clickable ? ` ${styles.statCardClickable}` : ''}`}
      onClick={onClick}
      onKeyDown={handleKeyDown}
      role={clickable ? 'button' : undefined}
      tabIndex={clickable ? 0 : undefined}
      aria-label={clickable ? `${title}，${clickHint ?? '查看日志'}` : undefined}
    >
      <div className={styles.statTitle}>
        {title}
        {tip && (
          <Tooltip title={tip}>
            <QuestionCircleOutlined className={styles.statTipIcon} onClick={(e) => e.stopPropagation()} />
          </Tooltip>
        )}
        {clickable && (
          <Tooltip title={clickHint ?? '查看日志'}>
            <span className={styles.statClickHint}>
              <ArrowRightOutlined className={styles.statClickHintIcon} />
            </span>
          </Tooltip>
        )}
      </div>
      {(value !== undefined || unit || trend !== undefined) && (
        <div className={styles.statValue}>
          <span className={styles.statValueMain}>
            <span className={styles.statNum}>{value}</span>
            {unit && <span className={styles.statUnit}>{unit}</span>}
          </span>
        </div>
      )}
      {(trendDesc || extra) && (
        <div className={styles.statFooter}>
          {trendDesc && <span className={styles.statTrendDesc}>{trendDesc}</span>}
          {extra}
        </div>
      )}
      {children && <div className={styles.statExtra}>{children}</div>}
    </div>
  );
};

interface IOverviewProps {
  filter: any;
  /** 跳转到日志 Tab 的回调（由父级 APM 传入，用于直接切换 Tab，避免依赖路由参数变化） */
  onJumpLog?: () => void;
}

const Overview: React.FC<IOverviewProps> = ({ filter, onJumpLog }) => {
  const history = useHistory();
  const location = useLocation();

  // 真实指标数据（通过公共模块 fetchMetrics 获取）
  const [metrics, setMetrics] = useState<FeMetrics>(EMPTY_FE_METRICS);
  // UV 数据（通过 uv-stats 接口单独获取，不再依赖 prometheus 指标 fe_pv_uv_cnt_1d）
  const [uv, setUv] = useState<number | null>(null);

  // 趋势图时序数据（通过 query_range 获取）
  const [rangeData, setRangeData] = useState<{
    pv: [number, number | null][];
    uv: [number, number | null][];
    apiCount: [number, number | null][];
    apiFail: [number, number | null][];
    apiTime: [number, number | null][];
    exception: [number, number | null][];
    performance: [number, number | null][];
  }>({
    pv: [],
    uv: [],
    apiCount: [],
    apiFail: [],
    apiTime: [],
    exception: [],
    performance: [],
  });

  // 获取所有指标数据
  useEffect(() => {
    if (!filter?.fe_service_name || !filter?.namespace || !filter?.range) {
      // fe_service_name 为空时重置指标数据，避免上一个应用的数据残留
      setMetrics(EMPTY_FE_METRICS);
      return;
    }
    fetchMetrics(filter.fe_service_name, filter.namespace, filter.range).then(setMetrics);
  }, [filter?.fe_service_name, filter?.namespace, JSON.stringify(filter?.range)]);

  // 获取 UV 数据（uv-stats 接口）
  useEffect(() => {
    if (!filter?.fe_service_name || !filter?.namespace || !filter?.range) {
      setUv(null);
      return;
    }
    const { start, end } = timeRangeUnix(filter.range);
    getUvStats({
      namespace: filter.namespace,
      start_time: start * 1000,
      end_time: end * 1000,
      service_name: filter.fe_service_name,
    })
      .then((res) => {
        // 返回结构：{ code: 0, data: 85, msg: "success" }，data 即 UV 数值
        const val = res?.data;
        setUv(val != null && Number.isFinite(Number(val)) ? Number(val) : null);
      })
      .catch(() => setUv(null));
  }, [filter?.fe_service_name, filter?.namespace, JSON.stringify(filter?.range)]);

  // 获取趋势图时序数据
  useEffect(() => {
    if (!filter?.fe_service_name || !filter?.namespace || !filter?.range) {
      // fe_service_name 为空时重置趋势图数据，避免上一个应用的图表残留
      setRangeData({ pv: [], uv: [], apiCount: [], apiFail: [], apiTime: [], exception: [], performance: [] });
      return;
    }
    const { start, end } = timeRangeUnix(filter.range);
    const step = resolveRangeStep(filter.realStep, start, end);
    const range = `${step}s`;
    // 替换 Grafana 变量
    const buildQl = (expr: string) =>
      expr
        .replace(/\$service/g, filter.fe_service_name)
        .replace(/\$namespace/g, filter.namespace)
        .replace(/\$__range/g, range);

    const label = buildFeLabelMatcher('$service', '$namespace');

    (async () => {
      const [pv, uv, apiCount, apiFail, apiTime, exception, performance] = await Promise.all([
        fetchRangeMetric(buildQl(buildPvTrendQuery(label, step)), start, end, step),
        fetchRangeMetric(buildQl(`sum(increase(fe_pv_uv_cnt_1d{${label}}[$__range]))`), start, end, step),
        fetchRangeMetric(buildQl(`sum by (service_name) (increase(fe_api_log_cnt{${label}}[$__range]))`), start, end, step),
        fetchRangeMetric(buildQl(`sum by (service_name) (increase(fe_api_status_err_cnt{${label}}[$__range]))`), start, end, step),
        fetchRangeMetric(
          buildQl(
            `sum by (service_name) (rate(fe_api_duration_sum{${label}}[$__range])) / clamp_min(sum by (service_name) (rate(fe_api_duration_count{${label}}[$__range])), 0.001)`,
          ),
          start,
          end,
          step,
        ),
        fetchRangeMetric(buildQl(`sum(increase(fe_normal_js_err_cnt{${label}}[$__range]))`), start, end, step),
        fetchRangeMetric(
          buildQl(
            `sum by (service_name) (increase(fe_page_performance_firstScreenTiming_sum{${label}}[$__range])) / clamp_min(sum by (service_name) (increase(fe_page_performance_firstScreenTiming_count{${label}}[$__range])), 0.001)`,
          ),
          start,
          end,
          step,
        ),
      ]);
      setRangeData({ pv, uv, apiCount, apiFail, apiTime, exception, performance });
    })();
  }, [filter?.fe_service_name, filter?.namespace, filter?.realStep, JSON.stringify(filter?.range)]);

  const display = buildMetricsDisplay(metrics);

  // 趋势图 option
  const pageVisitOption = useMemo<Highcharts.Options>(
    () => ({
      title: { text: '页面访问' },
      colors: Highcharts.getOptions().colors,
      tooltip: { shared: true, valueDecimals: 0 },
      legend: { align: 'right', verticalAlign: 'top', floating: true, x: -10, y: 0 },
      xAxis: { type: 'datetime' },
      yAxis: { title: { text: undefined }, allowDecimals: false },
      plotOptions: { series: { marker: { enabled: false } } },
      series: [
        { type: 'areaspline', name: 'PV', data: rangeData.pv, fillOpacity: 0.1 },
        { type: 'spline', name: 'UV', data: rangeData.uv },
      ],
    }),
    [rangeData.pv, rangeData.uv],
  );

  const apiOption = useMemo<Highcharts.Options>(
    () => ({
      title: { text: 'API视图' },
      colors: Highcharts.getOptions().colors,
      tooltip: { shared: true, valueDecimals: 0 },
      legend: { align: 'right', verticalAlign: 'top', floating: true, x: -10, y: 0 },
      xAxis: { type: 'datetime' },
      yAxis: [
        { title: { text: undefined }, allowDecimals: false },
        {
          title: { text: undefined },
          opposite: true,
          labels: {
            formatter: function (this: any) {
              const v = this.value;
              return v >= 1000 ? `${v / 1000} s` : `${v} ms`;
            },
          },
        },
      ],
      plotOptions: { series: { marker: { enabled: false } } },
      series: [
        { type: 'spline', name: '样本数', data: rangeData.apiCount },
        { type: 'spline', name: '失败次数', data: rangeData.apiFail },
        { type: 'spline', name: '耗时平均值', yAxis: 1, data: rangeData.apiTime, tooltip: { valueSuffix: ' ms' } },
      ],
    }),
    [rangeData.apiCount, rangeData.apiFail, rangeData.apiTime],
  );

  const exceptionOption = useMemo<Highcharts.Options>(() => {
    const values = rangeData.exception.map((d) => d[1]).filter((v): v is number => v !== null);
    const maxValue = values.length ? Math.max(...values) : 0;
    return {
      title: { text: '异常视图' },
      colors: ['#1f62e0'],
      tooltip: { shared: true, valueDecimals: 0 },
      legend: { enabled: false },
      xAxis: { type: 'datetime' },
      yAxis: {
        title: { text: undefined },
        allowDecimals: false,
        min: 0,
        max: maxValue > 0 ? maxValue : 2,
      },
      plotOptions: { series: { marker: { enabled: false } } },
      series: [
        {
          type: 'spline',
          name: 'JS错误',
          data: rangeData.exception,
        },
      ],
    };
  }, [rangeData.exception]);

  const performanceOption = useMemo<Highcharts.Options>(
    () => ({
      title: { text: '页面性能视图' },
      colors: ['#1f62e0'],
      tooltip: {
        shared: true,
        valueDecimals: 0,
        valueSuffix: ' ms',
      },
      legend: { enabled: false },
      xAxis: { type: 'datetime' },
      yAxis: { title: { text: undefined }, labels: { format: '{value} ms' } },
      plotOptions: { series: { marker: { enabled: false } } },
      series: [
        {
          type: 'spline',
          name: '首屏耗时',
          data: rangeData.performance,
        },
      ],
    }),
    [rangeData.performance],
  );

  const copyAppName = () => {
    const text = filter.fe_service_name || '';
    if (navigator?.clipboard?.writeText) {
      navigator.clipboard.writeText(text);
    }
  };

  const jumpToLogWithQuery = (query: string) => {
    const searchParams = new URLSearchParams(location.search);
    searchParams.set('type', 'log');
    searchParams.set('logQuery', query);

    history.push({
      pathname: location.pathname,
      search: `?${searchParams.toString()}`,
    });
    onJumpLog?.();
  };

  // 点击 JS错误卡片跳转到日志查询，查询条件为标准 OTel exception 事件
  const toJsErrorLog = () => {
    jumpToLogWithQuery('event.name:exception');
  };

  // 点击 API 卡片跳转到日志查询，查询条件为 API 错误事件
  const toApiErrorLog = () => {
    jumpToLogWithQuery('event.name:browser.http AND severity_text:ERROR');
  };

  // 点击静态资源卡片跳转到日志查询，查询条件为静态资源错误事件
  const toStaticErrorLog = () => {
    jumpToLogWithQuery('event.name:browser.resource AND severity_text:ERROR');
  };

  // 点击 PV / UV 卡片跳转到日志查询，查询条件为页面访问事件
  const toPvLog = () => {
    jumpToLogWithQuery('event.name:browser.page_view');
  };

  return (
    <div className={styles.page}>
      {/* 数据总览卡片区 */}
      <div className={styles.statGrid}>
        <StatCard
          title='PV / UV'
          tip='UV 统计是根据设备ID统计而不是uid，因此同一用户在不同设备上访问会被统计为多个 UV'
          clickHint='查看 PV 日志'
          value={`${Math.round(display.pv).toLocaleString()} / ${Math.round(uv ?? display.uv).toLocaleString()}`}
          trendDesc={`首屏耗时 ${display.firstScreen.toFixed(1)} ms`}
          clickable
          onClick={toPvLog}
        />
        <StatCard
          title='JS错误'
          clickHint='查看错误日志'
          value={Math.round(display.jsError).toLocaleString()}
          trendDesc={
            <>
              错误率 <span className={display.jsErrorRate > 0 ? styles.statError : ''}>{display.jsErrorRate.toFixed(2)}%</span>
            </>
          }
          clickable
          onClick={toJsErrorLog}
        />
        <StatCard
          title='API'
          clickHint='查看 API 错误日志'
          value={Math.round(display.apiCount).toLocaleString()}
          trendDesc={
            <>
              成功率 {display.apiSuccessRate.toFixed(2)}% · 失败{' '}
              <span className={display.apiFailCount > 0 ? styles.statError : ''}>{Math.round(display.apiFailCount).toLocaleString()}</span> · 请求耗时
              {display.apiDuration.toFixed(1)}ms
            </>
          }
          clickable
          onClick={toApiErrorLog}
        />
        <StatCard
          title='静态资源'
          clickHint='查看资源错误日志'
          value={Math.round(display.staticCount).toLocaleString()}
          trendDesc={
            <>
              成功率 {display.staticSuccessRate.toFixed(2)}% · 失败{' '}
              <span className={display.staticFailCount > 0 ? styles.statError : ''}>{Math.round(display.staticFailCount).toLocaleString()}</span> ·
              请求耗时
              {display.staticDuration.toFixed(1)}ms
            </>
          }
          clickable
          onClick={toStaticErrorLog}
        />
        <StatCard
          title='SDK接入'
          children={
            <>
              <div className={styles.statTokenRow}>
                <span className={styles.sdkLabel}>接入文档：</span>
                <Button type='link' size='small' href='https://github.com/omnitracing/omnitracing' target='_blank' rel='noreferrer' style={{ padding: 0 }}>
                  查看文档
                </Button>
              </div>
              <div className={styles.statTokenRow}>
                <span className={styles.sdkLabel}>应用名：</span>
                <span className={styles.statToken} title={filter.fe_service_name}>
                  {filter.fe_service_name}
                </span>
                <CopyOutlined className={styles.statCopyIcon} onClick={copyAppName} />
              </div>
            </>
          }
        />
      </div>

      {/* 趋势图区 */}
      <div className={styles.chartGrid}>
        <Card className={styles.chartCard} size='small'>
          <Chart options={pageVisitOption} height={220} />
        </Card>
        <Card className={styles.chartCard} size='small'>
          <Chart options={apiOption} height={220} />
        </Card>
        <Card className={styles.chartCard} size='small'>
          <Chart options={exceptionOption} height={220} />
        </Card>
        <Card className={styles.chartCard} size='small'>
          <Chart options={performanceOption} height={220} />
        </Card>
      </div>
    </div>
  );
};

export default Overview;
