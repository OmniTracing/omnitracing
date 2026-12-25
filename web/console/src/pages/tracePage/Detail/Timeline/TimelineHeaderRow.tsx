// Copyright (c) 2017 Uber Technologies, Inc.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

import * as React from 'react';
import { Tooltip, Button } from 'antd';
import { PlusSquareOutlined, MinusSquareOutlined, DownOutlined, RightOutlined } from '@ant-design/icons';

import VerticalResizer from './VerticalResizer';
import TimelineViewingLayer from './TimelineViewingLayer';
import Ticks from './Ticks';
import TimelineRow from './TimelineRow';
import { TUpdateViewRangeTimeFunction, IViewRangeTime, ViewRangeTimeUpdate } from '../types';

const START_TIME_COLUMN_WIDTH = 0.1;

type TimelineHeaderRowProps = {
  contentHeight: number;
  duration: number;
  nameColumnWidth: number;
  numTicks: number;
  onCollapseAll: () => void;
  onCollapseOne: () => void;
  onColummWidthChange: (width: number) => void;
  onExpandAll: () => void;
  onExpandOne: () => void;
  updateNextViewRangeTime: (update: ViewRangeTimeUpdate) => void;
  updateViewRangeTime: TUpdateViewRangeTimeFunction;
  viewRangeTime: IViewRangeTime;
  traceType?: string;
  showStartTime?: boolean;
};

export default function TimelineHeaderRow(props: TimelineHeaderRowProps) {
  const {
    duration,
    nameColumnWidth,
    numTicks,
    onCollapseAll,
    onCollapseOne,
    onColummWidthChange,
    onExpandAll,
    onExpandOne,
    updateViewRangeTime,
    updateNextViewRangeTime,
    viewRangeTime,
    contentHeight,
    traceType,
    showStartTime,
  } = props;
  const [viewStart, viewEnd] = viewRangeTime.current;
  const startTimeColumnWidth = showStartTime ? START_TIME_COLUMN_WIDTH : 0;
  return (
    <TimelineRow className='TimelineHeaderRow'>
      <TimelineRow.Cell className='ub-flex' width={nameColumnWidth}>
        <h4 className='TimelineHeaderRow--title flex justify-between px-[11px]'>
          {traceType === 'frontend' ? '事件' : '服务名'}
          <div>
            <Tooltip title='展开 +1'>
              <Button size='small' type='text' icon={<DownOutlined />} onClick={onExpandOne} />
            </Tooltip>
            <Tooltip title='折叠 +1'>
              <Button size='small' type='text' icon={<RightOutlined />} onClick={onCollapseOne} />
            </Tooltip>
            <Tooltip title='展开全部'>
              <Button size='small' type='text' icon={<PlusSquareOutlined />} onClick={onExpandAll} />
            </Tooltip>
            <Tooltip title='折叠全部'>
              <Button size='small' type='text' icon={<MinusSquareOutlined />} onClick={onCollapseAll} />
            </Tooltip>
          </div>
        </h4>
      </TimelineRow.Cell>
      <TimelineRow.Cell className='ub-flex' width={startTimeColumnWidth} style={{ display: showStartTime ? undefined : 'none' }}>
        <h4 className='TimelineHeaderRow--title'>开始时间</h4>
      </TimelineRow.Cell>
      <TimelineRow.Cell width={1 - nameColumnWidth - startTimeColumnWidth}>
        <TimelineViewingLayer
          boundsInvalidator={nameColumnWidth}
          updateNextViewRangeTime={updateNextViewRangeTime}
          updateViewRangeTime={updateViewRangeTime}
          viewRangeTime={viewRangeTime}
        />
        <Ticks numTicks={numTicks} startTime={viewStart * duration} endTime={viewEnd * duration} showLabels />
      </TimelineRow.Cell>
      <VerticalResizer position={nameColumnWidth} onChange={onColummWidthChange} min={0.15} max={0.75} height={contentHeight} />
    </TimelineRow>
  );
}
