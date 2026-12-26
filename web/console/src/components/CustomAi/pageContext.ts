import type { DetectedPageContext, StarterSuggestion } from './types';

const TOOL_LABELS: Record<string, string> = {
  load_skill: '加载 SRE 排障技能',
  load_skill_resource: '读取语义指标元数据目录',
  investigate_incident: '故障单全景快速定界',
  inspect_service_overview: '服务黄金指标与依赖巡检',
  get_incident_detail: '获取故障单元数据详情',
  list_available_metrics: '发现可用指标与维度定义',
  query_metric_series: '查询时序指标统计与趋势',
  query_trace_list: '检索分布式调用链列表',
  get_trace_detail_summary: '分析链路关键路径与 N+1 瓶颈',
  get_trace_data: '拉取调用链原始 Span 明细',
  query_logs: '检索关联异常日志与堆栈',
  query_service_topology: '分析上下游拓扑爆炸半径',
  query_frontend_overview: '前端 RUM 全景体验巡检',
  query_frontend_error_breakdown: '前端 JS/资源错误分布拆解',
  query_api_group_stats: '前端视角 API 分组统计',
  summarize_frontend_session: '还原用户会话行为与异常时间线',
  query_frontend_session_detail: '查询用户会话原始埋点明细',
};

export function describeToolCall(toolName: string, argsText: string): { label: string; summary: string } {
  const baseLabel = TOOL_LABELS[toolName] ?? toolName;
  const parsed = parseFlatObject(argsText);
  const hint =
    parsed.name ||
    parsed.path ||
    parsed.incidentId ||
    formatMetricHint(parsed.serviceName, parsed.metricName, parsed.metricGroupKey) ||
    parsed.traceId ||
    parsed.serviceName ||
    '';
  return {
    label: baseLabel,
    summary: hint ? `${baseLabel} · ${hint}` : baseLabel,
  };
}

function formatMetricHint(service?: string, metric?: string, group?: string): string {
  if (service && metric) {
    return `${service} / ${metric}`;
  }
  if (group && metric) {
    return `${group}.${metric}`;
  }
  return '';
}

function parseFlatObject(raw: string): Record<string, string> {
  if (!raw || !raw.trim()) {
    return {};
  }
  try {
    const parsed: unknown = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
      return {};
    }
    const out: Record<string, string> = {};
    for (const [k, v] of Object.entries(parsed)) {
      if (typeof v === 'string' && v.trim()) {
        out[k] = v.trim();
      }
    }
    return out;
  } catch (err) {
    void err;
    return {};
  }
}

export function detectConsolePageContext(pathname: string, search: string): DetectedPageContext | null {
  const params = new URLSearchParams(search);
  const primary = detectEntityPageContext(pathname, params);
  if (primary) {
    return primary;
  }
  return detectExplorerPageContext(pathname, params);
}

function detectEntityPageContext(pathname: string, params: URLSearchParams): DetectedPageContext | null {
  const incidentId = firstNonEmpty(params.get('incidentId'), params.get('incidentid'));
  if (incidentId || pathname.startsWith('/incident')) {
    return buildIncidentContext(pathname, incidentId);
  }

  const traceId = firstNonEmpty(params.get('id'), params.get('traceId'), params.get('linkedTraceId'));
  if (pathname.startsWith('/trace') || traceId) {
    return buildTraceContext(pathname, traceId);
  }

  const serviceName = firstNonEmpty(params.get('service'), params.get('serviceName'), params.get('app'));
  const namespace = firstNonEmpty(params.get('namespace'), params.get('env')) || 'prod';
  if (serviceName || pathname.startsWith('/apm') || pathname.startsWith('/appList')) {
    return buildServiceContext(pathname, serviceName, namespace);
  }
  return null;
}

function detectExplorerPageContext(pathname: string, params: URLSearchParams): DetectedPageContext | null {
  const serviceName = firstNonEmpty(params.get('service'), params.get('serviceName'), params.get('app'));
  if (pathname.startsWith('/frontend-monitor')) {
    return {
      signature: `fe:${pathname}:${serviceName}`,
      kind: 'frontend',
      label: serviceName ? `前端应用: ${serviceName}` : '前端监控视图',
      detail: 'RUM 体验与错误监控',
      payload: compactPayload({ route: pathname, serviceName }),
    };
  }
  if (pathname.startsWith('/log')) {
    return {
      signature: `log:${pathname}`,
      kind: 'logs',
      label: '日志检索视图',
      detail: 'VictoriaLogs 日志分析',
      payload: { route: pathname },
    };
  }
  if (pathname.startsWith('/metric') || pathname.startsWith('/indicator')) {
    return {
      signature: `metric:${pathname}`,
      kind: 'metrics',
      label: '指标与元数据视图',
      detail: '语义指标元数据中心',
      payload: { route: pathname },
    };
  }
  return null;
}

function buildIncidentContext(pathname: string, incidentId: string): DetectedPageContext {
  return {
    signature: `incident:${pathname}:${incidentId}`,
    kind: 'incident',
    label: incidentId ? `故障单: ${incidentId}` : '故障管理中心',
    detail: incidentId ? '已关联当前故障上下文' : '线上故障列表',
    payload: compactPayload({ route: pathname, incidentId }),
  };
}

function buildTraceContext(pathname: string, traceId: string): DetectedPageContext {
  const shortId = traceId.length > 12 ? `${traceId.slice(0, 10)}…` : traceId;
  return {
    signature: `trace:${pathname}:${traceId}`,
    kind: 'trace',
    label: traceId ? `调用链: ${shortId}` : '调用链追踪视图',
    detail: traceId,
    payload: compactPayload({ route: pathname, traceId }),
  };
}

function buildServiceContext(pathname: string, serviceName: string, namespace: string): DetectedPageContext {
  return {
    signature: `svc:${pathname}:${serviceName}:${namespace}`,
    kind: 'service',
    label: serviceName ? `服务: ${serviceName}` : 'APM 服务监控',
    detail: namespace ? `环境: ${namespace}` : '',
    payload: compactPayload({ route: pathname, serviceName, namespace }),
  };
}

function firstNonEmpty(...vals: Array<string | null | undefined>): string {
  for (const v of vals) {
    if (v && v.trim()) {
      return v.trim();
    }
  }
  return '';
}

function compactPayload(entries: Record<string, string | undefined>): Record<string, string> {
  const out: Record<string, string> = {};
  for (const [k, v] of Object.entries(entries)) {
    if (v && v.trim()) {
      out[k] = v.trim();
    }
  }
  return out;
}

export function getStarterSuggestions(ctx: DetectedPageContext | null): StarterSuggestion[] {
  if (ctx?.kind === 'incident' && ctx.payload.incidentId) {
    return buildIncidentSuggestions(ctx.payload.incidentId);
  }
  if (ctx?.kind === 'trace' && ctx.payload.traceId) {
    return buildTraceSuggestions(ctx.payload.traceId);
  }
  if (ctx?.kind === 'service' && ctx.payload.serviceName) {
    return buildServiceSuggestions(ctx.payload.serviceName, ctx.payload.namespace || 'prod');
  }
  return DEFAULT_SUGGESTIONS;
}

function buildIncidentSuggestions(incidentId: string): StarterSuggestion[] {
  return [
    {
      title: `定位故障 ${incidentId} 根因`,
      description: '联动异常日志、关键指标与下游拓扑生成根因报告',
      prompt: `请对故障单 ${incidentId} 进行全景定界与根因分析，给出关键证据链与止损建议。`,
    },
    {
      title: '评估上下游爆炸半径',
      description: '分析该故障波及的入口服务与公共下游依赖',
      prompt: `请结合服务拓扑与错误链路，评估故障单 ${incidentId} 的上下游影响范围。`,
    },
    {
      title: '核查关键黄金指标拐点',
      description: '对比故障前后 QPS、错误率与 P99 延迟变化',
      prompt: `请查询故障单 ${incidentId} 关联服务在故障前后的 HTTP/RPC 错误率、QPS 与 P99 耗时趋势。`,
    },
  ];
}

function buildTraceSuggestions(traceId: string): StarterSuggestion[] {
  return [
    {
      title: '解读当前调用链瓶颈与异常',
      description: '检测慢 Span、报错根源与 N+1 循环调用',
      prompt: `请分析调用链 ${traceId} 的关键耗时路径、异常 Span 及是否存在 N+1 微循环调用，并穿透关联异常日志。`,
    },
    {
      title: '提取关联异常堆栈日志',
      description: '按 trace_id 检索该请求全链路错误日志',
      prompt: `请检索 trace_id 为 ${traceId} 的相关异常日志并解释报错原因。`,
    },
  ];
}

function buildServiceSuggestions(serviceName: string, namespace: string): StarterSuggestion[] {
  return [
    {
      title: `巡检 ${serviceName} 全景健康度`,
      description: '一键聚合黄金指标、Top 报错日志与上下游依赖',
      prompt: `请对服务 ${serviceName}（环境 ${namespace}）做一次近 30 分钟的全景健康巡检。`,
    },
    {
      title: '排查延迟 P99 与 JVM/DB 瓶颈',
      description: '结合语义指标元数据核查接口耗时、GC 与连接池',
      prompt: `请检查服务 ${serviceName} 近 1 小时的接口 P99 耗时、错误率以及 JVM / 数据库连接池指标是否有异常。`,
    },
  ];
}

const DEFAULT_SUGGESTIONS: StarterSuggestion[] = [
  {
    title: '语义指标元数据与服务巡检',
    description: '查询平台内置 14 个标准指标组或执行微服务健康体检',
    prompt: '请列出当前平台内置的语义监控指标组分类，并说明如何对核心服务执行全景健康巡检。',
  },
  {
    title: '慢接口与异常链路根因下钻',
    description: '基于回溯采样 Trace 识别下游超时、报错源头与 N+1 调用',
    prompt: '请协助排查最近 1 小时内的错误或高延迟调用链，定位根因服务与关联异常日志。',
  },
  {
    title: '前端 RUM 报错与接口体验拆解',
    description: '区分前端 JS/静态资源故障与后端微服务接口异常',
    prompt: '请检查当前前端监控可用的指标定义，并演示如何排查前端接口失败率升高问题。',
  },
];
