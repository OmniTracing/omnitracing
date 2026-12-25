import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Radio, Select, Typography } from 'antd';
import * as echarts from 'echarts';
import { fetchInstantVector } from '@/pages/frontend/services/metrics';
import { getTimeRange } from '@/utils';
import styles from './DimensionDistributionCard.module.less';

interface DimensionDistributionCardProps {
  filter: any;
  search: any;
  logType?: 'api' | 'pv';
  active?: boolean;
}

const DIMENSION_OPTIONS = [
  { label: '资源URL', value: 'URL', metricLabelKey: 'url' },
  { label: '平台', value: 'platform', metricLabelKey: 'platform' },
  { label: '品牌', value: 'brand', metricLabelKey: 'brand' },
  { label: '浏览器', value: 'browser', metricLabelKey: 'browser' },
  { label: '机型', value: 'device', metricLabelKey: 'device' },
  { label: 'OS版本', value: 'osVersion', metricLabelKey: 'os_version' },
  { label: '页面URL', value: 'from', metricLabelKey: 'from' },
];

const DISPLAY_TOP_N = 30;
const CHART_COLORS = ['#4a6fd5', '#f1b474', '#78d9b4', '#8cc4ff', '#f27a7d', '#64c992', '#b692f5', '#f5d06e', '#78c0f0', '#de8de9'];

function DimensionDistributionCard(props: DimensionDistributionCardProps) {
  const { filter, search, logType = 'api', active = true } = props;
  const [dimension, setDimension] = useState('platform');
  const [chartType, setChartType] = useState<'pie' | 'bar'>('pie');
  const [dimensionData, setDimensionData] = useState<{ name: string; value: number }[]>([]);
  const [dimensionLoading, setDimensionLoading] = useState(false);
  const pieRef = useRef<HTMLDivElement>(null);
  const pieChartRef = useRef<any>(null);
  const resizeObserverRef = useRef<ResizeObserver | null>(null);
  const delayedResizeTimerRef = useRef<number | null>(null);
  const rafResizeRef = useRef<number | null>(null);

  const dimensionOptions = useMemo(() => {
    if (logType !== 'pv') {
      return DIMENSION_OPTIONS;
    }

    return DIMENSION_OPTIONS.filter((item) => item.value !== 'URL');
  }, [logType]);

  useEffect(() => {
    if (!dimensionOptions.some((item) => item.value === dimension)) {
      setDimension(dimensionOptions[0]?.value || 'platform');
    }
  }, [dimensionOptions, dimension]);

  const buildPromLabel = () => {
    const labels = [`service_name=~"${filter.fe_service_name || ''}"`, `service_namespace=~"${filter.namespace || ''}"`];

    (search.left?.labels || []).forEach((label: any) => {
      if (!label || label.label_key === 'service_name') return;
      const values = (label.values || []).filter((v: any) => v !== undefined && v !== null && v !== '');
      if (!values.length) return;
      labels.push(`${label.label_key}=~"${values.join('|')}"`);
    });

    return labels.join(', ');
  };

  useEffect(() => {
    if (!filter.fe_service_name || !filter.namespace || !filter.range) {
      setDimensionData([]);
      return;
    }
    const dim = dimensionOptions.find((d) => d.value === dimension);
    if (!dim) return;

    const [start, end] = getTimeRange(filter.range);
    const rangeStr = `${end - start}s`;
    const label = buildPromLabel();
    const metricName = logType === 'pv' ? 'fe_pv_log_cnt' : 'fe_api_log_cnt';
    const query = `sum by (${dim.metricLabelKey}) (increase(${metricName}{${label}}[${rangeStr}]))`;

    setDimensionLoading(true);
    fetchInstantVector(query, start, end)
      .then((values) => {
        const filtered = values
          .map((item: any) => ({
            name: item?.labels?.[dim.metricLabelKey] || '',
            value: Number(item?.value) || 0,
          }))
          .filter((v: { name: string; value: number }) => v.name !== '' && v.name !== 'undefined')
          .sort((a: { value: number }, b: { value: number }) => b.value - a.value);
        setDimensionData(filtered);
      })
      .catch((err) => {
        console.error('获取维度分布失败:', err);
        setDimensionData([]);
      })
      .finally(() => {
        setDimensionLoading(false);
      });
  }, [dimension, dimensionOptions, logType, filter.fe_service_name, filter.namespace, filter.range, search]);

  const visibleData = useMemo(() => dimensionData.slice(0, DISPLAY_TOP_N), [dimensionData]);

  const total = useMemo(() => visibleData.reduce((acc, item) => acc + item.value, 0), [visibleData]);

  const summaryRows = useMemo(
    () =>
      visibleData.map((item, index) => ({
        ...item,
        color: CHART_COLORS[index % CHART_COLORS.length],
        percent: total > 0 ? (item.value / total) * 100 : 0,
      })),
    [visibleData, total],
  );

  const scheduleChartResize = () => {
    const chart = pieChartRef.current;
    if (!chart) return;

    if (rafResizeRef.current !== null) {
      cancelAnimationFrame(rafResizeRef.current);
    }

    rafResizeRef.current = requestAnimationFrame(() => {
      chart.resize();
    });

    if (delayedResizeTimerRef.current !== null) {
      window.clearTimeout(delayedResizeTimerRef.current);
    }

    delayedResizeTimerRef.current = window.setTimeout(() => {
      chart.resize();
    }, 80);
  };

  useEffect(() => {
    if (!active) return;
    if (!pieRef.current) return;
    if (!pieChartRef.current) {
      pieChartRef.current = echarts.init(pieRef.current);
    }
    const chart = pieChartRef.current;
    scheduleChartResize();

    if (!visibleData.length) {
      chart.clear();
      return;
    }

    if (chartType === 'pie') {
      chart.setOption(
        {
          color: CHART_COLORS,
          tooltip: {
            trigger: 'item',
            formatter: (params: any) => `${params.name}<br/>${Number(params.value || 0).toLocaleString()} (${params.percent}%)`,
          },
          series: [
            {
              type: 'pie',
              radius: '52%',
              center: ['40%', '48%'],
              minAngle: 2,
              avoidLabelOverlap: true,
              data: visibleData,
              label: {
                show: true,
                formatter: '{b}',
                color: 'rgba(0, 0, 0, 0.85)',
                fontSize: 12,
              },
              labelLine: {
                length: 14,
                length2: 20,
              },
              emphasis: {
                itemStyle: {
                  shadowBlur: 8,
                  shadowOffsetX: 0,
                  shadowColor: 'rgba(0, 0, 0, 0.2)',
                },
              },
            },
          ],
        },
        true,
      );
      return;
    }

    chart.setOption(
      {
        color: ['#4a6fd5'],
        tooltip: {
          trigger: 'axis',
          axisPointer: {
            type: 'shadow',
          },
        },
        grid: {
          left: 10,
          right: 10,
          top: 8,
          bottom: 16,
          containLabel: true,
        },
        xAxis: {
          type: 'value',
          splitLine: {
            lineStyle: {
              color: '#f0f0f0',
            },
          },
        },
        yAxis: {
          type: 'category',
          data: visibleData.map((item) => item.name),
          axisLabel: {
            width: 120,
            overflow: 'truncate',
          },
        },
        series: [
          {
            type: 'bar',
            data: visibleData.map((item) => item.value),
            barWidth: 12,
            itemStyle: {
              borderRadius: [0, 6, 6, 0],
            },
          },
        ],
      },
      true,
    );
  }, [active, visibleData, chartType]);

  useEffect(() => {
    const handleWindowResize = () => {
      if (!active) return;
      scheduleChartResize();
    };

    window.addEventListener('resize', handleWindowResize);

    if (pieRef.current && typeof ResizeObserver !== 'undefined') {
      resizeObserverRef.current = new ResizeObserver(() => {
        if (!active) return;
        scheduleChartResize();
      });
      resizeObserverRef.current.observe(pieRef.current);
    }

    return () => {
      window.removeEventListener('resize', handleWindowResize);
      resizeObserverRef.current?.disconnect();
      resizeObserverRef.current = null;

      if (rafResizeRef.current !== null) {
        cancelAnimationFrame(rafResizeRef.current);
        rafResizeRef.current = null;
      }

      if (delayedResizeTimerRef.current !== null) {
        window.clearTimeout(delayedResizeTimerRef.current);
        delayedResizeTimerRef.current = null;
      }

      pieChartRef.current?.dispose();
      pieChartRef.current = null;
    };
  }, [active]);

  return (
    <div className={styles.dimensionSection}>
      <div className={styles.dimensionHeader}>
        <span className={styles.dimensionTitle}>维度值分布</span>
        <div className={styles.headerFilters}>
          <Select className={styles.headerSelect} value={dimension} options={dimensionOptions} onChange={setDimension} />
        </div>
      </div>

      <div className={styles.dimensionBody}>
        <div className={styles.chartPane}>
          <div className={styles.dimensionPie} ref={pieRef} />
          <div className={styles.chartBottom}>
            <span className={styles.topNText}>仅展示前{DISPLAY_TOP_N}</span>
            <Radio.Group value={chartType} onChange={(e) => setChartType(e.target.value)}>
              <Radio value='pie'>饼图</Radio>
              <Radio value='bar'>柱状图</Radio>
            </Radio.Group>
          </div>
        </div>

        <div className={styles.dimensionTable}>
          <div className={styles.tableHeaderRow}>
            <span className={styles.nameCol}>名称</span>
            <span className={styles.valueCol}>数值</span>
            <span className={styles.percentCol}>占比</span>
          </div>

          <div className={styles.tableBody}>
            {summaryRows.map((item) => (
              <div className={styles.tableRow} key={item.name}>
                <span className={styles.nameCol}>
                  <span className={styles.legendDot} style={{ backgroundColor: item.color }} />
                  <Typography.Text className={styles.nameText} ellipsis={{ tooltip: item.name }}>
                    {item.name}
                  </Typography.Text>
                </span>
                <span className={styles.valueCol}>{item.value.toLocaleString()}</span>
                <span className={styles.percentCol}>{`${item.percent.toFixed(item.percent >= 10 ? 1 : 2)}%`}</span>
              </div>
            ))}

            {!summaryRows.length && <div className={styles.emptyRow}>{dimensionLoading ? '加载中...' : '暂无数据'}</div>}
          </div>

          <div className={styles.totalRow}>
            <span className={styles.nameCol}>总计</span>
            <span className={styles.valueCol}>{total.toLocaleString()}</span>
            <span className={styles.percentCol}>100%</span>
          </div>
        </div>
      </div>
    </div>
  );
}

export default DimensionDistributionCard;
