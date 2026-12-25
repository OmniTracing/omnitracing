import React, { useEffect, useContext, useState, useRef } from 'react';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { getMonitorData } from '@/services/paasMonitor';
import { parseRange } from '@/components/TimeRangePicker';
import { CommonStateContext } from '@/App';
import { Spin } from 'antd';
import styles from './Chart.module.less';
import moment from 'moment';

interface Iprops {
  filter: any;
  data: any;
  activeChart: any;
}

function Chart(props: Iprops) {
  const { filter, data, activeChart } = props;
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [options, setOptions] = useState({});
  const [active, setActive] = useState(false);
  const [loading, setLoading] = useState(false);
  const chartRef = useRef<any>();
  const wrapperRef = useRef<any>();
  const [refreshKey, setRefreshKey] = useState(1);

  useEffect(() => {
    let parseTime = parseRange(filter?.range);
    if (!filter.instance) {
      const obj = {
        title: {
          text: data.metricCname, // 图表标题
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
            text: `单位: ${data.unit}`, // Y 轴标题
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
        lang: {
          noData: '暂无数据，请稍后再试',
        },
      };
      setOptions(obj);
      return;
    }
    const start = moment(parseTime.start).unix();
    const end = moment(parseTime.end).unix();
    const params: any = {};
    params.startTime = start;
    params.endTime = end;
    params.groupId = groupId;
    params.service = filter?.service;
    params.instanceId = filter?.instance;
    params.metricName = data.metricName;
    params.paasType = filter?.pass;
    params.period = filter?.realStep;
    params.env = filter?.namespace;
    console.log('chartRef', chartRef.current);
    setLoading(true);
    getMonitorData(params).then((res) => {
      setLoading(false);
      const dat = res.dat;
      const xAxis = dat?.[0].timestamps || [];
      const series =
        dat?.map((item) => {
          return {
            name: item.metric.paas_instance_id,
            data: item.values.map((e) => Number(e)),
            color: '#1f62e0',
          };
        }) || [];

      const formatTooltip = (point) => `
        <div class="formatTooltip">
          <div><span style="color:${point.series.color}">●</span><span style="color: #666">${moment(point.category * 1000).format(
        'YY-MM-DD HH:mm:ss',
      )} :</span> <span style="font-weight: 600">${point.y}${data.unit}</span></div>
        </div>
      `;

      function isMidnight(timestamp) {
        const date = new Date(timestamp);
        return date.getHours() === 0;
      }

      const formatTime = (point) => {
        // console.log('point', point);
        const axis = point.axis;
        const timestamp = point.value * 1000;
        const isMultiDay = axis.categories[axis.categories.length - 1] - axis.categories[0] > 86400; // 24小时判断
        console.log('isMultiDay', isMultiDay);
        if (isMultiDay && isMidnight(timestamp)) {
          return moment(timestamp).format('MM-DD');
        } else {
          return moment(timestamp).format('HH:mm');
        }
      };

      const obj = {
        title: {
          text: data.metricCname, // 标题文本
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
        xAxis: {
          categories: xAxis, // X 轴分类
          labels: {
            formatter: function (label) {
              return formatTime(this);
            },
          },
        },
        yAxis: {
          title: {
            text: `单位: ${data.unit}`, // Y 轴标题
          },
          min: 0, // 强制 Y 轴最小值为 0（底部）
          minRange: 5,
        },
        series: series,
        tooltip: {
          valueSuffix: data.unit, // 提示框中的数值后缀
          formatter: function () {
            // this 指向当前数据点
            return formatTooltip(this);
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
  }, [filter, data]);

  useEffect(() => {
    if (activeChart.metricName === data.metricName) {
      console.log('chart', activeChart, data);
      wrapperRef.current.scrollIntoView({ block: 'center', behavior: 'smooth' });
      setActive(true);
    } else {
      setActive(false);
    }
  }, [activeChart]);

  return (
    <Spin spinning={loading}>
      <div className={`${styles.card} ${active ? styles.active : ''}`} style={{ width: '100%', height: '350px' }} ref={wrapperRef}>
        <HighchartsReact ref={chartRef} highcharts={Highcharts} options={options} containerProps={{ style: { height: '100%', width: '100%' } }} />
      </div>
    </Spin>
  );
}

export default Chart;
