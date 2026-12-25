import React from 'react';

import _get from 'lodash/get';
import _maxBy from 'lodash/maxBy';
import _values from 'lodash/values';
import { Tabs } from 'antd';
import { formatDatetime, formatDuration } from '../../utils/date';
import { Trace } from '../../type';
import { IViewRange, ViewRangeTimeUpdate, TUpdateViewRangeTimeFunction } from '../types';
import LabeledList from './LabeledList';

interface IProps {
  trace: Trace;
  viewRange: IViewRange;
  updateNextViewRangeTime: (update: ViewRangeTimeUpdate) => void;
  updateViewRangeTime: TUpdateViewRangeTimeFunction;
  tabChange: (index: any) => void;
}

export default function TraceDetailHeader(props: IProps) {
  const { trace, viewRange, updateNextViewRangeTime, updateViewRangeTime, tabChange } = props;
  const HEADER_ITEMS = [
    {
      key: 'timestamp',
      label: '开始时间',
      renderer: (trace: Trace) => {
        const dateStr = formatDatetime(trace.startTime);
        const match = dateStr.match(/^(.+)(\.\d+)$/);
        return match ? (
          <span className='TracePageHeader--overviewItem--value'>
            {match[1]}
            <span className='TracePageHeader--overviewItem--valueDetail'>{match[2]}</span>
          </span>
        ) : (
          dateStr
        );
      },
    },
    {
      key: 'duration',
      label: '耗时',
      renderer: (trace: Trace) => formatDuration(trace.duration),
    },
    {
      key: 'Service',
      label: '服务数',
      renderer: (trace: Trace) => new Set(_values(trace.processes).map((p) => p.serviceName)).size,
    },
    {
      key: 'depth',
      label: '深度',
      renderer: (trace: Trace) => _get(_maxBy(trace.spans, 'depth'), 'depth', 0) + 1,
    },
    {
      key: 'span-count',
      label: '总共',
      renderer: (trace: Trace) => trace.spans.length,
    },
  ];
  const summaryItems = HEADER_ITEMS.map((item) => {
    const { renderer, ...rest } = item;
    return { ...rest, value: renderer(trace) };
  });

  return (
    <div className='tracing-detail-header'>
      <div className='title'>
        <LabeledList items={summaryItems} />
      </div>
      <Tabs
        defaultActiveKey='1'
        onChange={tabChange}
        items={[
          {
            label: `Span瀑布图`,
            key: '1',
          },
          {
            label: `统计分析`,
            key: '2',
          },
          {
            label: `自定义Log`,
            key: '3',
          },
        ]}
      />
    </div>
  );
}
