import React, { useEffect, useRef, useMemo } from 'react';
import Highcharts from 'highcharts';
import HighchartsReact from 'highcharts-react-official';
import { Spin, Button } from 'antd';
import { UndoOutlined } from '@ant-design/icons';
import moment from 'moment';
import { HistogramData } from '../../types';
import styles from './index.module.less';

interface HistogramProps {
  data: HistogramData;
  loading?: boolean;
  onRangeSelect: (start: number, end: number) => void;
  onUndo?: () => void;
  canUndo?: boolean;
  range?: {
    start: number;
    end: number;
  };
}

const Histogram: React.FC<HistogramProps> = ({ data, loading = false, onRangeSelect, onUndo, canUndo = false, range }) => {
  const chartRef = useRef<HighchartsReact.RefObject>(null);
  const [chart, setChart] = React.useState<Highcharts.Chart | null>(null);

  // 构建 Highcharts 配置
  const chartOptions: Highcharts.Options = useMemo(() => {
    return {
      chart: {
        type: 'column',
        height: 200,
        zoomType: 'x',
        backgroundColor: '#fafafa',
        resetZoomButton: {
          position: {
            align: 'right',
            verticalAlign: 'top',
            y: 0,
          },
        },
      },
      title: {
        text: '',
      },
      xAxis: {
        type: 'datetime',
        min: range ? range.start * 1000 : undefined,
        max: range ? range.end * 1000 : undefined,
        labels: {
          format: '{value:%H:%M}', // 🎯 HH:MM 格式
        },
      },
      yAxis: {
        title: {
          text: '日志数量',
        },
        min: 0,
      },
      plotOptions: {
        column: {
          stacking: data.isStacked ? 'normal' : undefined, // 🎯 动态堆叠
          pointPadding: 0.1,
          borderWidth: 0,
          groupPadding: 0.1,
          shadow: false,
        },
        series: {
          cursor: 'crosshair',
          states: {
            hover: {
              brightness: 0.1,
            },
          },
        },
      },
      series: data.series.map((s) => ({
        name: s.name,
        type: 'column',
        data: s.data.map(([ts, count]) => ({
          x: ts, // 已经是毫秒时间戳
          y: count,
        })),
        color: s.color,
      })) as any,
      legend: {
        enabled: data.isStacked, // 🎯 堆叠时显示图例
        align: 'right',
        verticalAlign: 'top',
        layout: 'vertical',
        itemStyle: {
          fontSize: '12px',
        },
      },
      credits: {
        enabled: false,
      },
      tooltip: {
        shared: data.isStacked, // 🎯 堆叠时共享 tooltip
        xDateFormat: '%Y-%m-%d %H:%M:%S',
        formatter: data.isStacked
          ? undefined
          : function () {
              return `
            <b>${moment(this.x).format('YYYY-MM-DD HH:mm:ss')}</b><br/>
            日志数量: <b>${this.y}</b>
          `;
            },
      },
    };
  }, [data, range]);

  // 监听拖选事件
  useEffect(() => {
    if (!chart) return;

    // Highcharts 拖选事件
    const handleSelection = (event: any) => {
      console.log('handleSelection', event);

      if (event.resetSelection) {
        // 重置缩放，计算全量数据的时间范围
        const xAxis = event.target.xAxis[0];
        const { dataMin, dataMax } = xAxis;
        if (dataMin !== undefined && dataMax !== undefined) {
          const start = Math.floor(dataMin / 1000);
          const end = Math.ceil(dataMax / 1000);
          onRangeSelect(start, end);
        }
        return;
      }

      if (event.xAxis && event.xAxis[0]) {
        const start = Math.floor(event.xAxis[0].min / 1000); // 转换为秒
        const end = Math.ceil(event.xAxis[0].max / 1000);
        onRangeSelect(start, end);
        return false; // 阻止默认缩放，使用外部 range 控制
      }
    };

    Highcharts.addEvent(chart, 'selection', handleSelection);

    // 清理事件监听
    return () => {
      Highcharts.removeEvent(chart, 'selection', handleSelection);
    };
  }, [chart, onRangeSelect]);

  if (loading) {
    return (
      <div className={styles.loading}>
        <Spin />
      </div>
    );
  }

  // 无数据时不展示,由下方列表展示空态
  if (!data.series.length || data.series.every((s) => s.data.length === 0)) {
    return null;
  }

  return (
    <div className={styles.histogram}>
      {/* 撤销按钮 */}
      {canUndo && onUndo && (
        <Button size='small' icon={<UndoOutlined />} onClick={onUndo} className={styles.undoBtn}>
          撤销
        </Button>
      )}

      {/* 图表 */}
      <HighchartsReact highcharts={Highcharts} options={chartOptions} ref={chartRef} callback={setChart} />
    </div>
  );
};

export default Histogram;
