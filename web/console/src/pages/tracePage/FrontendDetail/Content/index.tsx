import React, { useState } from 'react';
import { Space, Spin, Button, Tooltip } from 'antd';
import { LeftOutlined, DownOutlined, RightOutlined } from '@ant-design/icons';
import TraceDetailHeader from '../Header';
import Timeline from '../Timeline';
import { ViewRangeTimeUpdate, IViewRange, TUpdateViewRangeTimeFunction } from '../types';
import { trackRange } from '../index.track';
import { Trace } from '../../type';
import ScrollManager from '../Timeline/ScrollManager';
import { scrollBy, scrollTo } from '../Timeline/scroll-page';
import SpanGraph from '../Header/SpanGraph';
import TraceStatistics from '../TraceStatistics';
import Log from '../Log';
import { ReloadOutlined } from '@ant-design/icons';
interface IProps {
  trace: Trace;
  onBack?: () => void;
  loading: boolean;
  refresh: () => void;
  traceType?: string;
  restoreLinkedTrace?: boolean;
}

export default function TraceDetail(props: IProps) {
  const { trace, onBack, loading, refresh, traceType } = props;
  const [collapseHeader, setCollapseHeader] = useState(false);
  const [activeTab, setActiveTab] = useState('1');
  const [viewRange, setViewRange] = useState<IViewRange>({
    time: {
      current: [0, 1],
    },
  });

  const updateViewRangeTime: TUpdateViewRangeTimeFunction = (start: number, end: number, trackSrc?: string) => {
    if (trackSrc) {
      trackRange(trackSrc, [start, end], viewRange.time.current);
    }
    const current: [number, number] = [start, end];
    const time = { current };
    setViewRange({ time });
  };

  const updateNextViewRangeTime = (update: ViewRangeTimeUpdate) => {
    const time = { ...viewRange.time, ...update };
    setViewRange({ time });
  };
  const _scrollManager: ScrollManager = new ScrollManager(undefined, {
    scrollBy,
    scrollTo,
  });

  return (
    <Spin spinning={loading} wrapperClassName='traceLoding'>
      <div className='ub-flex ub-items-center ub-space-between'>
        {onBack && <LeftOutlined onClick={() => onBack()} style={{ marginRight: 8 }} />}
        <div className='page-title' onClick={() => setCollapseHeader(!collapseHeader)} style={{ height: 32, lineHeight: '32px', margin: 0 }}>
          <Space>
            <Tooltip title={trace?.traceName}>
              <span className='traceName truncate inline-block max-w-[200px] align-middle'>{trace?.traceName}</span>
            </Tooltip>
            <span className='traceID'>{trace?.traceID}</span>
            {collapseHeader ? <RightOutlined /> : <DownOutlined />}
          </Space>
        </div>
        <Button type='primary' icon={<ReloadOutlined />} onClick={refresh} />
      </div>

      <div className='tracing-detail'>
        {trace && !collapseHeader && (
          <TraceDetailHeader
            trace={trace}
            viewRange={viewRange}
            updateViewRangeTime={updateViewRangeTime}
            updateNextViewRangeTime={updateNextViewRangeTime}
            tabChange={(val) => setActiveTab(val)}
          />
        )}
        {activeTab === '1' ? (
          <>
            <div>
              <SpanGraph
                trace={trace}
                viewRange={viewRange}
                updateNextViewRangeTime={updateNextViewRangeTime}
                updateViewRangeTime={updateViewRangeTime}
              />
            </div>
            {trace && (
              <Timeline
                trace={trace}
                viewRange={viewRange}
                updateViewRangeTime={updateViewRangeTime}
                updateNextViewRangeTime={updateNextViewRangeTime}
                registerAccessors={_scrollManager.setAccessors}
                scrollToFirstVisibleSpan={_scrollManager.scrollToFirstVisibleSpan}
                traceType={traceType}
              />
            )}
          </>
        ) : activeTab === '2' ? (
          <>{trace && <TraceStatistics trace={trace} uiFindVertexKeys={new Set()} uiFind={undefined} />}</>
        ) : activeTab === '3' ? (
          <>{trace && <Log trace={trace} />}</>
        ) : (
          <></>
        )}
      </div>
    </Spin>
  );
}
