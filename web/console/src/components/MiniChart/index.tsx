import React, { useEffect, useContext, useState, useRef } from 'react';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { Spin } from 'antd';

interface Iprops {
  data: any;
  height?: any;
  color?: any;
}

function Chart(props: Iprops) {
  const { height = 80, data, color = '#1890ff' } = props;
  const [options, setOptions] = useState({});
  const [loading, setLoading] = useState(false);
  const chartRef = useRef<any>();
  const wrapperRef = useRef<any>();

  useEffect(() => {
    const obj = {
      chart: {
        type: 'line',
        height: height,
        margin: [0, 0, 0, 0],
        backgroundColor: 'transparent',
      },
      title: {
        text: '', // 隐藏标题
      },
      credits: {
        enabled: false, // 隐藏版权信息
      },
      xAxis: {
        visible: false, // 隐藏 x 轴
      },
      yAxis: {
        visible: false, // 隐藏 y 轴
      },
      legend: {
        enabled: false, // 隐藏图例
      },
      tooltip: {
        overflow: 'allow',
        outside: true,
        style: {
          overflow: 'visible', // CSS 允许溢出
          whiteSpace: 'nowrap', // 防止文本换行（可选）
        },
        enabled: true, // 可以保留 tooltip
      },
      series: data,
      exporting: {
        enabled: false, // 禁用导出功能
      },
    };
    setOptions(obj);
  }, [data]);

  return (
    <Spin spinning={loading}>
      <div style={{ width: '100%', height: height }} ref={wrapperRef}>
        <HighchartsReact ref={chartRef} highcharts={Highcharts} options={options} />
      </div>
    </Spin>
  );
}

export default Chart;
