import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Card, Radio, Select, Spin, Table } from 'antd';
import * as echarts from 'echarts';
import { fetchInstantVector, fetchRangeMetric, resolveRangeStep, buildFeLabelMatcher, buildPvTrendQuery } from '@/pages/frontend/services/metrics';
import { getTimeRange } from '@/utils';
import DimensionDistributionCard from '@/pages/frontend/apm/components/DimensionDistributionCard/DimensionDistributionCard';
import ApiUrlStatsCard from '@/pages/frontend/apm/components/ApiUrlStatsCard/ApiUrlStatsCard';
import styles from './index.module.less';

const PAGE_VISIT_GROUP_OPTIONS = [
  { label: '页面URL', value: 'from', metricLabelKey: 'from' },
  { label: 'OS平台', value: 'platform', metricLabelKey: 'platform' },
  { label: '品牌', value: 'brand', metricLabelKey: 'brand' },
  { label: '机型', value: 'device', metricLabelKey: 'device' },
  { label: '浏览器', value: 'browser', metricLabelKey: 'browser' },
];

interface PageVisitMonitoringProps {
  filter: any;
  active?: boolean;
}

const BROWSER_OPTIONS = [
  { label: 'Chrome', value: 'Chrome' },
  { label: 'Safari', value: 'Safari' },
  { label: 'Firefox', value: 'Firefox' },
  { label: 'Edge', value: 'Edge' },
];

const MOCK_VERSION_DATA: Record<string, { name: string; value: number }[]> = {
  Chrome: [
    { name: '154.0', value: 154 },
    { name: '153.0', value: 147 },
    { name: '152.0', value: 138 },
    { name: '151.0', value: 116 },
    { name: '150.0', value: 109 },
  ],
  Safari: [
    { name: '18.0', value: 92 },
    { name: '17.6', value: 86 },
    { name: '17.5', value: 64 },
    { name: '17.4', value: 52 },
  ],
  Firefox: [
    { name: '130.0', value: 73 },
    { name: '129.0', value: 61 },
    { name: '128.0', value: 45 },
  ],
  Edge: [
    { name: '129.0', value: 66 },
    { name: '128.0', value: 48 },
    { name: '127.0', value: 40 },
  ],
};

function PageVisitMonitoring(props: PageVisitMonitoringProps) {
  const { filter, active = false } = props;

  const [browser, setBrowser] = useState('Chrome');
  const [distView, setDistView] = useState<'pie' | 'table'>('pie');
  const [trendLoading, setTrendLoading] = useState(false);
  const [versionLoading, setVersionLoading] = useState(false);
  const [versionData, setVersionData] = useState<{ name: string; value: number }[]>([]);

  const trendRef = useRef<HTMLDivElement>(null);
  const trendChartRef = useRef<any>(null);
  const versionRef = useRef<HTMLDivElement>(null);
  const versionChartRef = useRef<any>(null);

  const search = useMemo(() => ({ left: { labels: [] } }), []);

  const buildPromLabel = () => buildFeLabelMatcher(filter.fe_service_name || '', filter.namespace || '');

  useEffect(() => {
    if (!active) return;
    if (!filter.fe_service_name || !filter.namespace || !filter.range) {
      return;
    }

    const [start, end] = getTimeRange(filter.range);
    const step = resolveRangeStep(filter.realStep, start, end);
    const label = buildPromLabel();
    const pvQuery = buildPvTrendQuery(label, step);

    setTrendLoading(true);
    fetchRangeMetric(pvQuery, start, end, step)
      .then((points) => {
        if (!trendRef.current) return;
        if (!trendChartRef.current) {
          trendChartRef.current = echarts.init(trendRef.current);
        }

        trendChartRef.current.setOption(
          {
            title: {
              text: '数据汇总',
              left: 0,
              top: 0,
              textStyle: {
                fontSize: 16,
                fontWeight: 600,
                color: 'rgba(0, 0, 0, 0.85)',
              },
            },
            grid: { left: 36, right: 16, top: 56, bottom: 30 },
            tooltip: {
              trigger: 'axis',
              formatter: (params: any) => {
                const p = params?.[0];
                if (!p) return '';
                const d = new Date(p.value?.[0]);
                return `${d.toLocaleString()}<br/>PV: ${Number(p.value?.[1] || 0).toFixed(0)}`;
              },
            },
            xAxis: {
              type: 'time',
              axisLabel: { color: 'rgba(0,0,0,0.45)' },
            },
            yAxis: {
              type: 'value',
              axisLabel: { color: 'rgba(0,0,0,0.45)' },
              splitLine: { lineStyle: { color: '#f0f0f0' } },
            },
            series: [
              {
                name: 'PV',
                type: 'line',
                smooth: false,
                showSymbol: false,
                lineStyle: { width: 2, color: '#1f62e0' },
                data: points,
              },
            ],
          },
          true,
        );
      })
      .catch((err) => {
        console.error('获取PV趋势失败:', err);
      })
      .finally(() => {
        setTrendLoading(false);
      });
  }, [active, filter.fe_service_name, filter.namespace, filter.range, filter.realStep]);

  useEffect(() => {
    if (!active) return;
    if (!filter.fe_service_name || !filter.namespace || !filter.range) {
      setVersionData([]);
      return;
    }

    const [start, end] = getTimeRange(filter.range);
    const rangeStr = `${end - start}s`;
    const label = buildPromLabel();

    const candidates = ['browserVersion', 'browser.version', 'browser_version'];
    setVersionLoading(true);

    Promise.all(
      candidates.map((key) =>
        fetchInstantVector(`sum by (${key}) (increase(fe_pv_log_cnt{${label},browser=~"${browser}"}[${rangeStr}]))`, start, end),
      ),
    )
      .then((all) => {
        let final: { name: string; value: number }[] = [];
        for (let i = 0; i < all.length; i += 1) {
          const key = candidates[i];
          const list = all[i]
            .map((item) => ({ name: item.labels?.[key] || '', value: Number(item.value || 0) }))
            .filter((v) => v.name && v.name !== 'undefined' && v.value > 0)
            .sort((a, b) => b.value - a.value);
          if (list.length) {
            final = list;
            break;
          }
        }

        if (!final.length) {
          final = MOCK_VERSION_DATA[browser] || [];
        }

        setVersionData(final);
      })
      .catch((err) => {
        console.error('获取浏览器版本分布失败:', err);
        setVersionData(MOCK_VERSION_DATA[browser] || []);
      })
      .finally(() => {
        setVersionLoading(false);
      });
  }, [active, browser, filter.fe_service_name, filter.namespace, filter.range]);

  useEffect(() => {
    if (!versionRef.current) return;
    if (!versionChartRef.current) {
      versionChartRef.current = echarts.init(versionRef.current);
    }
    if (!versionData.length) {
      versionChartRef.current.clear();
      return;
    }

    versionChartRef.current.setOption(
      {
        tooltip: {
          trigger: 'item',
          formatter: (params: any) => `${params.name}<br/>${Number(params.value || 0).toLocaleString()} (${params.percent}%)`,
        },
        series: [
          {
            type: 'pie',
            radius: '52%',
            center: ['50%', '50%'],
            minAngle: 2,
            label: { formatter: '{b}', fontSize: 12 },
            data: versionData,
          },
        ],
      },
      true,
    );
  }, [versionData]);

  useEffect(() => {
    return () => {
      trendChartRef.current?.dispose();
      versionChartRef.current?.dispose();
      trendChartRef.current = null;
      versionChartRef.current = null;
    };
  }, []);

  const versionTotal = useMemo(() => versionData.reduce((sum, item) => sum + item.value, 0), [versionData]);
  const tableData = useMemo(
    () =>
      versionData.map((item) => ({
        ...item,
        percent: versionTotal > 0 ? (item.value / versionTotal) * 100 : 0,
      })),
    [versionData, versionTotal],
  );

  return (
    <div className={styles.pageVisitLayout}>
      <Card className={styles.topCard}>
        <Spin spinning={trendLoading}>
          <div ref={trendRef} className={styles.trendChart} />
        </Spin>
      </Card>

      <div className={styles.middlePanels}>
        <div className={styles.dimensionWrap}>
          <DimensionDistributionCard filter={filter} search={search} logType='pv' active={active} />
        </div>
      </div>

      <ApiUrlStatsCard
        filter={filter}
        search={search}
        baseMetricName='fe_pv_log_cnt'
        title='页面访问 URL 统计'
        groupOptions={PAGE_VISIT_GROUP_OPTIONS}
        defaultGroupBy='from'
        pvOnly
      />
    </div>
  );
}

export default PageVisitMonitoring;
