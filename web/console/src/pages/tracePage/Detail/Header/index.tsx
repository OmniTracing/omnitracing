import React from 'react';

import _get from 'lodash/get';
import _maxBy from 'lodash/maxBy';
import _values from 'lodash/values';
import { Tabs } from 'antd';
import type { TabsProps } from 'antd';
import { formatDatetime, formatDuration } from '../../utils/date';
import { Trace } from '../../type';
import { IViewRange, ViewRangeTimeUpdate, TUpdateViewRangeTimeFunction } from '../types';
import LabeledList from './LabeledList';

const getSpanTagValue = (span: any, key: string): string | undefined => {
  const tags = [...(span?.tags ?? []), ...(span?.process?.tags ?? [])];
  const tag = tags.find((t: any) => t.key === key);
  if (tag) return tag.value;
  const attr = span?.attributes?.string?.[key];
  if (attr !== undefined && attr !== null) return attr;
  return undefined;
};

const computeLlmStats = (trace?: Trace) => {
  const stats = { callCount: 0, inputTokens: 0, outputTokens: 0, totalTokens: 0 };
  if (!trace?.spans) return stats;
  const toNum = (v: string | undefined) => {
    if (v === undefined || v === null || v === '') return 0;
    const n = Number(v);
    return Number.isFinite(n) ? n : 0;
  };
  trace.spans.forEach((span: any) => {
    const kind = getSpanTagValue(span, 'gen_ai.span.kind');
    if (!kind || String(kind).toUpperCase() !== 'LLM') return;
    stats.callCount += 1;
    stats.inputTokens += toNum(getSpanTagValue(span, 'gen_ai.usage.input_tokens'));
    stats.outputTokens += toNum(getSpanTagValue(span, 'gen_ai.usage.output_tokens'));
    stats.totalTokens += toNum(getSpanTagValue(span, 'gen_ai.usage.total_tokens'));
  });
  return stats;
};

interface IProps {
  trace: Trace;
  viewRange: IViewRange;
  updateNextViewRangeTime: (update: ViewRangeTimeUpdate) => void;
  updateViewRangeTime: TUpdateViewRangeTimeFunction;
  activeTab: string;
  tabItems?: TabsProps['items'];
  tabChange: (index: any) => void;
}

export default function TraceDetailHeader(props: IProps) {
  const { trace, viewRange, updateNextViewRangeTime, updateViewRangeTime, activeTab, tabItems, tabChange } = props;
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
  const llm = computeLlmStats(trace);
  const LLM_ITEMS = [
    {
      key: 'llm-call-count',
      label: 'LLM调用次数',
      renderer: () => llm.callCount,
    },
    {
      key: 'llm-input-tokens',
      label: '输入Tokens',
      renderer: () => llm.inputTokens,
    },
    {
      key: 'llm-output-tokens',
      label: '输出Tokens',
      renderer: () => llm.outputTokens,
    },
    {
      key: 'llm-total-tokens',
      label: '总Tokens',
      renderer: () => llm.totalTokens,
    },
  ];
  const summaryItems = [...HEADER_ITEMS, ...(llm.totalTokens > 0 ? LLM_ITEMS : [])].map((item) => {
    const { renderer, ...rest } = item;
    return { ...rest, value: renderer(trace) };
  });

  return (
    <div className='tracing-detail-header'>
      <div className='title'>
        <LabeledList items={summaryItems} />
      </div>
      <Tabs
        activeKey={activeTab}
        onChange={tabChange}
        items={
          tabItems ?? [
            {
              label: `Span瀑布图`,
              key: '1',
            },
            {
              label: `统计分析`,
              key: '2',
            },
          ]
        }
      />
    </div>
  );
}
