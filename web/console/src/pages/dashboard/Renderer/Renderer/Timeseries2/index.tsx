/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import React, { useRef, useEffect, useState } from 'react';
import _, { max, min } from 'lodash';
import moment from 'moment';
import { useTranslation } from 'react-i18next';
import { Table, Tooltip } from 'antd';
import { ColumnProps } from 'antd/lib/table';
import classNames from 'classnames';
import { VerticalRightOutlined, VerticalLeftOutlined } from '@ant-design/icons';
import { useSize } from 'ahooks';
import TsGraph from '@fc-plot/ts-graph';
import '@fc-plot/ts-graph/dist/index.css';
import { IRawTimeRange, parseRange } from '@/components/TimeRangePicker';
import { IPanel } from '../../../types';
import { hexPalette } from '../../../config';
import valueFormatter from '../../utils/valueFormatter';
import { getLegendValues } from '../../utils/getCalculatedValuesBySeries';
import { getDetailUrl } from '../../utils/replaceExpressionDetail';
import { useGlobalState } from '../../../globalState';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';

import './style.less';

Highcharts.setOptions({
  time: {
    timezone: 'Asia/Shanghai', // 中国时区
    timezoneOffset: -8 * 60, // UTC+8 分钟偏移量（-480分钟）
  },
});

interface ColData {
  value: number;
  unit?: string;
  text: string;
}

interface DataItem {
  id: string;
  name: string;
  min: ColData;
  max: ColData;
  avg: ColData;
  last: ColData;
  sum: ColData;
  disabled: boolean;
}

interface IProps {
  time?: IRawTimeRange;
  setRange?: (range: IRawTimeRange) => void;
  inDashboard?: boolean;
  chartHeight?: string;
  tableHeight?: string;
  values: IPanel;
  series: any[];
  themeMode?: 'dark';
  onClick?: (event: any, datetime: Date, value: number, points: any[]) => void;
  plotLines?: any[];
  unit?: string;
  marker?: any;
  plotBands?: any;
  showTable?: boolean;
  title?: string;
  eventBeginTime?: number;
  events?: Array<{ startTime: string | number; title?: string }>;
}

function getStartAndEndByTargets(targets: any[]) {
  let start = undefined as number | undefined;
  let end = undefined as number | undefined;
  _.forEach(targets, (target) => {
    if (target.time) {
      const { start: targetStart, end: targetEnd } = parseRange(target.time);
      if (!start || targetStart?.unix()! < start) {
        start = targetStart?.unix()!;
      }
      if (!end || targetEnd?.unix()! > end) {
        end = targetEnd?.unix()!;
      }
    }
  });
  return { start, end };
}

function NameWithTooltip({ record, children }) {
  return (
    <Tooltip
      placement='left'
      title={
        <div>
          <div>{_.get(record, 'name')}</div>
          <div>{_.get(record, 'metric.__name__')}</div>
          <div>{record.offset && record.offset !== 'current' ? `offfset ${record.offset}` : ''}</div>
          {_.map(_.omit(record.metric, '__name__'), (val, key) => {
            return (
              <div key={key}>
                {key}={val}
              </div>
            );
          })}
        </div>
      }
      getTooltipContainer={() => document.body}
    >
      {children}
    </Tooltip>
  );
}

export default function index(props: IProps) {
  const [dashboardMeta] = useGlobalState('dashboardMeta');
  const { t } = useTranslation('dashboard');
  const {
    time,
    setRange,
    values,
    series,
    inDashboard = true,
    chartHeight = '200px',
    tableHeight = '200px',
    themeMode = '',
    onClick,
    plotLines,
    unit,
    marker,
    plotBands,
    showTable,
    title,
    eventBeginTime,
    events,
  } = props;
  const { custom, options = {}, targets, overrides } = values;
  const { lineWidth = 1, gradientMode = 'none', scaleDistribution } = custom;
  const [seriesData, setSeriesData] = useState(series);
  const [activeLegend, setActiveLegend] = useState('');
  const chartEleRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<any>(null);
  const chartContainerRef = useRef<HTMLDivElement>(null);
  const legendEleRef = useRef<HTMLDivElement>(null);
  const legendEleSize = useSize(legendEleRef);
  const displayMode = options.legend?.displayMode || 'table';
  const placement = displayMode === 'table' ? 'bottom' : options.legend?.placement || 'bottom';
  const legendColumns = !_.isEmpty(options.legend?.columns)
    ? options.legend?.columns
    : displayMode === 'table'
    ? ['max', 'min', 'avg', 'sum', 'last']
    : [];
  const detailUrl = options.legend?.detailUrl || undefined;
  const detailName = options.legend?.detailName || undefined;
  const legendBehaviour = options.legend?.behaviour || 'showItem';
  const hasLegend = displayMode !== 'hidden';
  const [legendData, setLegendData] = useState<any[]>([]);
  const [isExpanded, setIsExpanded] = useState(false);
  const [chartOptions, setChartOptions] = useState({});
  let _chartHeight = hasLegend ? `calc(100% - ${legendEleSize?.height! + 16}px)` : '100%';
  let _tableHeight = hasLegend ? '30%' : '0px';

  const detailFormatter = (data: any) => {
    if (detailUrl && time) {
      return getDetailUrl(detailUrl, data, dashboardMeta, time);
    }
    return;
  };
  if (!inDashboard) {
    _chartHeight = chartHeight;
    _tableHeight = tableHeight;
  }

  if (placement === 'right') {
    _chartHeight = '100%';
    _tableHeight = '100%';
  }

  useEffect(() => {
    if (chartEleRef.current) {
      if (chartRef.current) {
        chartRef.current.destroy();
      }
      const obj = {
        title: {
          text: '', // 图表标题
        },
        xAxis: {
          categories: [], // X 轴分类
          labels: {
            formatter: function (label) {
              return label.value.replace(/:\d{2}$/, '');
            },
          },
        },
        yAxis: {
          title: {
            text: '', // Y 轴标题
          },
        },
        series: [],
        credits: {
          enabled: false, // 禁用 Highcharts 版权信息
        },
        noData: {
          style: {
            fontSize: '12px',
          },
        },
      };
      setChartOptions(obj);
    }
    if (hasLegend) {
      setLegendData(
        getLegendValues(
          seriesData,
          {
            unit: options?.standardOptions?.util,
            decimals: options?.standardOptions?.decimals,
            dateFormat: options?.standardOptions?.dateFormat,
          },
          hexPalette,
        ),
      );
    } else {
      setLegendData([]);
    }
    return () => {
      if (chartRef.current && typeof chartRef.current.destroy === 'function') {
        chartRef.current.destroy();
      }
    };
  }, [hasLegend]);

  useEffect(() => {
    setSeriesData(series);
  }, [JSON.stringify(series)]);

  useEffect(() => {
    let xAxisDamin: any = {};
    if (time) {
      const parsedRange = parseRange(time);
      const startAndEnd = getStartAndEndByTargets(targets);
      const start = startAndEnd.start || moment(parsedRange.start).unix();
      const end = startAndEnd.end || moment(parsedRange.end).unix();
      xAxisDamin = { min: start, max: end };
    }

    if (time?.start && time?.end) {
      const startVal = typeof time.start === 'object' ? moment(time.start).valueOf() : Number(time.start) * 1000;
      const endVal = typeof time.end === 'object' ? moment(time.end).valueOf() : Number(time.end) * 1000;
      xAxisDamin = { min: startVal, max: endVal };
    }

    console.log('xAxisDamin', xAxisDamin, time);

    const formatTime = (point) => {
      // console.log('point', point);
      const axis = point.axis;
      const timestamp = point.value * 1000;
      return moment(timestamp).format('HH:mm:ss');
    };

    const smartFormatter = (point) => {
      // 将值转换为数字
      const num = Number(point.value);

      // 检查是否为整数
      const isInteger = Number.isInteger(num);

      // 处理小数位数
      return isInteger
        ? Highcharts.numberFormat(num, 0) // 整数显示
        : Highcharts.numberFormat(num, 3, '.', ','); // 小数保留3位
    };

    let series = _.cloneDeep(seriesData);

    console.log('marker', marker);

    function findClosestEntry(arr, targetValue) {
      let closest = null;
      let minDistance = Infinity;

      for (const entry of arr) {
        // 过滤条件：第二个元素不为null
        if (entry[1] === null) continue;

        // 将字符串数值转换为数字
        const value = parseFloat(entry[1]);
        if (isNaN(value)) continue; // 跳过无效数值

        // 计算绝对距离
        const distance = Math.abs(entry[0] - targetValue);

        // 更新最近条目
        if (distance < minDistance) {
          minDistance = distance;
          closest = entry;
        }
      }

      if (closest && Math.abs(closest[0] - targetValue) > 20) {
        return null;
      }

      return closest;
    }

    let closest = null;
    let eventBegin = null;

    series.forEach((e) => {
      closest = findClosestEntry(e.data, marker);
      eventBegin = findClosestEntry(e.data, eventBeginTime);
      console.log('eventBegin', eventBegin, eventBeginTime);
      e.data = e.data.map(([timestamp, value]) => {
        // 处理断点数据：value 为 null 时，Highcharts 需要 y: null 来正确跳过该点
        if (value === null || value === undefined) {
          return { x: timestamp * 1000, y: null };
        }
        let params: any = {
          x: timestamp * 1000, // 转换为毫秒
          y: parseFloat(value),
          label: parseFloat(value).toFixed(3),
        };

        if (timestamp === closest?.[0]) {
          params.marker = {
            enabled: true,
            symbol: 'circle',
            fillColor: '#FF0000',
            radius: 2,
            lineWidth: 2,
            lineColor: '#FF0000',
          };
        }

        if (timestamp === eventBegin?.[0]) {
          params.marker = {
            enabled: true,
            symbol: 'circle',
            fillColor: '#faad14',
            radius: 2,
            lineWidth: 2,
            lineColor: '#faad14',
          };
        }

        return params;
      });
      e.connectNulls = true;
    });

    // 构建 events 独立轨道：底部一条细线 + scatter 圆点，hover 时显示 event title
    let eventTrackSeries: any[] = [];
    const xMinVal = Number(xAxisDamin.min);
    const xMaxVal = Number(xAxisDamin.max);
    const hasValidAxis = !isNaN(xMinVal) && !isNaN(xMaxVal) && xMinVal > 0 && xMaxVal > 0;
    const hasEvents = events && events.length > 0 && hasValidAxis;
    if (hasEvents) {
      // 轨道基线：贯穿整个时间范围的细线
      eventTrackSeries.push({
        type: 'line',
        name: 'event-track-line',
        data: [
          { x: xMinVal, y: 0 },
          { x: xMaxVal, y: 0 },
        ],
        yAxis: 1,
        color: '#F4BE89',
        lineWidth: 1.5,
        marker: { enabled: false },
        enableMouseTracking: false,
        showInLegend: false,
        zIndex: 5,
        tooltip: { enabled: false },
      });

      // event 圆点
      const eventPoints = events
        .map((event) => {
          const ts = event.startTime ? moment(event.startTime).unix() * 1000 : null;
          if (!ts) return null;
          return {
            x: ts,
            y: 0,
            title: event.title || '',
          };
        })
        .filter(Boolean);

      if (eventPoints.length > 0) {
        eventTrackSeries.push({
          type: 'scatter',
          name: 'events',
          data: eventPoints,
          yAxis: 1,
          lineWidth: 0,
          marker: {
            enabled: true,
            symbol: 'circle',
            radius: 5,
            fillColor: '#E29255',
            lineColor: '#fff',
            lineWidth: 1.5,
          },
          states: {
            hover: {
              marker: { radius: 7 },
            },
          },
          tooltip: {
            pointFormatter: function () {
              const point = this as any;
              const timeStr = moment(point.x).format('YYYY-MM-DD HH:mm:ss');
              return `<span style="font-size:11px;color:#999">${timeStr}</span><br/><span style="font-size:12px">${point.title}</span>`;
            },
            headerFormat: '',
          },
          showInLegend: false,
          enableMouseTracking: true,
          zIndex: 10,
        });
      }
    }

    console.log('unit', unit);

    const chartColors =
      series.length === 1
        ? ['#1f62e0'] // 单条折线时的固定颜色
        : Highcharts.getOptions().colors;

    const obj: any = {
      title: {
        text: title, // 标题文本
        align: 'left', // 左对齐
        margin: 30, // 标题与图表主体的间距
        y: 16, // 垂直偏移量（单位px）
        style: {
          // 字体样式
          fontSize: '16px', // 字体大小
          fontWeight: 'bold',
          color: '#333',
        },
      },
      legend: {
        maxHeight: 70,
      },
      plotOptions: {
        series: {
          marker: {
            symbol: 'circle',
            lineColor: null,
          },
          dataGrouping: {
            enabled: true,
            approximation: 'average',
            groupPixelWidth: 15, // 每组最小像素宽度
            forced: true,
          },
          // 线条配置
          lineWidth: 1.5, // 减小线条宽度
          states: {
            hover: {
              lineWidth: 2, // 悬停时加粗线条
            },
          },
          turboThreshold: 5000, // 超过此数量启用优化渲染
          threshold: null,
        },
      },
      colors: chartColors,
      xAxis: {
        type: 'datetime',
        labels: {
          enabled: true, // 强制显示标签（默认可能因无数据隐藏）
        },
        ...(hasValidAxis ? { min: xMinVal, max: xMaxVal } : {}),
      },
      yAxis: hasEvents
        ? [
            {
              title: {
                text: unit ? `单位: ${unit}` : '',
              },
              min: 0,
              minRange: 5,
              labels: {
                formatter: function () {
                  return smartFormatter(this);
                },
              },
              top: '14%',
              height: '86%',
              offset: 0,
              plotLines: plotLines?.map((e) => {
                return {
                  color: e.color || '#FF0000',
                  width: e.width || 2,
                  value: Number(e.value),
                  dashStyle: 'shortdash',
                  zIndex: 1,
                  label: {
                    text: `警戒阈值 ${e.value}`,
                    align: 'left',
                    style: {
                      color: e.color || '#FF0000',
                    },
                  },
                };
              }),
            },
            {
              // 专用于 event 轨道的隐藏 yAxis，固定在图表顶部
              title: {
                text: '事件变更',
                align: 'high',
                rotation: 0,
                offset: 0,
                y: 14,
                style: {
                  fontSize: '11px',
                  color: '#F4BE89',
                  fontWeight: 'normal',
                },
              },
              labels: { enabled: false },
              gridLineWidth: 0,
              tickLength: 0,
              lineWidth: 0,
              min: -1,
              max: 1,
              top: '0%',
              height: '10%',
              offset: 0,
            },
          ]
        : {
            title: {
              text: unit ? `单位: ${unit}` : '',
            },
            min: 0,
            minRange: 5,
            labels: {
              formatter: function () {
                return smartFormatter(this);
              },
            },
            plotLines: plotLines?.map((e) => {
              return {
                color: e.color || '#FF0000',
                width: e.width || 2,
                value: Number(e.value),
                dashStyle: 'shortdash',
                zIndex: 1,
                label: {
                  text: `警戒阈值 ${e.value}`,
                  align: 'left',
                  style: {
                    color: e.color || '#FF0000',
                  },
                },
              };
            }),
          },
      series:
        eventTrackSeries.length > 0
          ? [
              ...series.map((s, i) => ({
                ...s,
                yAxis: 0,
                // 显式指定颜色，避免 event 轨道 series 干扰颜色索引分配
                color: s.color || (chartColors as string[])[i % (chartColors as string[]).length],
              })),
              ...eventTrackSeries,
            ]
          : series,
      credits: {
        enabled: false, // 禁用 Highcharts 版权信息
      },
      noData: {
        style: {
          fontSize: '12px',
        },
      },
    };

    if (plotBands?.from) {
      console.log('plotBands', plotBands);
      let to = plotBands.to;
      if (!to) {
        to = series[0]?.data[series[0]?.data.length - 1]?.x;
      } else {
        to = to * 1000;
      }
      obj.xAxis.plotBands = [
        {
          from: plotBands.from * 1000, // 起点时间戳（毫秒）
          to, // 终点时间戳（毫秒）
          color: 'rgba(245,34,45,0.4)', // 红色遮罩
        },
      ];
    }

    obj.chart = {
      events: {
        // 鼠标离开图表时手动隐藏 tooltip（防御性处理：若 Pointer.prototype.reset 被全局覆写导致 tooltip 无法自动隐藏）
        mouseLeave: function (this: Highcharts.Chart) {
          this.tooltip?.hide();
          this.xAxis?.[0]?.hideCrosshair();
        },
      },
    };

    if (series.length > 20) {
      obj.chart.boost = {
        enabled: true,
        useGPUTranslations: true,
      };
      Highcharts.setOptions({
        boost: {
          enabled: true, // 启用高性能模式
          useGPUTranslations: true, // 使用 GPU 加速
        },
      });
    }

    setChartOptions(obj);

    if (hasLegend) {
      setLegendData(
        getLegendValues(
          seriesData,
          {
            unit: options?.standardOptions?.util,
            decimals: options?.standardOptions?.decimals,
            dateFormat: options?.standardOptions?.dateFormat,
          },
          hexPalette,
          custom.stack === 'noraml',
        ),
      );
    } else {
      setLegendData([]);
    }
    console.log('chartOptions', obj);
  }, [
    JSON.stringify(seriesData),
    JSON.stringify(custom),
    JSON.stringify(options),
    themeMode,
    JSON.stringify(overrides),
    JSON.stringify(events),
    JSON.stringify(time),
  ]);

  useEffect(() => {
    // TODO: 这里布局变化了，但是 fc-plot 没有自动 resize，所以这里需要手动 resize
    if (chartRef.current) {
      // chartRef.current.handleResize();
    }
  }, [placement, JSON.stringify(legendEleSize)]);

  // 防御性处理：若 Pointer.prototype.reset 被全局覆写（如 Rule3/Chart.tsx 中为多 chart 联动而覆写），
  // Highcharts 自身无法在鼠标移出时隐藏 tooltip，需在容器 DOM 层面监听 mouseleave 手动隐藏
  useEffect(() => {
    const container = chartContainerRef.current;
    if (!container) return;

    const handleMouseLeave = () => {
      try {
        // HighchartsReact ref 在不同版本/使用方式下，ref.current 可能是组件实例（需访问 .chart）也可能直接是 chart 实例
        const chart = chartRef.current?.chart || chartRef.current;
        if (chart) {
          chart.tooltip?.hide();
          chart.xAxis?.[0]?.hideCrosshair();
        }
      } catch (e) {
        // ignore
      }
    };

    container.addEventListener('mouseleave', handleMouseLeave);
    return () => {
      container.removeEventListener('mouseleave', handleMouseLeave);
    };
  }, []);

  // 在每次 chartOptions 更新后，确保 chart 实例的 pointer.reset 能正确隐藏 tooltip
  // 注意：不要全局覆写 Pointer.prototype.reset，只修复当前 chart 实例的行为
  useEffect(() => {
    const chart = chartRef.current?.chart || chartRef.current;
    if (chart && chart.pointer) {
      // 保存原始的 reset 方法（如果存在的话）
      const origReset = chart.pointer.reset;
      // 覆写实例层面的 reset：允许 Highcharts 正常调用 reset，但确保 tooltip 被隐藏
      chart.pointer.reset = function (...args: any[]) {
        // 先调用原始的 reset（如果 Pointer.prototype.reset 被全局覆写，这里也是空函数，没问题）
        if (origReset) {
          origReset.apply(this, args);
        }
        // 手动确保 tooltip 被隐藏
        try {
          chart.tooltip?.hide();
        } catch (e) {
          // ignore
        }
      };
    }
  }, [JSON.stringify(chartOptions)]);

  let tableColumn: ColumnProps<DataItem>[] = [
    {
      title: `Series (${series.length})`,
      dataIndex: 'name',
      ellipsis: {
        showTitle: false,
      },
      render: (text, record: any) => {
        return (
          <NameWithTooltip record={record}>
            <div className='ant-table-cell-ellipsis'>
              {record.offset && record.offset !== 'current' ? <span style={{ paddingRight: 5 }}>offfset {record.offset}</span> : ''}
              <span>{text}</span>
            </div>
          </NameWithTooltip>
        );
      },
    },
  ];
  _.forEach(legendColumns, (column) => {
    tableColumn = [
      ...tableColumn,
      {
        title: t(`panel.options.legend.${column}`),
        dataIndex: column,
        width: 100,
        sorter: (a, b) => a[column].stat - b[column].stat,
        render: (text) => {
          return text.text;
        },
      },
    ];
  });

  // 是否添加详情
  if (detailUrl) {
    tableColumn = [
      ...tableColumn,
      {
        title: detailName,
        dataIndex: 'detail',
        width: 60,
        render: (_text, record: any) => {
          const url = detailFormatter(record);
          return (
            <a href={url} target='_blank'>
              {detailName}
            </a>
          );
        },
      },
    ];
  }

  return (
    <div
      className='renderer-timeseries-container'
      style={{
        display: placement === 'right' ? 'flex' : 'block',
      }}
    >
      <div
        className='renderer-timeseries-graph'
        style={{
          height: _chartHeight,
          minHeight: '70%',
          width: '100%',
          minWidth: 0,
        }}
      >
        <div ref={chartContainerRef} style={{ height: '100%', width: '100%' }}>
          <HighchartsReact
            ref={chartRef}
            highcharts={Highcharts}
            options={chartOptions}
            containerProps={{ style: { height: '100%', width: '100%' } }}
          />
        </div>
      </div>
      {showTable && (
        <div
          className='renderer-timeseries-legend-table'
          style={{
            [inDashboard ? 'maxHeight' : 'maxHeight']: _tableHeight,
            // height: legendEleSize?.height! + 14,
            width: placement === 'right' ? (isExpanded ? '100%' : 'max-content') : '100%',
            maxWidth: placement === 'right' ? (isExpanded ? '100%' : '40%') : '100%',
            overflow: 'hidden',
            overflowY: 'auto',
            display: hasLegend ? 'block' : 'none',
            flexShrink: displayMode === 'table' ? 1 : 0,
            minHeight: 0,
          }}
        >
          {displayMode === 'table' && (
            <div ref={legendEleRef}>
              <Table
                rowKey='id'
                size='small'
                className='scroll-container-table'
                columns={tableColumn}
                dataSource={legendData}
                pagination={false}
                rowClassName={(record) => {
                  return record.disabled ? 'disabled' : '';
                }}
                onRow={(record) => {
                  return {
                    onClick: () => {
                      const newActiveLegend = activeLegend !== record.id ? record.id : '';
                      setActiveLegend(newActiveLegend);
                      setSeriesData(
                        _.map(seriesData, (subItem) => {
                          return {
                            ...subItem,
                            visible: newActiveLegend
                              ? legendBehaviour === 'hideItem'
                                ? newActiveLegend !== subItem.id
                                : newActiveLegend === subItem.id
                              : true,
                          };
                        }),
                      );
                    },
                  };
                }}
              />
            </div>
          )}
          {displayMode === 'list' && !_.isEmpty(legendData) && (
            <div className='renderer-timeseries-legend-container' ref={legendEleRef}>
              <div
                className={classNames({
                  'renderer-timeseries-legend-list': true,
                  'renderer-timeseries-legend-list-placement-right': placement === 'right',
                  'scroll-container': true,
                })}
              >
                {_.map(legendData, (item) => {
                  return (
                    <div
                      key={item.id}
                      onClick={() => {
                        const newActiveLegend = activeLegend !== item.id ? item.id : '';
                        setActiveLegend(newActiveLegend);
                        setSeriesData(
                          _.map(seriesData, (subItem) => {
                            return {
                              ...subItem,
                              visible: newActiveLegend
                                ? legendBehaviour === 'hideItem'
                                  ? newActiveLegend !== subItem.id
                                  : newActiveLegend === subItem.id
                                : true,
                            };
                          }),
                        );
                      }}
                      className={classNames('renderer-timeseries-legend-list-item', {
                        disabled: item.disabled,
                      })}
                    >
                      <span className='renderer-timeseries-legend-color-symbol' style={{ backgroundColor: item.color }} />
                      <NameWithTooltip record={item}>
                        <span className='renderer-timeseries-legend-list-item-name'>{item.name}</span>
                      </NameWithTooltip>

                      <span className='renderer-timeseries-legend-list-item-calcs'>
                        {_.map(legendColumns, (column) => {
                          return (
                            <span key={column}>
                              {t(`panel.options.legend.${column}`)}: {item[column].text}
                            </span>
                          );
                        })}
                      </span>
                      <span className='renderer-timeseries-legend-list-item-link'>
                        {detailUrl && (
                          <a href={detailFormatter(item)} target='_blank'>
                            {detailName}
                          </a>
                        )}
                      </span>
                    </div>
                  );
                })}
              </div>
              {placement === 'right' && (
                <div
                  className='renderer-timeseries-legend-toggle'
                  onClick={() => {
                    setIsExpanded(!isExpanded);
                  }}
                >
                  {isExpanded ? <VerticalLeftOutlined /> : <VerticalRightOutlined />}
                </div>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
