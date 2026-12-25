import React from 'react';
import { Switch, Radio, Button, Space, Tooltip, Checkbox } from 'antd';
import { BarChartOutlined, DownloadOutlined, SortAscendingOutlined, SortDescendingOutlined } from '@ant-design/icons';
import Histogram from '../Histogram';
import { SortDirection, HistogramData } from '../../types';
import styles from './index.module.less';

interface ControlBarProps {
  histogramVisible: boolean;
  onHistogramVisibleChange: (visible: boolean) => void;
  histogramDrillDown: boolean;
  onHistogramDrillDownChange: (drillDown: boolean) => void;
  direction: SortDirection;
  onDirectionChange: (direction: SortDirection) => void;
  totalCount: number;
  /** 总命中数（从直方图数据提取，可选） */
  totalHits?: number;
  /** 直方图数据 */
  histogramData: HistogramData;
  /** 直方图加载状态 */
  histogramLoading?: boolean;
  /** 直方图拖选回调 */
  onHistogramRangeSelect?: (start: number, end: number) => void;
  /** 撤销回调 */
  onHistogramUndo?: () => void;
  /** 是否可撤销 */
  canHistogramUndo?: boolean;
  onDownload?: () => void;
  range?: {
    start: number;
    end: number;
  };
}

const ControlBar: React.FC<ControlBarProps> = ({
  histogramVisible,
  onHistogramVisibleChange,
  histogramDrillDown,
  onHistogramDrillDownChange,
  direction,
  onDirectionChange,
  totalCount,
  totalHits,
  histogramData,
  histogramLoading,
  onHistogramRangeSelect,
  onHistogramUndo,
  canHistogramUndo,
  onDownload,
  range,
}) => {
  return (
    <div className={styles.controlBarWrapper}>
      <div className={styles.controlBar}>
        <div className={styles.left}>
          <Space>
            <Tooltip title='显示/隐藏直方图'>
              <span className={styles.switchItem}>
                <BarChartOutlined />
                <Switch size='small' checked={histogramVisible} onChange={onHistogramVisibleChange} />
              </span>
            </Tooltip>
            <span className={styles.count}>
              (当前加载{totalCount}条{totalHits !== undefined && <> / 总条数{totalHits}</>})
            </span>
            {histogramVisible && (
              <span className={styles.switchItem}>
                <Checkbox checked={histogramDrillDown} onChange={(e) => onHistogramDrillDownChange(e.target.checked)}>
                  分level下钻
                </Checkbox>
              </span>
            )}
          </Space>
        </div>
        <div className={styles.right}>
          <Space>
            <Radio.Group value={direction} onChange={(e) => onDirectionChange(e.target.value)} size='small' buttonStyle='solid'>
              <Radio.Button value='backward'>
                <SortDescendingOutlined /> 倒序
              </Radio.Button>
              <Radio.Button value='forward'>
                <SortAscendingOutlined /> 升序
              </Radio.Button>
            </Radio.Group>
            <Button size='small' icon={<DownloadOutlined />} onClick={onDownload} disabled={totalCount === 0}></Button>
          </Space>
        </div>
      </div>
      {histogramVisible && (
        <Histogram
          data={histogramData}
          loading={histogramLoading}
          onRangeSelect={onHistogramRangeSelect || (() => {})}
          onUndo={onHistogramUndo}
          canUndo={canHistogramUndo}
          range={range}
        />
      )}
    </div>
  );
};

export default ControlBar;
