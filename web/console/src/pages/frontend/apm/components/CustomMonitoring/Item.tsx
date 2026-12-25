import React, { useEffect, useContext, useState, useRef } from 'react';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { parseRange } from '@/components/TimeRangePicker';
import { CommonStateContext } from '@/App';
import { Dropdown, Modal, Spin } from 'antd';
import styles from './item.module.less';
import moment from 'moment';
import { getChartDataApi, getRelateRule } from '@/services/indicator';
import { convertToSeconds } from '@/utils';
import { MINSTEP_AUTO } from '../../config';
import { UnorderedListOutlined } from '@ant-design/icons';
import Form from '@/pages/alertRules/Form';
import { getWarningStrategy } from '@/services/warning';

interface Iprops {
  filter: any;
  data: any;
  search: any;
  config: any;
  metricList: any;
  active?: boolean;
}

function mergeArrays(arr1, arr2) {
  // 校验数组长度是否一致
  if (arr1.length !== arr2.length) {
    console.warn('两个数组长度不一致，将以较短数组为准');
  }

  // 按索引合并，arr1元素乘以1000
  return arr1.map((item, index) => {
    // 处理数组长度不一致的情况（取存在的元素）
    const val2 = index < arr2.length ? arr2[index] : null;
    return [item * 1000, val2];
  });
}

/**
 * 根据目标日期和原时间戳，获取同一时间点的新时间戳
 * @param targetDate 目标日期（格式：YYYY-MM-DD）
 * @param originalTimestamp 原时间戳（毫秒级）
 * @returns 新时间戳（目标日期 + 原时间戳的时分秒）
 */
const getSameTimeTimestamp = (targetDate: string, originalTimestamp: any): any => {
  // 1. 解析原时间戳，提取时分秒
  const originalTime = moment(originalTimestamp);
  const hours = originalTime.hours();
  const minutes = originalTime.minutes();
  const seconds = originalTime.seconds();
  const milliseconds = originalTime.milliseconds();

  // 2. 解析目标日期，设置时分秒为原时间戳的时分秒
  const targetTime = moment(targetDate).hours(hours).minutes(minutes).seconds(seconds).milliseconds(milliseconds);

  // 3. 转为毫秒级时间戳
  return targetTime;
};

function Chart(props: Iprops) {
  const { filter, data, search, config, metricList, active: isActive } = props;
  const [options, setOptions] = useState({});
  const [active, setActive] = useState(false);
  const [loading, setLoading] = useState(false);
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [customConfig, setCustomConfig] = useState<any>({});
  const chartRef = useRef<any>();
  const wrapperRef = useRef<any>();
  const [type, setType] = useState<any>();
  const [values, setValues] = useState({});
  // 请求竞态保护：记录最新一次请求序号，切换应用时丢弃过期请求
  const requestIdRef = useRef(0);

  const getData = (params) => {
    return new Promise((resolve, reject) => {
      getChartDataApi(params).then((res) => {
        resolve(res);
      });
    });
  };

  const initData = (currentSearch = search) => {
    const requestId = ++requestIdRef.current;
    setLoading(true);
    const timeSelect = currentSearch.timeSelect.checked;
    const params: any = {};
    let parseTime = parseRange(filter?.range);
    let step = filter.realStep;
    const { metric_group_id, id } = data;
    const start = moment(parseTime.start).unix();
    const end = moment(parseTime.end).unix();
    params.start_time = start;
    params.end_time = end;
    params.metric_group_id = metric_group_id;
    params.metric_id = id;
    params.period = filter?.granularity;
    params.namespace = filter?.namespace;
    params.step = step;
    params.group_by = currentSearch?.groupBy;
    params.label_filters = currentSearch?.left?.labels
      ?.map((e) => {
        return {
          label_key: e.label_key,
          op: e.op,
          values: e.values,
        };
      })
      .filter((e) => e.values && e.values?.length)
      // service_name 强制用最新 filter.fe_service_name，避免切换应用时拿到 search 里的旧应用名
      .map((e) => (e.label_key === 'service_name' ? { ...e, values: filter.fe_service_name ? [filter.fe_service_name] : e.values } : e));
    let PromiseReq = [getData(params)];

    const timeConfig: any = [
      {
        name: '当前周期',
        color: '#1f62e0',
      },
    ];
    if (timeSelect.length) {
      timeSelect.forEach((e) => {
        const clonePrams = { ...params };
        if (e === 'day') {
          clonePrams.start_time = moment(start * 1000)
            .subtract(1, 'day')
            .unix();
          clonePrams.end_time = moment(end * 1000)
            .subtract(1, 'day')
            .unix();
          timeConfig.push({
            name: '同比(一天前)',
            color: '#ee8033',
          });
        }
        if (e === 'week') {
          clonePrams.start_time = moment(start * 1000)
            .subtract(1, 'week')
            .unix();
          clonePrams.end_time = moment(end * 1000)
            .subtract(1, 'week')
            .unix();
          timeConfig.push({
            name: '同比(一周前)',
            color: '#68DF7E',
          });
        }
        if (e === 'custom') {
          clonePrams.start_time = getSameTimeTimestamp(currentSearch.timeSelect.customValue, start * 1000).unix();
          clonePrams.end_time = clonePrams.end_time + end - start;
          timeConfig.push({
            name: currentSearch.timeSelect.customValue,
            color: '#C76EF4',
          });
        }
        PromiseReq.push(getData(clonePrams));
      });
    }
    Promise.all(PromiseReq).then((res: any) => {
      // 过期请求（切换应用后旧请求晚返回）直接丢弃，避免覆盖新数据
      if (requestId !== requestIdRef.current) return;
      setLoading(false);
      const series: any = [];
      for (let i = 0; i < res.length; i++) {
        const dat = res[i].dat;
        dat?.metric_series.forEach((item) => {
          let obj: any = {
            name: `${timeConfig[i].name}(${item.series_name})`,
            data: mergeArrays(res[0]?.dat?.metric_series[0].time_stamp, item.values),
            connectNulls: true,
          };
          if (dat?.metric_series?.length === 1) {
            obj.color = timeConfig[i].color;
          }
          series.push(obj);
        });
      }

      const formatTooltip2 = (point) => {
        let time = moment(point.category).format('HH:mm:ss');
        let tooltipContent = '<div class="formatTooltip">';
        tooltipContent += `<span style="color: #666">${time}</span></br>`;
        point.points.forEach((point) => {
          // toFixed(4)：四舍五入保留4位小数
          const formattedValue = point.y ? point.y.toFixed(4) : point.y;
          // 拼接每个系列的名称和格式化后的值

          tooltipContent += `<span style="color:${point.series.color}">●</span><span style="color: #666">${point.series.name} :</span> <span style="font-weight: 600">${formattedValue}</span></br
        `;
          tooltipContent += '</br>';
        });
        tooltipContent += '</div>';
        return tooltipContent;
      };

      const obj = {
        title: {
          text: data.metric_alias, // 标题文本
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
        chart: {
          zoomType: 'x',
          resetZoomButton: {
            position: {
              align: 'right',
              verticalAlign: 'top',
              y: -50,
            },
          },
          backgroundColor: '#f9f9f9',
        },
        xAxis: {
          type: 'datetime',
          // categories: xAxis,
        },
        yAxis: {
          title: {
            text: `单位: ${config?.map?.unitOptions[data.unit]}`, // Y 轴标题
          },
          min: 0, // 强制 Y 轴最小值为 0（底部）
          minRange: 5,
        },
        series: series,
        legend: {
          maxHeight: 80,
        },
        tooltip: {
          shared: true,
          crosshairs: true,
          formatter: function (this: any) {
            const points = this.points;
            let s = `<div style="font-size: 12px">${moment(this.x).format('YYYY-MM-DD HH:mm:ss')}</div>`;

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
        credits: {
          enabled: false, // 禁用 Highcharts 版权信息
        },
        noData: {
          style: {
            fontSize: '12px',
          },
        },
        lang: {
          noData: '暂无数据，请稍后再试',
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
      };
      setOptions(obj);
    });
  };

  useEffect(() => {
    initData(search);
    const groupName = metricList.find((e) => e.metric_group_id === data.metric_group_id)?.metric_group_alias;
    setCustomConfig({
      data: { ...data, source: 'FRONT' },
      search,
      filter: { ...filter, service_name: filter.fe_service_name, fe_service_name: filter.fe_service_name },
      groupName,
    });
  }, [filter, search, data]);

  // 监听自动刷新（仅当当前 Tab 激活时生效）
  useEffect(() => {
    let refreshTimer: NodeJS.Timeout | null = null;

    if (filter.autoRefresh && isActive) {
      // 设置30秒自动刷新定时器
      refreshTimer = setInterval(() => {
        initData(search);
      }, 30000); // 30秒
    }

    return () => {
      if (refreshTimer) {
        clearInterval(refreshTimer);
        refreshTimer = null;
      }
    };
  }, [filter.autoRefresh, search, filter, isActive]);

  const items = [
    {
      key: '1',
      label: <span>配置告警</span>,
    },
  ];

  const onClick = (e) => {
    console.log(e);
    setType('');
    setValues({
      rule_type: 'promql_metric_group',
    });
    getRelateRule({ dashboard_type: 'CUSTOM_METRIC', relate_ids: customConfig?.data?.id + '' }).then((res) => {
      console.log(res);
      if (res.dat?.length) {
        let id = res.dat[0]?.alert_rule_id;
        getWarningStrategy(id).then((res) => {
          const data = res.dat || {};
          setValues(data);
        });
        setType(1);
      }
    });
    if (e.key === '1') {
      setIsModalOpen(true);
    }
  };

  const handleCancel = () => {
    setType('');
    setIsModalOpen(false);
  };

  return (
    <Spin spinning={loading}>
      <div className={`${styles.card} ${active ? styles.active : ''}`} style={{ width: '100%', height: '350px' }} ref={wrapperRef}>
        <Dropdown menu={{ items, onClick }} placement='bottomLeft'>
          <UnorderedListOutlined className={styles.config} />
        </Dropdown>
        <HighchartsReact ref={chartRef} highcharts={Highcharts} options={options} containerProps={{ style: { height: '100%', width: '100%' } }} />
      </div>
      <Modal title='告警配置' width={'90%'} open={isModalOpen} onCancel={handleCancel} footer={null}>
        <Form ruleType={3} customConfig={customConfig} type={type} initialValues={values} feType='frontend' from='apm' onSuccess={handleCancel} />
      </Modal>
    </Spin>
  );
}

export default Chart;
