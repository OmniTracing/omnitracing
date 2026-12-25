import React, { useState, useEffect, useRef } from 'react';
import { Space, Radio, message, Checkbox, InputNumber, Spin } from 'antd';
import { getAlertRuleQuery } from '@/services/indicator';
import Highcharts, { color } from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import styles from './index.module.less';
import _, { isArray } from 'lodash';
import moment from 'moment';
import TimeRangePicker from '@/components/TimeRangePicker';
import { getTimeRange } from '@/utils';

interface Iprops {
  source: any;
  addChart: any;
  removeChart?: any;
  onHover?: (chartKey: number, e: MouseEvent) => void;
  onMouseOut?: (chartKey: number) => void;
}

const checkedOptions = [{ label: '包含其他指标条件', value: 'include_other_select' }];

function mergeArrays(arr1, arr2) {
  if (arr2.every((val) => val === null)) {
    return [];
  }
  if (arr1.length !== arr2.length) {
    console.warn('两个数组长度不一致，将以较短数组为准');
    return [];
  }
  return arr1.map((item, index) => {
    const val2 = index < arr2.length ? arr2[index] : null;
    return [item * 1000, val2];
  });
}

const MAX_VISIBLE = 10;

// 多 chart 联动需要：覆写 chart 实例的 pointer.reset 为空函数，阻止 Highcharts 自动隐藏 tooltip。
// 注意：只覆写参与联动的 chart 实例（在 addChart 回调里处理），不要全局覆写 Pointer.prototype.reset，
// 否则会影响所有 Highcharts 实例（如 Timeseries2），导致鼠标滑出图后 tooltip 无法自动消失。
// 参考: https://www.highcharts.com/demo/synchronized-charts

function Chart(props: Iprops) {
  const { source, addChart, removeChart, onHover, onMouseOut } = props;
  const [range, setRange] = useState<any>({ start: 'now-12h', end: 'now' });
  const [checked, setChecked] = useState<any>([]);
  const [options, setOptions] = useState({});
  const [step, setStep] = useState(60);
  const [loading, setLoading] = useState(false);
  const chartRef = useRef<any>(null);
  const containerRef = useRef<any>(null);
  // 记录被用户手动切换隐藏/显示的状态：{ [seriesName]: true 表示隐藏 }
  const [hiddenSeries, setHiddenSeries] = useState<Record<string, boolean>>({});
  // 缓存 series 元信息用于渲染自定义图例
  const legendMetaRef = useRef<any[]>([]);

  const buildOptions = (
    rawSeries: any[],
    hiddens: Record<string, boolean>,
    unitName: string,
    plotLinesConfig: any[],
    plotBandsConfig: any[],
    chartColors: any,
  ) => {
    const series = rawSeries.map((s) => ({
      ...s,
      visible: !hiddens[s.name],
    }));
    const colors = chartColors;

    return {
      title: { text: null },
      chart: {
        zoomType: 'x',
        resetZoomButton: { position: { align: 'right', verticalAlign: 'top', y: -20 } },
        backgroundColor: '#f9f9f9',
        marginLeft: 120,
        spacingTop: 20,
      },
      xAxis: {
        type: 'datetime',
        offset: 0,
        labels: { align: 'center', x: 0, y: 20 },
        title: { margin: 10 },
      },
      yAxis: {
        title: { text: `单位: ${unitName}`, margin: 15, x: -10 },
        min: 0,
        minRange: 1,
        plotLines: plotLinesConfig,
        plotBands: plotBandsConfig,
        labels: { x: -15, align: 'right' },
        offset: 0,
      },
      series,
      legend: { enabled: false },
      subtitle:
        series.length > MAX_VISIBLE
          ? {
              text: `共 ${series.length} 条折线，默认显示前 ${MAX_VISIBLE} 条，点击图例可切换显示`,
              align: 'right',
              style: { fontSize: '11px', color: '#999' },
            }
          : undefined,
      credits: { enabled: false },
      noData: { style: { fontSize: '12px' } },
      lang: { noData: '暂无数据，请稍后再试' },
      colors,
      tooltip: {
        shared: true,
        crosshairs: true,
        formatter: function (this: any) {
          const points = this.points;
          // 联动时优先使用源 chart 传入的统一时间戳，确保所有 chart tooltip 顶部时间一致
          const syncX = (Highcharts as any).__syncTooltipX;
          const displayX = syncX !== null && syncX !== undefined ? syncX : this.x;
          let s = `<div style="font-size: 12px">${moment(displayX).format('YYYY-MM-DD HH:mm:ss')}</div>`;
          if (points) {
            const sorted = points.sort((a, b) => {
              const valA = a.y === null || a.y === undefined ? -Infinity : a.y;
              const valB = b.y === null || b.y === undefined ? -Infinity : b.y;
              return valB - valA;
            });
            const limit = 15;
            const topN = sorted.slice(0, limit);
            topN.forEach((p) => {
              const val = typeof p.y === 'number' ? (p.y === 0 ? 0 : p.y.toFixed(4)) : p.y;
              s += `<br/><span style="color:${p.color}">●</span> ${p.series.name}: <b>${val}</b>`;
            });
            if (sorted.length > limit) {
              s += `<br/><div style="margin-top: 5px">... (共 ${sorted.length} 条)</div>`;
            }
          } else {
            const p = this.point || this;
            const val = typeof p.y === 'number' ? (p.y === 0 ? 0 : p.y.toFixed(4)) : p.y;
            s += `<br/><span style="color:${p.color}">●</span> ${p.series.name}: <b>${val}</b>`;
          }
          return s;
        },
      },
      plotOptions: {
        series: {
          marker: {
            symbol: 'circle',
            lineColor: null,
            enabled: false,
            states: { hover: { enabled: true } },
          },
          dataGrouping: {
            enabled: true,
            approximation: 'average',
            groupPixelWidth: 15,
            forced: true,
          },
          lineWidth: series.length > 20 ? 1 : 1.5,
          states: {
            hover: { lineWidth: 2.5 },
            inactive: { opacity: 0.15 },
          },
          turboThreshold: 5000,
          threshold: null,
        },
      },
    };
  };

  const getData = async () => {
    console.log('source.data', source);
    setLoading(true);
    let clone = _.cloneDeep(source.data);
    if (clone.target_ids) {
      clone.target_ids = isArray(clone.target_ids) ? clone.target_ids : [clone.target_ids];
    }
    clone.metric_alert_rule_conditions.forEach((e) => {
      e.main_metric = 0;
    });
    clone.metric_alert_rule_conditions[source.current].main_metric = 1;
    const trigger_value = Number(clone.metric_alert_rule_conditions[source.current].trigger_value);
    const rule_operator = clone.metric_alert_rule_conditions[source.current].rule_operator;
    const unitName = clone.metric_alert_rule_conditions[source.current].unitName;
    const [start, end] = getTimeRange(range);
    const params = {
      metric_alert_rule: clone,
      start_time: start,
      end_time: end,
      include_other_select: checked.includes('include_other_select'),
      step,
    };
    const { dat } = await getAlertRuleQuery(params);
    setLoading(false);
    console.log('dat', dat);

    const up = ['>', '>=', 'MomWave', 'MomUp', 'MomDown'];
    const down = ['<', '<='];
    let plotLinesConfig: any = [];
    let plotBandsConfig: any = [];
    if (up.includes(rule_operator)) {
      plotBandsConfig.push({ from: trigger_value, to: Number.MAX_VALUE, color: 'rgba(255, 0, 0, 0.1)' });
    } else if (down.includes(rule_operator)) {
      plotBandsConfig.push({ from: Number.MIN_VALUE, to: trigger_value, color: 'rgba(255, 0, 0, 0.1)' });
    }
    plotLinesConfig.push({ value: trigger_value, color: 'rgb(255, 0, 0)', width: 2, dashStyle: 'solid' });

    const rawSeries: any[] = [];
    dat?.metric_series.forEach((item) => {
      const data = mergeArrays(item.time_stamp, item.values);
      if (data.length === 0) return;
      rawSeries.push({
        name: item.series_name,
        data,
        connectNulls: true,
        visible: rawSeries.length < MAX_VISIBLE,
      });
    });

    const chartColors = rawSeries.length === 1 ? ['#1f62e0'] : Highcharts.getOptions().colors;

    // 重置 hiddenSeries：默认超过 MAX_VISIBLE 的隐藏在初始状态中
    const initHidden: Record<string, boolean> = {};
    rawSeries.forEach((s, i) => {
      if (i >= MAX_VISIBLE) initHidden[s.name] = true;
    });
    setHiddenSeries(initHidden);

    // 缓存图例元信息
    const colorsArr = (chartColors as string[]) || (Highcharts.getOptions().colors as string[]);
    legendMetaRef.current = rawSeries.map((s: any, i: number) => ({
      name: s.name,
      color: colorsArr[i % colorsArr.length],
    }));

    const opts = buildOptions(rawSeries, initHidden, unitName, plotLinesConfig, plotBandsConfig, chartColors);
    setOptions(opts);
  };

  const toggleSeries = (name: string) => {
    setHiddenSeries((prev) => {
      const next = { ...prev, [name]: !prev[name] };
      // 同时更新 options 中的 series.visible，HighchartsReact 收到新 options 后会更新图表
      setOptions((opts: any) => {
        if (!opts || !opts.series) return opts;
        return {
          ...opts,
          series: opts.series.map((s: any) => {
            if (s.name === name) {
              return { ...s, visible: !next[name] };
            }
            return s;
          }),
        };
      });
      return next;
    });
  };

  const checkedChange = (e: any) => {
    setChecked(e);
  };

  useEffect(() => {
    getData();
    // 依赖 source.queryTs：父组件每次点击"查询"会刷新 queryTs，确保即便 source 引用看似相同也能触发请求
  }, [source, source?.queryTs, checked]);

  useEffect(() => {
    return () => {
      if (removeChart && chartRef.current?.chart) {
        const chart = chartRef.current.chart;
        // 恢复 pointer.reset（如果存在保存的原始方法）
        if ((chart as any).__origReset) {
          chart.pointer.reset = (chart as any).__origReset;
        }
        removeChart(chart);
      }
    };
  }, []);

  // 使用 ref 避免 useEffect 闭包捕获陈旧值
  const onHoverRef = useRef(onHover);
  onHoverRef.current = onHover;
  const onMouseOutRef = useRef(onMouseOut);
  onMouseOutRef.current = onMouseOut;
  const sourceRef = useRef(source);
  sourceRef.current = source;

  // 多 chart 联动：监听容器的鼠标进出，由外部统一处理同步
  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    const handleMouseMove = (e: MouseEvent) => {
      onHoverRef.current?.(sourceRef.current.current, e);
    };

    // 使用 mouseleave 而不是 mouseout，避免在 chart 内部子元素切换时误触发
    const handleMouseLeave = () => {
      // 手动隐藏当前 chart 的 tooltip（Pointer.prototype.reset 已被覆写，Highcharts 自身无法隐藏）
      const chart = chartRef.current?.chart;
      if (chart) {
        chart.tooltip?.hide();
        chart.xAxis?.[0]?.hideCrosshair();
      }
      onMouseOutRef.current?.(sourceRef.current.current);
    };

    container.addEventListener('mousemove', handleMouseMove);
    container.addEventListener('mouseleave', handleMouseLeave);

    return () => {
      container.removeEventListener('mousemove', handleMouseMove);
      container.removeEventListener('mouseleave', handleMouseLeave);
    };
  }, []);

  const legendItems = legendMetaRef.current.map((item) => ({
    ...item,
    visible: !hiddenSeries[item.name],
  }));

  return (
    <Spin spinning={loading}>
      <div className={styles.card}>
        <Space align='center' size='middle' className='mb-[10px]'>
          <TimeRangePicker value={range} onChange={setRange} dateFormat='YYYY-MM-DD HH:mm:ss' />
          <div>
            <span className='ml-[6px]'>步长：</span>
            <InputNumber
              placeholder='步长'
              value={step}
              onKeyDown={(e: any) => {
                if (e.code === 'Enter') {
                  setStep(_.toNumber(e.target.value));
                }
              }}
              onBlur={(e) => {
                setStep(_.toNumber(e.target.value));
              }}
            />
          </div>
          <Checkbox.Group value={checked} options={checkedOptions} onChange={checkedChange}></Checkbox.Group>
        </Space>
        <div ref={containerRef} style={{ width: '100%', height: '350px' }}>
          <HighchartsReact
            ref={chartRef}
            highcharts={Highcharts}
            options={options}
            callback={(chart) => {
              // 只覆写当前 chart 实例的 pointer.reset，不影响其他 Highcharts 实例
              if (chart?.pointer) {
                (chart as any).__origReset = chart.pointer.reset;
                chart.pointer.reset = function () {
                  return undefined;
                };
              }
              addChart(chart);
            }}
            containerProps={{ style: { height: '100%', width: '100%' } }}
          />
        </div>
        {legendItems.length > 0 && (
          <div
            style={{
              maxHeight: 90,
              overflowY: 'auto',
              display: 'flex',
              flexWrap: 'wrap',
              gap: '4px 16px',
              padding: '8px 10px',
              borderTop: '1px solid #f0f0f0',
              marginTop: 4,
            }}
          >
            {legendItems.map((item, idx) => (
              <div
                key={idx}
                onClick={() => toggleSeries(item.name)}
                style={{
                  cursor: 'pointer',
                  fontSize: 11,
                  color: item.visible ? '#333' : '#ccc',
                  userSelect: 'none',
                  display: 'flex',
                  alignItems: 'center',
                  padding: '2px 4px',
                  borderRadius: 3,
                }}
              >
                <span
                  style={{
                    display: 'inline-block',
                    width: 10,
                    height: 10,
                    minWidth: 10,
                    borderRadius: '50%',
                    backgroundColor: item.visible ? item.color : '#ccc',
                    marginRight: 6,
                  }}
                />
                <span
                  style={{
                    whiteSpace: 'nowrap',
                    textDecoration: item.visible ? 'none' : 'line-through',
                  }}
                >
                  {item.name}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </Spin>
  );
}

export default Chart;
