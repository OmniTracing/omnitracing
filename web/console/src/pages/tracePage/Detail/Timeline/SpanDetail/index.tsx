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

import React, { useState } from 'react';
import { Divider, Input, Tooltip, Button } from 'antd';
import AccordianKeyValues from './AccordianKeyValues';
import AccordianLogs from './AccordianLogs';
import DetailState from './DetailState';
import { formatDuration, formatDatetime } from '../../../utils/date';
import LabeledList from '../../Header/LabeledList';
import { TNil } from '../../../type';
import { KeyValuePair, Link, Log, TraceSpan } from '../../../type';
import './index.css';
import { SearchOutlined } from '@ant-design/icons';

const { Search } = Input;

type SpanDetailProps = {
  detailState: DetailState;
  linksGetter: ((links: KeyValuePair[], index: number) => Link[]) | TNil;
  logItemToggle: (spanID: string, log: Log) => void;
  logsToggle: (spanID: string) => void;
  processToggle: (spanID: string) => void;
  span: TraceSpan;
  tagsToggle: (spanID: string) => void;
  traceStartTime: number;
  warningsToggle: (spanID: string) => void;
  referencesToggle: (spanID: string) => void;
  focusSpan: (uiFind: string) => void;
  showLogs?: boolean;
  sectionToggle?: (section: string) => void;
  onViewTrace?: (traceId: string) => void;
};

export default function SpanDetail(props: SpanDetailProps) {
  const {
    detailState,
    linksGetter,
    logItemToggle,
    logsToggle,
    processToggle,
    span,
    tagsToggle,
    traceStartTime,
    warningsToggle,
    referencesToggle,
    focusSpan,
    showLogs = true,
    sectionToggle,
    onViewTrace,
  } = props;
  const { logs: logsState, collapsedSections } = detailState;
  const { relativeStartTime, spanID, tags, operationName, duration, startTime } = span;
  const [filterText, setFilterText] = useState('');

  // Merge tags
  const allTagsMap = new Map<string, any>();
  if (span.process && span.process.tags) {
    span.process.tags.forEach((t) => allTagsMap.set(t.key, t.value));
  }
  if (tags) {
    tags.forEach((t) => allTagsMap.set(t.key, t.value));
  }

  // 前端 span 是否携带可跳转的后端 trace（有 trace_id 且 trace.sampled === true）
  const rawForeignTraceId = allTagsMap.get('trace_id');
  const foreignTraceSampled = allTagsMap.get('trace.sampled') === true || allTagsMap.get('trace.sampled') === 'true';
  const hasForeignTrace = !!(rawForeignTraceId && foreignTraceSampled);

  // Core Group
  const coreItems: KeyValuePair[] = [];

  // Helper to add item if exists and remove from map
  const addAndRemove = (key: string, label: string) => {
    if (allTagsMap.has(key)) {
      coreItems.push({ key: label, value: allTagsMap.get(key) });
      allTagsMap.delete(key);
    }
  };

  // Explicit Core fields
  if (span.process && span.process.serviceName) {
    coreItems.push({ key: 'Service name', value: span.process.serviceName });
  }

  addAndRemove('service.namespace', 'Service namespace');
  addAndRemove('service.instance.id', 'Service instance id');

  // Span kind
  let kind = allTagsMap.get('span.kind');
  if (!kind && (span as any).kind) kind = (span as any).kind; // fallback
  if (kind) {
    coreItems.push({ key: 'Span kind', value: kind });
    allTagsMap.delete('span.kind');
  }

  coreItems.push({ key: 'Span name', value: operationName });
  coreItems.push({ key: 'Duration', value: formatDuration(duration) });

  addAndRemove('error', 'Error');

  coreItems.push({ key: 'Start time', value: formatDatetime(startTime) });
  coreItems.push({ key: 'End time', value: formatDatetime(startTime + duration) });

  addAndRemove('internal.span.format', 'Internal span format');

  // Sample Group
  const sampleItems: KeyValuePair[] = [];
  const sampleKeys = ['service.force_sample', 'retroactive.sampled.policy'];
  sampleKeys.forEach((key) => {
    if (allTagsMap.has(key)) {
      sampleItems.push({ key, value: allTagsMap.get(key) });
      allTagsMap.delete(key);
    }
  });

  // Other Groups
  const groups: Record<string, KeyValuePair[]> = {};
  allTagsMap.forEach((value, key) => {
    const parts = key.split('.');
    let groupName = 'Tags';
    if (parts.length > 1) {
      groupName = parts[0];
      // Capitalize
      groupName = groupName.charAt(0).toUpperCase() + groupName.slice(1);
    }
    if (!groups[groupName]) {
      groups[groupName] = [];
    }
    groups[groupName].push({ key, value });
  });

  const filterGroup = (name: string) => {
    return name.toLowerCase().indexOf(filterText.toLowerCase()) !== -1;
  };

  return (
    <div>
      <div>
        <Tooltip title={operationName} mouseEnterDelay={0.3}>
          <h2
            className='ub-flex-auto ub-m0'
            style={{
              wordBreak: 'break-all',
              overflow: 'hidden',
              textOverflow: 'ellipsis',
              display: '-webkit-box',
              WebkitLineClamp: 2,
              WebkitBoxOrient: 'vertical',
              flex: 1,
              minWidth: 0,
            }}
          >
            {operationName}
          </h2>
        </Tooltip>
        {hasForeignTrace && (
          <Button
            type='link'
            style={{ padding: 0 }}
            onClick={(e) => {
              e.stopPropagation();
              onViewTrace?.(rawForeignTraceId);
            }}
          >
            关联Trace: {rawForeignTraceId}
          </Button>
        )}
      </div>
      <Divider className='SpanDetail--divider ub-my1' />
      <div className='ub-mb1'>
        <Input
          placeholder='Search attributes'
          prefix={<SearchOutlined />}
          value={filterText}
          onChange={(e) => setFilterText(e.target.value)}
          allowClear
        />
      </div>
      <div>
        {filterGroup('Core') && (
          <AccordianKeyValues
            label='Core'
            data={coreItems}
            isOpen={!collapsedSections.has('Core')}
            onToggle={() => sectionToggle?.('Core')}
            linksGetter={linksGetter}
          />
        )}

        {sampleItems.length > 0 && filterGroup('Sample') && (
          <AccordianKeyValues
            label='Sample'
            data={sampleItems}
            isOpen={!collapsedSections.has('Sample')}
            onToggle={() => sectionToggle?.('Sample')}
            linksGetter={linksGetter}
          />
        )}

        {Object.keys(groups)
          .sort()
          .filter(filterGroup)
          .map((groupName) => (
            <AccordianKeyValues
              key={groupName}
              label={groupName}
              data={groups[groupName]}
              isOpen={!collapsedSections.has(groupName)}
              onToggle={() => sectionToggle?.(groupName)}
              linksGetter={linksGetter}
            />
          ))}

        {showLogs && span.logs && span.logs.length > 0 && filterGroup('Logs') && (
          <AccordianLogs
            linksGetter={linksGetter}
            logs={span.logs}
            isOpen={logsState.isOpen}
            openedItems={logsState.openedItems}
            onToggle={() => logsToggle(spanID)}
            onItemToggle={(logItem) => logItemToggle(spanID, logItem)}
            timestamp={traceStartTime}
          />
        )}

        <small className='SpanDetail--debugInfo'>
          <span className='SpanDetail--debugLabel' data-label='SpanID:' /> {spanID}
          {/* <CopyIcon copyText={deepLinkCopyText} icon='link' placement='topRight' tooltipTitle='Copy deep link to this span' /> */}
        </small>
      </div>
    </div>
  );
}
