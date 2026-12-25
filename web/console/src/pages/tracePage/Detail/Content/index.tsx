import React, { useContext, useEffect, useState, useMemo, useRef } from 'react';
import { Space, Spin, Button, Tabs, Select, InputNumber, Checkbox, Tooltip, Radio } from 'antd';
import { LeftOutlined, DownOutlined, RightOutlined, CloseOutlined, SortAscendingOutlined, SortDescendingOutlined } from '@ant-design/icons';
import { useLocation } from 'react-router-dom';
import TraceDetailHeader from '../Header';
import Timeline, { useTraceTimeline } from '../Timeline';
import { ViewRangeTimeUpdate, IViewRange, TUpdateViewRangeTimeFunction } from '../types';
import { trackRange } from '../index.track';
import { Trace } from '../../type';
import ScrollManager from '../Timeline/ScrollManager';
import { scrollBy, scrollTo } from '../Timeline/scroll-page';
import SpanGraph from '../Header/SpanGraph';
import TraceStatistics from '../TraceStatistics';
import Log from '../Log';
import { ReloadOutlined } from '@ant-design/icons';
import SpanDetail from '../Timeline/SpanDetail';
import AccordianLogs from '../Timeline/SpanDetail/AccordianLogs';
import DetailState from '../Timeline/SpanDetail/DetailState';
import { Resizable } from 're-resizable';
import LogList from './LogList';
import LogItem from '@/pages/log/LogSearch/components/LogList/LogItem';
import QueryBuilder from '@/pages/log/LogSearch/components/QueryBuilder';
import { useFieldConfig } from '@/pages/log/LogSearch/hooks/useFieldConfig';
import type { LogEntry } from '@/pages/log/LogSearch/types';
import { CommonStateContext } from '@/App';
import { updateCurrentUrlWithParams } from '@/utils';
import TraceDrawer from '../../components/Drawer';
import classNames from 'classnames';
import styles from './index.module.less';
import IoPanel from './IoPanel';
import { getLogHistogram } from '@/services/log';

interface IProps {
  trace: Trace;
  onBack?: () => void;
  loading: boolean;
  refresh: () => void;
  traceType?: string;
  restoreLinkedTrace?: boolean;
}

const DEFAULT_VISIBLE_FIELDS = ['_time', 'service.name', 'severity', '_msg'];
const RESOURCE_LOG_VISIBLE_FIELDS = ['tags.url'];

type FrontendLogTab = 'custom_logs' | 'errors' | 'resource';

const FRONTEND_ERROR_SEVERITIES = [
  'ERROR',
  'PROMISE_ERROR',
  'AJAX_ERROR',
  'SCRIPT_ERROR',
  'IMAGE_ERROR',
  'CSS_ERROR',
  'MEDIA_ERROR',
  'WEBSOCKET_ERROR',
  'BLANK_SCREEN',
  'CUSTOM_ERROR',
];

const FRONTEND_LOG_FILTERS: Record<FrontendLogTab, string> = {
  custom_logs: 'tags.type:custom_event',
  errors: `severity:(${FRONTEND_ERROR_SEVERITIES.join(' OR ')})`,
  resource: 'tags.type:assets_speed',
};

const buildFrontendSessionLogQuery = (sessionId: string, tab: FrontendLogTab, userQuery = '') => {
  const filters = [`tags.session.id:${sessionId}`, FRONTEND_LOG_FILTERS[tab]];
  if (userQuery) filters.push(`(${userQuery})`);
  return filters.join(' AND ');
};

const isFrontendLogTab = (key: string): key is FrontendLogTab => key === 'custom_logs' || key === 'errors' || key === 'resource';

type FrontendSpanType = 'view' | 'action' | 'error' | 'api' | 'blank_screen' | 'custom_time' | 'custom_event';

const FRONTEND_SPAN_TYPE_OPTIONS: Array<{ label: string; value: FrontendSpanType }> = [
  { label: 'action', value: 'action' },
  { label: 'error', value: 'error' },
  { label: '接口请求', value: 'api' },
  { label: '白屏错误', value: 'blank_screen' },
  { label: '自定义测速', value: 'custom_time' },
  { label: '自定义事件', value: 'custom_event' },
];

const isFrontendErrorSpan = (span: Trace['spans'][number]): boolean => {
  const levelTag = span.tags.find((tag) => tag.key === 'tags.level');
  return !!levelTag && String(levelTag.value).toUpperCase() !== 'INFO';
};

const matchesFrontendSpanType = (span: Trace['spans'][number], selectedTypes: FrontendSpanType[]): boolean => {
  const getTag = (key: string) => span.tags.find((tag) => tag.key === key)?.value;
  const type = String(getTag('tags.type') ?? '').toLowerCase();
  const sessionType = String(getTag('tags.session_type') ?? '').toLowerCase();
  const level = String(getTag('tags.level') ?? '').toUpperCase();

  return selectedTypes.some((selectedType) => {
    if (selectedType === 'error') {
      return isFrontendErrorSpan(span);
    }
    if (selectedType === 'view' || selectedType === 'action') {
      return sessionType === selectedType || (!sessionType && type === selectedType);
    }
    if (selectedType === 'blank_screen') {
      return type === 'normal' && level === 'BLANK_SCREEN';
    }
    return type === selectedType;
  });
};

export default function TraceDetail(props: IProps) {
  const { trace, onBack, loading, refresh, traceType, restoreLinkedTrace } = props;
  const isFrontend = traceType === 'frontend';
  // LLM 判断不再依赖外部传入的 traceType，而是根据 trace 中是否存在 gen_ai 属性判断
  const isLlm = useMemo(() => {
    return !!trace?.spans?.some((span: any) => span?.tags?.some((t: any) => typeof t?.key === 'string' && t.key.startsWith('gen_ai.')));
  }, [trace]);
  const [collapseHeader, setCollapseHeader] = useState(false);
  const [activeTab, setActiveTab] = useState('1');
  const [viewRange, setViewRange] = useState<IViewRange>({
    time: {
      current: [0, 1],
    },
  });
  const [traceTimeLine, setTraceTimeLine] = useTraceTimeline();
  const [leftPanelWidth, setLeftPanelWidth] = useState<string | number>('60%');
  const [logPanelHeight, setLogPanelHeight] = useState<string | number>(200);
  const [logPanelVisible, setLogPanelVisible] = useState(true);
  const [apiTraceDrawerOpen, setApiTraceDrawerOpen] = useState(false);
  const [apiTraceId, setApiTraceId] = useState<string | null>(null);
  const { commonHeader } = useContext(CommonStateContext);

  // 使用 commonHeader 作为 filter，获取字段列表和字段值补全
  const { allFields, getFieldValuesAsync } = useFieldConfig({
    filter: commonHeader,
    active: true,
  });

  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');

  const handleTraceLogSearchChange = (value: string) => {
    setQuery(value);
  };

  const handleTraceLogSearch = () => {
    setDebouncedQuery(query.trim());
  };

  const handleTraceLogAddFilter = (field: string, value: string) => {
    let newFilter = '';
    if (field === '_msg') {
      newFilter = `${field}:*\`${value}\`*`;
    } else {
      newFilter = `${field}:${value.includes(' ') ? `"${value}"` : value}`;
    }
    const next = query ? `${query} AND ${newFilter}` : newFilter;
    setQuery(next);
    setDebouncedQuery(next.trim());
  };

  const handleFrontendLogAddFilter = (field: string, value: string) => {
    const newFilter = field === '_msg' ? `${field}:*\`${value}\`*` : `${field}:${value.includes(' ') ? `"${value}"` : value}`;
    const next = frontendLogQueryInput ? `${frontendLogQueryInput} AND ${newFilter}` : newFilter;
    setFrontendLogQueryInput(next);
    setFrontendLogSearchQuery(next.trim());
  };

  const [filterService, setFilterService] = useState<string>();
  const [minDuration, setMinDuration] = useState<number | null>(null);
  const [maxDuration, setMaxDuration] = useState<number | null>(null);
  const [filterSpanTypes, setFilterSpanTypes] = useState<FrontendSpanType[]>([]);
  const [filterStatus, setFilterStatus] = useState<string[]>([]);
  const [traceLogs, setTraceLogs] = useState<LogEntry[]>([]);
  const [spanLogsExpandedKeys, setSpanLogsExpandedKeys] = useState<Set<string>>(new Set());
  const [traceLogSortType, setTraceLogSortType] = useState(1); // 1: desc, 0: asc
  const [frontendLogQueryInput, setFrontendLogQueryInput] = useState('');
  const [frontendLogSearchQuery, setFrontendLogSearchQuery] = useState('');
  const [frontendLogSortType, setFrontendLogSortType] = useState(1);
  const [frontendLogCounts, setFrontendLogCounts] = useState<{ errors: number | null; resource: number | null }>({ errors: null, resource: null });
  const frontendLogCountRequestRef = useRef(0);
  const location = useLocation();
  const queryParams = new URLSearchParams(location.search);
  const spanIdFromUrl = queryParams.get('spanId');
  const lastTraceIDRef = useRef<string | null>(null);

  // 仅在 SessionDrawer 内部使用的 Content 首次挂载时，从 URL 恢复 linkedTraceId
  // restoreLinkedTrace 为 true 时才响应，避免内层 TraceDrawer 里的 Content 也读到同一个 URL 参数，形成递归打开的死循环
  useEffect(() => {
    if (!restoreLinkedTrace) return;
    const params = new URLSearchParams(window.location.search);
    const linkedTraceId = params.get('linkedTraceId');
    if (linkedTraceId) {
      setApiTraceId(linkedTraceId);
      setApiTraceDrawerOpen(true);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const serviceNames = useMemo(() => {
    if (!trace) return [];
    return trace.services;
  }, [trace]);

  const frontendLogQuery = useMemo(() => {
    if (!isFrontend || !trace?.traceID || !isFrontendLogTab(activeTab)) return '';
    return buildFrontendSessionLogQuery(trace.traceID, activeTab, frontendLogSearchQuery);
  }, [isFrontend, trace?.traceID, activeTab, frontendLogSearchQuery]);

  const headerTabItems = useMemo(
    () => [
      { label: 'Span瀑布图', key: '1' },
      ...(isFrontend
        ? [
            { label: '自定义日志', key: 'custom_logs' },
            { label: frontendLogCounts.errors === null ? 'Errors' : `Errors (${frontendLogCounts.errors})`, key: 'errors' },
            { label: frontendLogCounts.resource === null ? 'Resource' : `Resource (${frontendLogCounts.resource})`, key: 'resource' },
          ]
        : []),
      { label: '统计分析', key: '2' },
    ],
    [isFrontend, frontendLogCounts],
  );

  useEffect(() => {
    const requestId = ++frontendLogCountRequestRef.current;
    if (!isFrontend || !trace?.traceID) return;

    const start = Math.floor((trace.startTime - 60000) / 1000);
    const end = Math.floor((trace.endTime + 60000) / 1000);
    const step = Math.max(Math.ceil((end - start) / 1000 / 100), 1);
    const sessionId = trace.traceID;

    setFrontendLogCounts({ errors: null, resource: null });
    Promise.all([
      getLogHistogram({ query: buildFrontendSessionLogQuery(sessionId, 'errors', frontendLogSearchQuery), start, end, step, feType: 'frontend' }),
      getLogHistogram({ query: buildFrontendSessionLogQuery(sessionId, 'resource', frontendLogSearchQuery), start, end, step, feType: 'frontend' }),
    ]).then(([errorsResult, resourceResult]) => {
      if (frontendLogCountRequestRef.current !== requestId) return;
      setFrontendLogCounts({
        errors: errorsResult.success ? errorsResult.data.totalHits ?? 0 : 0,
        resource: resourceResult.success ? resourceResult.data.totalHits ?? 0 : 0,
      });
    });
  }, [isFrontend, trace?.traceID, trace?.startTime, trace?.endTime, frontendLogSearchQuery]);

  const filteredSpanIDs = useMemo(() => {
    if (!trace) return null;
    if (
      !filterService &&
      minDuration === null &&
      maxDuration === null &&
      (isFrontend || filterStatus.length === 0) &&
      (!isFrontend || filterSpanTypes.length === 0)
    ) {
      return null;
    }

    const ids = new Set<string>();
    trace.spans.forEach((span) => {
      let match = true;

      if (filterService && filterService !== span.process.serviceName) {
        match = false;
      }

      if (match) {
        if (minDuration !== null && span.duration < minDuration * 1000) {
          match = false;
        }
        if (match && maxDuration !== null && span.duration > maxDuration * 1000) {
          match = false;
        }
      }

      if (match && isFrontend && filterSpanTypes.length > 0 && !matchesFrontendSpanType(span, filterSpanTypes)) {
        match = false;
      }

      if (match && !isFrontend && filterStatus.length > 0) {
        let status = 'Ok';
        const errorTag = span.tags.find((t) => t.key === 'error');
        const isError = errorTag && (errorTag.value === true || errorTag.value === 'true');
        const statusCodeTag = span.tags.find((t) => t.key === 'otel.status_code');

        if (isError) {
          status = 'Error';
        } else if (statusCodeTag?.value === 'ERROR') {
          status = 'Error';
        }

        if (!filterStatus.includes(status)) {
          match = false;
        }
      }

      if (match) {
        ids.add(span.spanID);
      }
    });
    return ids;
  }, [trace, filterService, minDuration, maxDuration, filterSpanTypes, filterStatus, traceType]);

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
  const _scrollManagerRef = useRef<ScrollManager | null>(null);
  if (!_scrollManagerRef.current) {
    _scrollManagerRef.current = new ScrollManager(undefined, {
      scrollBy,
      scrollTo,
    });
  }
  const _scrollManager = _scrollManagerRef.current;

  const detailSubsectionToggle = (subSection: 'tags' | 'process' | 'logs' | 'warnings' | 'references', spanID: string) => {
    const old = traceTimeLine.detailStates.get(spanID);
    if (!old) {
      return;
    }
    let detailState;
    if (subSection === 'tags') {
      detailState = old.toggleTags();
    } else if (subSection === 'process') {
      detailState = old.toggleProcess();
    } else if (subSection === 'warnings') {
      detailState = old.toggleWarnings();
    } else if (subSection === 'references') {
      detailState = old.toggleReferences();
    } else {
      detailState = old.toggleLogs();
    }
    const detailStates = new Map(traceTimeLine.detailStates);
    detailStates.set(spanID, detailState);
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  };

  const detailSectionToggle = (spanID: string, section: string) => {
    const old = traceTimeLine.detailStates.get(spanID);
    if (!old) {
      return;
    }
    const detailState = old.toggleSection(section);
    const detailStates = new Map(traceTimeLine.detailStates);
    detailStates.set(spanID, detailState);
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  };

  const detailLogItemToggle = (spanID: string, logItem: any) => {
    const old = traceTimeLine.detailStates.get(spanID);
    if (!old) {
      return;
    }
    const detailState = old.toggleLogItem(logItem);
    const detailStates = new Map(traceTimeLine.detailStates);
    detailStates.set(spanID, detailState);
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  };

  const handleSpanClick = (spanID: string) => {
    const detailStates = new Map();
    detailStates.set(spanID, new DetailState());
    setTraceTimeLine({ ...traceTimeLine, detailStates });
  };

  const selectedSpanID = traceTimeLine.detailStates.keys().next().value;
  const selectedSpan = selectedSpanID ? trace?.spans.find((s) => s.spanID === selectedSpanID) : null;
  const selectedDetailState = selectedSpanID ? traceTimeLine.detailStates.get(selectedSpanID) : null;

  // 从 span 的 tags / attributes / logs 中按 key 或 event 提取字段值
  const getSpanTagValue = (span: any, key: string): string | undefined => {
    // 优先从 tags 直接取（详情面板中的分组展示即来自 tags）
    const tags = [...(span?.tags ?? []), ...(span?.process?.tags ?? [])];
    const tag = tags.find((t: any) => t.key === key);
    if (tag) return tag.value;
    // 兜底从 attributes.string 取
    const attr = span?.attributes?.string?.[key];
    if (attr !== undefined && attr !== null) return attr;
    return undefined;
  };

  // 从 span 的 logs 中按 event 名称提取某个字段值
  const getSpanLogValue = (logs: any[] | undefined, eventName: string, valueKey: string): string | undefined => {
    const log = logs?.find((l) => l.fields?.some((f: any) => f.key === 'event' && f.value === eventName));
    if (!log) return undefined;
    const field = log.fields.find((f: any) => f.key === valueKey);
    return field?.value;
  };

  // 输入：前端取 tags.param，LLM invoke_agent/execute_tool/chat 取对应事件，后端优先取 input.value（tags/attributes），否则取 RPC_SENT 事件的 message.detail
  const inputContent = useMemo(() => {
    if (isFrontend) return getSpanTagValue(selectedSpan, 'tags.param');
    if (isLlm) {
      const opName = getSpanTagValue(selectedSpan, 'gen_ai.operation.name');
      if (opName === 'invoke_agent') return getSpanLogValue(selectedSpan?.logs, 'gen_ai.invoke_agent.request', 'message.detail');
      if (opName === 'execute_tool') return getSpanLogValue(selectedSpan?.logs, 'gen_ai.tool.args', 'message.detail');
      if (opName === 'chat') return undefined; // chat 输入由 chatInputItems 分类展示
    }
    return getSpanTagValue(selectedSpan, 'input.value') ?? getSpanLogValue(selectedSpan?.logs, 'RPC_SENT', 'message.detail');
  }, [selectedSpan, traceType]);
  // 输出：前端取 tags.data，LLM invoke_agent/execute_tool/chat 取对应事件，后端优先取 output.value（tags/attributes），否则取 RPC_RECEIVED 事件的 message.detail
  const outputContent = useMemo(() => {
    if (isFrontend) return getSpanTagValue(selectedSpan, 'tags.data');
    if (isLlm) {
      const opName = getSpanTagValue(selectedSpan, 'gen_ai.operation.name');
      if (opName === 'invoke_agent') return getSpanLogValue(selectedSpan?.logs, 'gen_ai.invoke_agent.response', 'message.detail');
      if (opName === 'execute_tool') return getSpanLogValue(selectedSpan?.logs, 'gen_ai.tool.response', 'message.detail');
      if (opName === 'chat') return getSpanLogValue(selectedSpan?.logs, 'gen_ai.choice.message', 'message.detail');
    }
    return getSpanTagValue(selectedSpan, 'output.value') ?? getSpanLogValue(selectedSpan?.logs, 'RPC_RECEIVED', 'message.detail');
  }, [selectedSpan, traceType]);

  // LLM chat 类型：提取所有 gen_ai.*.message 事件（排除 gen_ai.choice.message）及 gen_ai.tool.* 工具事件，按事件名分类
  const chatInputItems = useMemo(() => {
    if (!isLlm || !selectedSpan) return undefined;
    const opName = getSpanTagValue(selectedSpan, 'gen_ai.operation.name');
    if (opName !== 'chat') return undefined;
    const logs = selectedSpan?.logs || [];
    const items: { label: string; detail: string; json?: boolean }[] = [];
    logs.forEach((log: any) => {
      const eventField = log.fields?.find((f: any) => f.key === 'event');
      if (!eventField) return;
      const eventName = String(eventField.value);

      // 1. 匹配 gen_ai.<type>.message 事件（如 system/user/assistant/tool），排除 choice
      const msgMatch = eventName.match(/^gen_ai\.(.+)\.message$/);
      if (msgMatch && msgMatch[1] !== 'choice') {
        const detailField = log.fields?.find((f: any) => f.key === 'message.detail');
        items.push({ label: msgMatch[1], detail: detailField?.value || '' });
        return;
      }

      // 2. 匹配工具事件 gen_ai.tools
      if (eventName === 'gen_ai.tools') {
        const detailField = log.fields?.find((f: any) => f.key === 'message.detail');
        items.push({ label: 'tools', detail: detailField?.value || '', json: true });
      }
    });
    return items.length > 0 ? items : undefined;
  }, [selectedSpan, traceType]);

  // LLM chat 类型：提取 Token 用量和模型名称
  const chatUsage = useMemo(() => {
    if (!isLlm || !selectedSpan) return undefined;
    const opName = getSpanTagValue(selectedSpan, 'gen_ai.operation.name');
    if (opName !== 'chat') return undefined;
    const inputTokens = getSpanTagValue(selectedSpan, 'gen_ai.usage.input_tokens');
    const outputTokens = getSpanTagValue(selectedSpan, 'gen_ai.usage.output_tokens');
    const model = getSpanTagValue(selectedSpan, 'gen_ai.response.model');
    if (!inputTokens && !outputTokens && !model) return undefined;
    return {
      inputTokens: inputTokens ? Number(inputTokens) : 0,
      outputTokens: outputTokens ? Number(outputTokens) : 0,
      model: model || undefined,
    };
  }, [selectedSpan, traceType]);

  // LLM chat 类型：输出结构化数据（输出消息 content、推理内容 reasoning_content、工具调用 tool_calls）
  const chatOutput = useMemo(() => {
    if (!isLlm || !selectedSpan) return undefined;
    const opName = getSpanTagValue(selectedSpan, 'gen_ai.operation.name');
    if (opName !== 'chat') return undefined;
    const detail = getSpanLogValue(selectedSpan?.logs, 'gen_ai.choice.message', 'message.detail');
    const toolCalls = getSpanLogValue(selectedSpan?.logs, 'gen_ai.tool_calls', 'message.detail');

    let content: string | undefined;
    let reasoningContent: string | undefined;
    let contentTokens: number | undefined;
    let reasoningTokens: number | undefined;

    if (detail) {
      try {
        const parsed = JSON.parse(detail);
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          if (typeof parsed.content === 'string') content = parsed.content;
          if (typeof parsed.reasoning_content === 'string' && parsed.reasoning_content) reasoningContent = parsed.reasoning_content;
          contentTokens = typeof parsed.completion_tokens === 'number' ? parsed.completion_tokens : undefined;
          reasoningTokens = typeof parsed.reasoning_tokens === 'number' ? parsed.reasoning_tokens : undefined;
          // 兜底：既无 content 也无 reasoning_content 时，整段作为 content
          if (content === undefined && reasoningContent === undefined) content = detail;
        } else {
          content = detail;
        }
      } catch {
        content = detail;
      }
    }

    return { content, reasoningContent, toolCalls, contentTokens, reasoningTokens };
  }, [selectedSpan, traceType]);

  // 前端 API 类型 span：检查是否有可跳转的 trace_id
  const apiSpanTraceId = useMemo(() => {
    if (!isFrontend || !selectedSpan) return undefined;
    const typeTag = selectedSpan.tags?.find((t: any) => t.key === 'tags.type');
    if (!typeTag || String(typeTag.value).toLowerCase() !== 'api') return undefined;
    return getSpanTagValue(selectedSpan, 'trace_id');
  }, [traceType, selectedSpan]);

  const handleApiTraceJump = () => {
    if (!apiSpanTraceId) return;
    updateCurrentUrlWithParams({ linkedTraceId: apiSpanTraceId }, false);
    setApiTraceId(apiSpanTraceId);
    setApiTraceDrawerOpen(true);
  };

  // 组件挂载或切换 trace 时重置时间范围与 detailStates，确保默认不残留上一条 trace 的状态
  useEffect(() => {
    setViewRange({ time: { current: [0, 1] } });
    setTraceTimeLine((prev) => ({
      ...prev,
      childrenHiddenIDs: new Set(),
      detailStates: new Map(),
    }));
  }, [trace?.traceID]);

  // 设置 trace 到 ScrollManager
  useEffect(() => {
    if (trace) {
      _scrollManager.setTrace(trace);
    }
  }, [trace]);

  // 当过滤条件变化时，滚动到第一个匹配的 span
  useEffect(() => {
    if (filteredSpanIDs && filteredSpanIDs.size > 0) {
      // 延迟执行，确保 accessors 已设置
      setTimeout(() => {
        _scrollManager.scrollToFirstVisibleSpan();
      }, 100);
    }
  }, [filteredSpanIDs]);

  useEffect(() => {
    if (trace && spanIdFromUrl && trace.traceID !== lastTraceIDRef.current) {
      lastTraceIDRef.current = trace.traceID;
      const parentIDs = new Set<string>();
      const spanMap = new Map(trace.spans.map((s) => [s.spanID, s]));
      let currentID = spanIdFromUrl;
      while (true) {
        const span = spanMap.get(currentID);
        if (!span) break;
        const parentRef = span.references?.find((ref) => ref.refType === 'CHILD_OF');
        if (!parentRef) break;
        parentIDs.add(parentRef.spanID);
        currentID = parentRef.spanID;
      }

      setTraceTimeLine((prev) => {
        const newHiddenIDs = new Set(prev.childrenHiddenIDs);
        parentIDs.forEach((id) => newHiddenIDs.delete(id));

        const detailStates = new Map();
        detailStates.set(spanIdFromUrl, new DetailState());

        return {
          ...prev,
          childrenHiddenIDs: newHiddenIDs,
          detailStates: detailStates,
        };
      });

      setTimeout(() => {
        _scrollManager.scrollToSpan(spanIdFromUrl);
      }, 500);
    }
  }, [trace, spanIdFromUrl]);

  return (
    <Spin spinning={loading} wrapperClassName='traceLoding'>
      <div className='ub-flex ub-items-center ub-space-between'>
        {onBack && <LeftOutlined onClick={() => onBack()} style={{ marginRight: 8 }} />}
        <div className='page-title' onClick={() => setCollapseHeader(!collapseHeader)} style={{ height: 32, lineHeight: '32px', margin: 0 }}>
          <Space>
            <Tooltip title={trace?.traceName}>
              <span className='traceName truncate inline-block max-w-[800px] align-middle'>{trace?.traceName}</span>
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
            activeTab={activeTab}
            tabItems={headerTabItems}
            tabChange={(val) => setActiveTab(val)}
          />
        )}
        {activeTab === '1' ? (
          <div style={{ display: 'flex', height: 'calc(100vh - 120px)', overflow: 'hidden' }}>
            <Resizable
              size={{ width: selectedSpan && selectedDetailState ? leftPanelWidth : '100%', height: '100%' }}
              onResizeStop={(e, direction, ref, d) => {
                setLeftPanelWidth(ref.style.width);
              }}
              enable={{ right: selectedSpan && selectedDetailState ? true : false }}
              minWidth={selectedSpan && selectedDetailState ? '50%' : '100%'}
              maxWidth={selectedSpan && selectedDetailState ? '95%' : '100%'}
              style={{ display: 'flex', flexDirection: 'column', borderRight: selectedSpan && selectedDetailState ? '1px solid #e8e8e8' : 'none' }}
              handleComponent={{
                right: <div className={classNames(styles.resizeHandle, styles.resizeHandleVertical)} />,
              }}
              handleStyles={{
                right: { right: 0, width: 10 },
              }}
            >
              <div className={classNames(styles.filter, selectedSpan && selectedDetailState && styles.filterWithDetail)}>
                <div className={styles.filterControls}>
                  {!isFrontend && (
                    <div className={styles.filterItem}>
                      <span className='mr-[5px]'>服务名</span>
                      <Select
                        size='middle'
                        style={{ minWidth: 200 }}
                        placeholder='选择服务名'
                        value={filterService}
                        onChange={setFilterService}
                        options={serviceNames}
                        fieldNames={{ label: 'name', value: 'name' }}
                        allowClear
                      ></Select>
                    </div>
                  )}
                  <div className={styles.filterItem}>
                    <span className='mr-[5px]'>耗时(ms)</span>
                    <InputNumber
                      size='small'
                      style={{ width: 80 }}
                      placeholder='请输入'
                      value={minDuration}
                      onChange={(val) => setMinDuration(val as number | null)}
                      min={0}
                    />
                    <span style={{ color: '#999', margin: '0 4px' }}>-</span>
                    <InputNumber
                      size='small'
                      style={{ width: 80 }}
                      placeholder='请输入'
                      value={maxDuration}
                      onChange={(val) => setMaxDuration(val as number | null)}
                      min={0}
                    />
                  </div>

                  {isFrontend && (
                    <div className={classNames(styles.filterItem, styles.spanTypeFilter)}>
                      <span className={styles.filterLabel}>span类型</span>
                      <Checkbox.Group
                        options={FRONTEND_SPAN_TYPE_OPTIONS}
                        value={filterSpanTypes}
                        onChange={(checkedValues) => setFilterSpanTypes(checkedValues as FrontendSpanType[])}
                      />
                    </div>
                  )}

                  {!isFrontend && (
                    <div className={styles.filterItem}>
                      <span className='mr-[5px]'>调用状态</span>
                      <Checkbox.Group
                        options={['Error']}
                        value={filterStatus}
                        onChange={(checkedValues) => setFilterStatus(checkedValues as string[])}
                      />
                    </div>
                  )}
                </div>
                <Button
                  className={styles.logToggle}
                  size='small'
                  icon={logPanelVisible ? <DownOutlined /> : <RightOutlined />}
                  onClick={() => setLogPanelVisible((v) => !v)}
                >
                  {logPanelVisible ? '隐藏日志' : '显示日志'}
                </Button>
              </div>
              <div style={{ flex: 1, overflow: 'hidden', display: 'flex', flexDirection: 'column' }}>
                {trace && (
                  <Timeline
                    trace={trace}
                    viewRange={viewRange}
                    updateViewRangeTime={updateViewRangeTime}
                    updateNextViewRangeTime={updateNextViewRangeTime}
                    registerAccessors={_scrollManager.setAccessors}
                    scrollToFirstVisibleSpan={_scrollManager.scrollToFirstVisibleSpan}
                    onSpanClick={handleSpanClick}
                    findMatchesIDs={filteredSpanIDs}
                    traceType={traceType}
                    onViewTrace={(traceId) => {
                      updateCurrentUrlWithParams({ linkedTraceId: traceId }, false);
                      setApiTraceId(traceId);
                      setApiTraceDrawerOpen(true);
                    }}
                  />
                )}
              </div>
              <Resizable
                size={{ width: '100%', height: logPanelVisible ? logPanelHeight : 0 }}
                onResizeStop={(e, direction, ref, d) => {
                  setLogPanelHeight(ref.style.height);
                }}
                enable={{ top: logPanelVisible }}
                minHeight={logPanelVisible ? 50 : 0}
                maxHeight={'70%'}
                style={{ borderTop: logPanelVisible ? '1px solid #e8e8e8' : 'none', overflow: 'hidden', zIndex: 10 }}
                handleComponent={{
                  top: <div className={classNames(styles.resizeHandle, styles.resizeHandleHorizontal)} />,
                }}
                handleStyles={{
                  top: { top: 0, height: 10 },
                }}
              >
                <div style={{ height: '100%', background: '#fff', display: 'flex', flexDirection: 'column' }}>
                  <Tabs
                    className={styles.logTab}
                    defaultActiveKey='trace_logs'
                    tabBarStyle={{ marginBottom: 0 }}
                    size='small'
                    style={{ height: '100%' }}
                    tabBarExtraContent={
                      <Space style={{ marginRight: 8 }}>
                        <div style={{ minWidth: 400 }}>
                          <QueryBuilder
                            query={query}
                            onQueryChange={handleTraceLogSearchChange}
                            onSearch={handleTraceLogSearch}
                            placeholder='搜索日志内容'
                            allFields={allFields}
                            getFieldValuesAsync={getFieldValuesAsync}
                          />
                        </div>
                        <Radio.Group value={traceLogSortType} onChange={(e) => setTraceLogSortType(e.target.value)} buttonStyle='solid'>
                          <Radio.Button value={1}>
                            <SortDescendingOutlined /> 倒序
                          </Radio.Button>
                          <Radio.Button value={0}>
                            <SortAscendingOutlined /> 升序
                          </Radio.Button>
                        </Radio.Group>
                      </Space>
                    }
                  >
                    <Tabs.TabPane tab='Trace日志' key='trace_logs' style={{ height: '100%' }}>
                      <div style={{ height: '100%', overflowY: 'auto', padding: '10px 0' }}>
                        <LogList
                          traceID={isFrontend ? undefined : trace?.traceID}
                          query={
                            isFrontend
                              ? debouncedQuery
                                ? `tags.session.id:${trace?.traceID} AND ${debouncedQuery}`
                                : `tags.session.id:${trace?.traceID}`
                              : debouncedQuery
                              ? `trace_id:${trace?.traceID} AND ${debouncedQuery}`
                              : `trace_id:${trace?.traceID}`
                          }
                          traceStartTime={trace?.startTime - 60000}
                          traceEndTime={trace?.endTime + 60000}
                          showFieldControl
                          onLogsChange={setTraceLogs}
                          sortType={traceLogSortType}
                          onSortChange={setTraceLogSortType}
                          onAddFilter={handleTraceLogAddFilter}
                        />
                      </div>
                    </Tabs.TabPane>
                    <Tabs.TabPane tab='Span日志' key='span_logs' style={{ height: '100%' }}>
                      <div style={{ height: '100%', overflowY: 'auto', padding: '10px 0' }}>
                        {selectedSpanID ? (
                          <div>
                            {traceLogs.length > 0 ? (
                              <div>
                                {traceLogs
                                  .filter((log) => log.span_id === selectedSpanID)
                                  .map((log, index) => {
                                    const logKey = `${log.idx ?? ''}-${log._time ?? ''}`;
                                    const isExpanded = spanLogsExpandedKeys.has(logKey);
                                    return (
                                      <LogItem
                                        key={isExpanded ? `${logKey}-expanded` : logKey}
                                        log={log}
                                        index={index}
                                        selectedFields={DEFAULT_VISIBLE_FIELDS}
                                        keywords={[]}
                                        keywordMap={{}}
                                        expanded={isExpanded}
                                        showTraceTag={false}
                                        onExpandChange={(expanded) => {
                                          setSpanLogsExpandedKeys((prev) => {
                                            const next = new Set(prev);
                                            if (expanded) {
                                              next.add(logKey);
                                            } else {
                                              next.delete(logKey);
                                            }
                                            return next;
                                          });
                                        }}
                                        onViewContext={() => {}}
                                        onViewTrace={() => {}}
                                      />
                                    );
                                  })}
                                {traceLogs.filter((log) => log.span_id === selectedSpanID).length === 0 && (
                                  <div style={{ padding: 20, color: '#999', textAlign: 'center' }}>该Span暂无日志</div>
                                )}
                              </div>
                            ) : (
                              <div style={{ padding: 20, color: '#999', textAlign: 'center' }}>暂无日志</div>
                            )}
                          </div>
                        ) : (
                          <div style={{ padding: 20, color: '#999', textAlign: 'center' }}>请选择一个Span查看日志</div>
                        )}
                      </div>
                    </Tabs.TabPane>
                  </Tabs>
                </div>
              </Resizable>
            </Resizable>
            {selectedSpan && selectedDetailState && (
              <div style={{ flex: 1, overflow: 'hidden', background: '#fff' }}>
                <div style={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
                  <Tabs
                    defaultActiveKey={isFrontend ? '2' : '1'}
                    style={{ flex: 1, display: 'flex', flexDirection: 'column', height: '100%', marginTop: '-10px' }}
                    tabBarStyle={{ paddingLeft: 10 }}
                    className={styles.detailTab}
                    tabBarExtraContent={{
                      right: (
                        <Button
                          type='text'
                          size='small'
                          icon={<CloseOutlined />}
                          onClick={() => {
                            setTraceTimeLine((prev) => ({
                              ...prev,
                              detailStates: new Map(),
                            }));
                          }}
                          style={{ marginRight: 8 }}
                        />
                      ),
                    }}
                  >
                    <Tabs.TabPane tab='输入/输出' key='1' style={{ height: '100%' }}>
                      <IoPanel
                        selectedSpan={selectedSpan}
                        inputContent={inputContent}
                        outputContent={outputContent}
                        chatInputItems={chatInputItems}
                        chatUsage={chatUsage}
                        chatOutput={chatOutput}
                        isLlm={isLlm}
                        apiSpanTraceId={apiSpanTraceId}
                        onApiTraceJump={handleApiTraceJump}
                      />
                    </Tabs.TabPane>
                    <Tabs.TabPane tab='详情' key='2' style={{ height: '100%', overflowY: 'auto', padding: '0 10px 10px' }}>
                      <SpanDetail
                        detailState={selectedDetailState}
                        span={selectedSpan}
                        tagsToggle={(id) => detailSubsectionToggle('tags', id)}
                        processToggle={(id) => detailSubsectionToggle('process', id)}
                        logsToggle={(id) => detailSubsectionToggle('logs', id)}
                        warningsToggle={(id) => detailSubsectionToggle('warnings', id)}
                        referencesToggle={(id) => detailSubsectionToggle('references', id)}
                        logItemToggle={detailLogItemToggle}
                        sectionToggle={(section) => detailSectionToggle(selectedSpan.spanID, section)}
                        traceStartTime={trace.startTime}
                        linksGetter={() => []}
                        focusSpan={() => {}}
                        showLogs={false}
                        onViewTrace={(traceId) => {
                          updateCurrentUrlWithParams({ linkedTraceId: traceId }, false);
                          setApiTraceId(traceId);
                          setApiTraceDrawerOpen(true);
                        }}
                      />
                    </Tabs.TabPane>
                    <Tabs.TabPane tab='事件' key='3' style={{ height: '100%', overflowY: 'auto', padding: '0 10px 10px' }}>
                      {selectedSpan.logs && selectedSpan.logs.length > 0 ? (
                        <AccordianLogs
                          linksGetter={() => []}
                          logs={selectedSpan.logs}
                          isOpen={true}
                          openedItems={selectedDetailState.logs.openedItems}
                          onToggle={() => {}}
                          onItemToggle={(logItem) => detailLogItemToggle(selectedSpan.spanID, logItem)}
                          timestamp={trace.startTime}
                          interactive={true}
                        />
                      ) : (
                        <div style={{ padding: 20, color: '#999', textAlign: 'center' }}>No events</div>
                      )}
                    </Tabs.TabPane>
                  </Tabs>
                </div>
              </div>
            )}
          </div>
        ) : isFrontend && isFrontendLogTab(activeTab) ? (
          <div style={{ height: 'calc(100vh - 120px)', display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
            <div style={{ padding: '8px 16px', borderBottom: '1px solid #e8e8e8', display: 'flex', justifyContent: 'flex-end' }}>
              <Space>
                <div style={{ minWidth: 400 }}>
                  <QueryBuilder
                    query={frontendLogQueryInput}
                    onQueryChange={setFrontendLogQueryInput}
                    onSearch={() => setFrontendLogSearchQuery(frontendLogQueryInput.trim())}
                    placeholder='搜索日志内容'
                    allFields={allFields}
                    getFieldValuesAsync={getFieldValuesAsync}
                  />
                </div>
                <Radio.Group value={frontendLogSortType} onChange={(e) => setFrontendLogSortType(e.target.value)} buttonStyle='solid'>
                  <Radio.Button value={1}>
                    <SortDescendingOutlined /> 倒序
                  </Radio.Button>
                  <Radio.Button value={0}>
                    <SortAscendingOutlined /> 升序
                  </Radio.Button>
                </Radio.Group>
              </Space>
            </div>
            <div style={{ flex: 1, minHeight: 0, padding: '10px 0' }}>
              <LogList
                query={frontendLogQuery}
                traceStartTime={trace?.startTime - 60000}
                traceEndTime={trace?.endTime + 60000}
                showFieldControl
                sortType={frontendLogSortType}
                onSortChange={setFrontendLogSortType}
                onAddFilter={handleFrontendLogAddFilter}
                feType='frontend'
                additionalVisibleFields={activeTab === 'resource' ? RESOURCE_LOG_VISIBLE_FIELDS : undefined}
              />
            </div>
          </div>
        ) : activeTab === '2' ? (
          <>{trace && <TraceStatistics trace={trace} uiFindVertexKeys={new Set()} uiFind={undefined} />}</>
        ) : activeTab === '3' ? (
          <>{trace && <Log trace={trace} />}</>
        ) : (
          <></>
        )}
      </div>
      {apiTraceId && (
        <TraceDrawer
          open={apiTraceDrawerOpen}
          traceId={apiTraceId}
          onClose={() => {
            updateCurrentUrlWithParams({ linkedTraceId: null }, false);
            setApiTraceDrawerOpen(false);
            setApiTraceId(null);
          }}
        />
      )}
    </Spin>
  );
}
