import React, { useState, useMemo } from 'react';
import { Button, Input, Collapse, Segmented, Tooltip } from 'antd';
import { CopyOutlined, CheckOutlined, LinkOutlined, DownOutlined, RightOutlined } from '@ant-design/icons';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import remarkBreaks from 'remark-breaks';
import { encode as gptEncode } from 'gpt-tokenizer';
import styles from './index.module.less';

// 尝试将字符串解析为 JSON，解析成功则返回格式化（2 空格缩进）后的字符串，否则原样返回
const formatIoValue = (value?: string): string => {
  if (!value) return '';
  try {
    return JSON.stringify(JSON.parse(value), null, 2);
  } catch {
    return value;
  }
};

// 与 Span 事件面板 KeyValuesTable.formatValue 保持一致的 JSON 格式化规则：
// 仅当值以 [ 或 { 开头时才尝试解析，避免把普通文本误解析；解析后仍为字符串（双重编码）则原样返回
const jsonObjectOrArrayStartRegex = /^(\[|\{)/;

const formatJsonDetail = (value?: string): string => {
  if (!value) return '';
  let parsed: unknown = value;
  if (typeof value === 'string') {
    try {
      parsed = jsonObjectOrArrayStartRegex.test(value) ? JSON.parse(value) : value;
    } catch {
      parsed = value;
    }
  }
  if (typeof parsed === 'string') return parsed;
  try {
    return JSON.stringify(parsed, null, 2);
  } catch {
    return typeof value === 'string' ? value : String(value);
  }
};

const fallbackCopy = (text: string) => {
  const ta = document.createElement('textarea');
  ta.value = text;
  ta.style.position = 'fixed';
  ta.style.opacity = '0';
  document.body.appendChild(ta);
  ta.select();
  try {
    document.execCommand('copy');
  } catch {
    /* ignore */
  }
  document.body.removeChild(ta);
};

const copyText = (text: string) => {
  if (navigator.clipboard?.writeText) {
    navigator.clipboard.writeText(text).catch(() => fallbackCopy(text));
  } else {
    fallbackCopy(text);
  }
};

// 输入/输出单块展示：标题 + 复制按钮 + trace跳转 + JSON 格式化展示
// fill 为 true 时占满父容器剩余高度（纵向 flex 布局下）
// mdMode 为 true 时以 Markdown 渲染（LLM 场景）
const IoBlock: React.FC<{ title: string; value?: string; fill?: boolean; onViewTrace?: () => void; mdMode?: boolean }> = ({
  title,
  value,
  fill,
  onViewTrace,
  mdMode,
}) => {
  const [copied, setCopied] = useState(false);
  const [collapsed, setCollapsed] = useState(false);
  const display = mdMode ? value || '' : formatIoValue(value);

  const handleCopy = () => {
    copyText(display);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  const handleToggle = () => {
    setCollapsed((c) => !c);
  };

  const mdContainerStyle: React.CSSProperties = fill
    ? { flex: 1, overflow: 'auto', padding: '8px 12px', border: '1px solid #d9d9d9', borderRadius: 6, background: '#fff', minHeight: 0 }
    : { maxHeight: 360, overflow: 'auto', padding: '8px 12px', border: '1px solid #d9d9d9', borderRadius: 6, background: '#fff' };

  return (
    <div style={fill && !collapsed ? { flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' } : undefined}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: collapsed ? 0 : 8 }}>
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8, cursor: 'pointer', userSelect: 'none' }} onClick={handleToggle}>
          {collapsed ? <RightOutlined style={{ fontSize: 12, color: '#000000d9' }} /> : <DownOutlined style={{ fontSize: 12, color: '#000000d9' }} />}
          <span style={{ fontWeight: 600 }}>{title}</span>
          {onViewTrace && (
            <Button
              type='text'
              size='small'
              icon={<LinkOutlined />}
              onClick={(e) => {
                e.stopPropagation();
                onViewTrace();
              }}
              style={{ padding: 0, height: 'auto', lineHeight: 1 }}
            />
          )}
        </span>
        <Button size='small' type='link' icon={copied ? <CheckOutlined /> : <CopyOutlined />} onClick={handleCopy}>
          {copied ? '已复制' : '复制'}
        </Button>
      </div>
      {!collapsed &&
        (mdMode && display ? (
          <div style={mdContainerStyle}>
            <ReactMarkdown remarkPlugins={[remarkGfm, remarkBreaks]}>{extractContent(display)}</ReactMarkdown>
          </div>
        ) : (
          <Input.TextArea value={display} readOnly autoSize placeholder={`无${title}数据`} />
        ))}
    </div>
  );
};

interface ChatInputItem {
  label: string;
  detail: string;
  json?: boolean;
}

interface ChatUsage {
  inputTokens: number;
  outputTokens: number;
  model?: string;
}

interface ChatOutputData {
  content?: string;
  reasoningContent?: string;
  toolCalls?: string;
  contentTokens?: number;
  reasoningTokens?: number;
}

// 尝试将 detail 解析为 JSON，有 content 字段则取 content，否则原样返回
const extractContent = (detail: string): string => {
  try {
    const parsed = JSON.parse(detail);
    if (parsed && typeof parsed.content === 'string') return parsed.content;
  } catch {
    /* ignore */
  }
  return detail;
};

/** 格式化数字为带单位的缩写（如 29.5k） */
const formatTokenCount = (n: number): string => {
  if (n >= 1000000) return `${(n / 1000000).toFixed(1)}M`;
  if (n >= 1000) return `${(n / 1000).toFixed(1)}k`;
  return String(n);
};

/** 使用 gpt-tokenizer 精确计算 token 数（默认 cl100k_base 编码，对应 GPT-4 / GPT-3.5-turbo） */
const estimateTokenCount = (text: string): number => {
  if (!text) return 0;
  try {
    return gptEncode(text).length;
  } catch {
    // 编码失败时回退到字符估算：CJK 字符约 1 token，其余约 4 字符 1 token
    const cjk = (text.match(/[\u3040-\u30ff\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff\uac00-\ud7af]/g) || []).length;
    const others = text.length - cjk;
    return Math.ceil(cjk + others / 4);
  }
};

/** input / output 的细分 token 分布 */
interface TokenBreakdown {
  system: number;
  tools: number;
  history: number;
  user: number;
}

interface OutputBreakdown {
  content: number;
  reasoning: number;
}

/** Token 分布条形图：两行展示 —— 第一行 Input/Output 总览，第二行细分（input 左侧 System/User，output 右侧 Content/Reasoning） */
const TokenDistribution: React.FC<{
  usage: ChatUsage;
  inputBreakdown?: TokenBreakdown;
  outputBreakdown?: OutputBreakdown;
}> = ({ usage, inputBreakdown, outputBreakdown }) => {
  const { inputTokens, outputTokens, model } = usage;
  const total = inputTokens + outputTokens;

  const systemTokens = inputBreakdown?.system ?? 0;
  const toolsTokens = inputBreakdown?.tools ?? 0;
  const historyTokens = inputBreakdown?.history ?? 0;
  const userTokens = inputBreakdown?.user ?? 0;
  const contentTokens = outputBreakdown?.content ?? 0;
  const reasoningTokens = outputBreakdown?.reasoning ?? 0;
  const hasInputBreakdown = systemTokens > 0 || toolsTokens > 0 || historyTokens > 0 || userTokens > 0;
  const hasOutputBreakdown = contentTokens > 0 || reasoningTokens > 0;
  const hasBreakdown = hasInputBreakdown || hasOutputBreakdown;

  // 第一行：input / output 相对总 token，最小 10% 保证视觉可见
  const rawInputPct = total > 0 ? (inputTokens / total) * 100 : 0;
  const rawOutputPct = total > 0 ? (outputTokens / total) * 100 : 0;
  let inputPct = rawInputPct;
  let outputPct = rawOutputPct;
  if (inputTokens > 0 && outputTokens > 0) {
    if (inputPct < 10) {
      inputPct = 10;
      outputPct = 90;
    } else if (outputPct < 10) {
      outputPct = 10;
      inputPct = 90;
    }
  }

  // 第二行：input 细分按组内相对占比（System + Tools + History + User = 100%），保证分段填满整个 input 容器
  const inputBreakdownTotal = systemTokens + toolsTokens + historyTokens + userTokens;
  const rawSystemPct = inputBreakdownTotal > 0 ? (systemTokens / inputBreakdownTotal) * 100 : 0;
  const rawToolsPct = inputBreakdownTotal > 0 ? (toolsTokens / inputBreakdownTotal) * 100 : 0;
  const rawHistoryPct = inputBreakdownTotal > 0 ? (historyTokens / inputBreakdownTotal) * 100 : 0;
  const rawUserPct = inputBreakdownTotal > 0 ? (userTokens / inputBreakdownTotal) * 100 : 0;
  // 第二行：output 细分按组内相对占比（Content + Reasoning = 100%），保证分段填满整个 output 容器
  const outputBreakdownTotal = contentTokens + reasoningTokens;
  const rawContentPct = outputBreakdownTotal > 0 ? (contentTokens / outputBreakdownTotal) * 100 : 0;
  const rawReasoningPct = outputBreakdownTotal > 0 ? (reasoningTokens / outputBreakdownTotal) * 100 : 0;

  /**
   * 对组内百分比做最小值补偿：小于 minPct 的块拉到 minPct，超出的部分从大于 minPct 的块按比例扣回。
   * 只处理 > 0 的块（=0 的块不参与展示），保证结果之和仍为 100%，容器内不滚动、不溢出。
   */
  const applyMinPct = (pcts: number[], minPct: number): number[] => {
    const active = pcts.map((p, i) => ({ p, i })).filter((x) => x.p > 0);
    if (active.length === 0) return pcts;
    // 如果最小宽度总和已 >= 100，则平均分配（极端情况：块太多）
    if (active.length * minPct >= 100) {
      const each = 100 / active.length;
      return pcts.map((p) => (p > 0 ? each : 0));
    }
    const result = [...pcts];
    let deficit = 0; // 被拉到 minPct 的块累计"补给"量
    const bigOnes: { i: number; p: number }[] = []; // 大于 minPct、可被扣减的块
    active.forEach(({ p, i }) => {
      if (p < minPct) {
        deficit += minPct - p;
        result[i] = minPct;
      } else {
        bigOnes.push({ i, p });
      }
    });
    // 从大块中按其占比比例扣除 deficit
    const bigTotal = bigOnes.reduce((s, x) => s + x.p, 0);
    if (bigTotal > 0 && deficit > 0) {
      bigOnes.forEach(({ i, p }) => {
        result[i] = p - (p / bigTotal) * deficit;
      });
    }
    return result;
  };

  const MIN_SUB_PCT = 8; // 每个细分块最小 8% 宽度
  const [systemPctOfInput, toolsPctOfInput, historyPctOfInput, userPctOfInput] = applyMinPct(
    [rawSystemPct, rawToolsPct, rawHistoryPct, rawUserPct],
    MIN_SUB_PCT,
  );
  const [contentPctOfOutput, reasoningPctOfOutput] = applyMinPct([rawContentPct, rawReasoningPct], MIN_SUB_PCT);

  const segmentTextStyle: React.CSSProperties = {
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    color: '#fff',
    fontSize: 12,
    whiteSpace: 'nowrap',
    padding: '0 8px',
    height: '100%',
  };

  const dotStyle = (bg: string): React.CSSProperties => ({
    display: 'inline-block',
    width: 10,
    height: 10,
    borderRadius: 2,
    background: bg,
    marginRight: 6,
    verticalAlign: 'middle',
  });

  // 配色：input 蓝/黄/绿/橙色系、output 红/紫色系
  const COLOR_INPUT = '#5b7cfa';
  const COLOR_SYSTEM = '#5b7cfa';
  const COLOR_TOOLS = '#3ea6a1';
  const COLOR_HISTORY = '#f5b638';
  const COLOR_USER = '#e97a3b';
  const COLOR_OUTPUT = '#d16b56';
  const COLOR_CONTENT = '#d16b56';
  const COLOR_REASONING = '#a674c9';

  // 当前 hover 的细分块 key（用于高亮）
  const [hoveredKey, setHoveredKey] = useState<string | null>(null);

  // 单个细分块：严格按百分比宽度、不溢出；hover 时该块高亮（提亮亮度 + 阴影），其他块变淡；tooltip 展示 label + tokens + 百分比（真实占比）
  // narrowTooltip 为 true 时（容器最靠右的块）收窄 tooltip 最大宽度，避免浮层溢出视口撑出横向滚动条
  const renderSubSegment = (
    key: string,
    label: string,
    tokens: number,
    pct: number,
    rawPct: number,
    bg: string,
    bold?: boolean,
    narrowTooltip?: boolean,
  ) => {
    const isHovered = hoveredKey === key;
    const hasHover = hoveredKey !== null;
    // 非 hover 默认不透明；有块处于 hover 时，当前块完全不透明、其他块变淡
    const opacity = !hasHover ? 1 : isHovered ? 1 : 0.35;
    return (
      <Tooltip
        key={key}
        title={`${label} · ${formatTokenCount(tokens)} tokens · ${Math.round(rawPct)}%`}
        mouseEnterDelay={0}
        mouseLeaveDelay={0}
        placement='topLeft'
        overlayStyle={{ maxWidth: narrowTooltip ? 160 : 240, whiteSpace: 'normal' }}
      >
        <div
          onMouseEnter={() => setHoveredKey(key)}
          onMouseLeave={() => setHoveredKey((k) => (k === key ? null : k))}
          style={{
            flex: `0 0 ${pct}%`,
            width: `${pct}%`,
            minWidth: 0,
            background: bg,
            opacity,
            overflow: 'hidden',
            cursor: 'pointer',
            transition: 'opacity 0.15s, box-shadow 0.15s',
            boxShadow: isHovered ? 'inset 0 0 0 2px rgba(255,255,255,0.85)' : 'none',
            ...segmentTextStyle,
            ...(bold ? { fontWeight: 500 } : null),
          }}
        >
          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis' }}>
            {label} {formatTokenCount(tokens)}
          </span>
        </div>
      </Tooltip>
    );
  };

  // 各容器最靠右（渲染顺序最后）的细分块：这类块 hover 时 tooltip 居中会溢出视口，需收窄宽度
  const inputSegmentOrder = [
    { key: 'input-system', tokens: systemTokens },
    { key: 'input-tools', tokens: toolsTokens },
    { key: 'input-history', tokens: historyTokens },
    { key: 'input-user', tokens: userTokens },
  ];
  const outputSegmentOrder = [
    { key: 'output-content', tokens: contentTokens },
    { key: 'output-reasoning', tokens: reasoningTokens },
  ];
  const lastInputSegmentKey = [...inputSegmentOrder].reverse().find((s) => s.tokens > 0)?.key;
  const lastOutputSegmentKey = [...outputSegmentOrder].reverse().find((s) => s.tokens > 0)?.key;

  return (
    <div
      style={{
        flex: '0 0 auto',
        marginBottom: 16,
        padding: '12px 16px',
        border: '1px solid #e8e8e8',
        borderRadius: 6,
        background: '#fafafa',
      }}
    >
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <span style={{ fontWeight: 600 }}>Token 分布</span>
        <span style={{ color: '#666', fontSize: 12 }}>{formatTokenCount(total)} Tokens</span>
      </div>
      {/* 第一行：Input / Output 总览（最小 10%），hover 时高亮并显示 tooltip */}
      <div style={{ height: 20, borderRadius: 4, overflow: 'hidden', display: 'flex', marginTop: 8, background: '#e8e8e8' }}>
        {inputTokens > 0 && renderSubSegment('top-input', 'Input', inputTokens, inputPct, rawInputPct, COLOR_INPUT, true)}
        {outputTokens > 0 && renderSubSegment('top-output', 'Output', outputTokens, outputPct, rawOutputPct, COLOR_OUTPUT, true, true)}
      </div>

      {/* 第二行：input 段（左）和 output 段（右）宽度分别对齐第一行；不滚动，内部按百分比分块，hover 时高亮并显示 tooltip */}
      {hasBreakdown && (
        <div style={{ height: 20, display: 'flex', marginTop: 6 }}>
          {/* 左：input 细分容器，宽度 = 第一行 Input 段 */}
          {inputTokens > 0 && (
            <div
              style={{
                width: `${inputPct}%`,
                display: 'flex',
                overflow: 'hidden',
                background: '#e8e8e8',
                borderRadius: '4px 0 0 4px',
              }}
            >
              {hasInputBreakdown ? (
                <>
                  {systemTokens > 0 &&
                    renderSubSegment(
                      'input-system',
                      'System Prompt',
                      systemTokens,
                      systemPctOfInput,
                      rawSystemPct,
                      COLOR_SYSTEM,
                      undefined,
                      lastInputSegmentKey === 'input-system',
                    )}
                  {toolsTokens > 0 &&
                    renderSubSegment(
                      'input-tools',
                      'Tools',
                      toolsTokens,
                      toolsPctOfInput,
                      rawToolsPct,
                      COLOR_TOOLS,
                      undefined,
                      lastInputSegmentKey === 'input-tools',
                    )}
                  {historyTokens > 0 &&
                    renderSubSegment(
                      'input-history',
                      'History',
                      historyTokens,
                      historyPctOfInput,
                      rawHistoryPct,
                      COLOR_HISTORY,
                      undefined,
                      lastInputSegmentKey === 'input-history',
                    )}
                  {userTokens > 0 &&
                    renderSubSegment(
                      'input-user',
                      'User',
                      userTokens,
                      userPctOfInput,
                      rawUserPct,
                      COLOR_USER,
                      undefined,
                      lastInputSegmentKey === 'input-user',
                    )}
                </>
              ) : (
                <div style={{ width: '100%', background: COLOR_INPUT, ...segmentTextStyle }}>Input</div>
              )}
            </div>
          )}
          {/* 右：output 细分容器，宽度 = 第一行 Output 段 */}
          {outputTokens > 0 && (
            <div
              style={{
                width: `${outputPct}%`,
                display: 'flex',
                overflow: 'hidden',
                background: '#e8e8e8',
                borderRadius: '0 4px 4px 0',
              }}
            >
              {hasOutputBreakdown ? (
                <>
                  {contentTokens > 0 &&
                    renderSubSegment(
                      'output-content',
                      'Content',
                      contentTokens,
                      contentPctOfOutput,
                      rawContentPct,
                      COLOR_CONTENT,
                      undefined,
                      lastOutputSegmentKey === 'output-content',
                    )}
                  {reasoningTokens > 0 &&
                    renderSubSegment(
                      'output-reasoning',
                      'Reasoning',
                      reasoningTokens,
                      reasoningPctOfOutput,
                      rawReasoningPct,
                      COLOR_REASONING,
                      undefined,
                      lastOutputSegmentKey === 'output-reasoning',
                    )}
                </>
              ) : (
                renderSubSegment('output-total', 'Output', outputTokens, 100, 100, COLOR_OUTPUT, undefined, true)
              )}
            </div>
          )}
        </div>
      )}

      {/* 图例：Input 一行、Output 一行；百分比按各自组内计算（Output 不细分时显示整块） */}
      {(hasInputBreakdown || outputTokens > 0) && (
        <div style={{ marginTop: 8, fontSize: 12, color: '#333', lineHeight: 2 }}>
          {hasInputBreakdown && (
            <div>
              <span style={{ fontWeight: 600, marginRight: 8 }}>Input:</span>
              {systemTokens > 0 && (
                <span style={{ marginRight: 16 }}>
                  <span style={dotStyle(COLOR_SYSTEM)} />
                  System Prompt [ {formatTokenCount(systemTokens)} tokens | {Math.round(rawSystemPct)}% ]
                </span>
              )}
              {toolsTokens > 0 && (
                <span style={{ marginRight: 16 }}>
                  <span style={dotStyle(COLOR_TOOLS)} />
                  Tools [ {formatTokenCount(toolsTokens)} tokens | {Math.round(rawToolsPct)}% ]
                </span>
              )}
              {historyTokens > 0 && (
                <span style={{ marginRight: 16 }}>
                  <span style={dotStyle(COLOR_HISTORY)} />
                  History [ {formatTokenCount(historyTokens)} tokens | {Math.round(rawHistoryPct)}% ]
                </span>
              )}
              {userTokens > 0 && (
                <span>
                  <span style={dotStyle(COLOR_USER)} />
                  User [ {formatTokenCount(userTokens)} tokens | {Math.round(rawUserPct)}% ]
                </span>
              )}
            </div>
          )}
          {outputTokens > 0 && (
            <div>
              <span style={{ fontWeight: 600, marginRight: 8 }}>Output:</span>
              {hasOutputBreakdown ? (
                <>
                  {contentTokens > 0 && (
                    <span style={{ marginRight: 16 }}>
                      <span style={dotStyle(COLOR_CONTENT)} />
                      Content [ {formatTokenCount(contentTokens)} tokens | {Math.round(rawContentPct)}% ]
                    </span>
                  )}
                  {reasoningTokens > 0 && (
                    <span>
                      <span style={dotStyle(COLOR_REASONING)} />
                      Reasoning [ {formatTokenCount(reasoningTokens)} tokens | {Math.round(rawReasoningPct)}% ]
                    </span>
                  )}
                </>
              ) : (
                <span>
                  <span style={dotStyle(COLOR_OUTPUT)} />
                  Output [ {formatTokenCount(outputTokens)} tokens | 100% ]
                </span>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

// 尝试将 detail 解析为普通对象（非数组），失败返回 null
const tryParseObject = (s: string): Record<string, any> | null => {
  if (!s) return null;
  try {
    const p = JSON.parse(s);
    return p && typeof p === 'object' && !Array.isArray(p) ? p : null;
  } catch {
    return null;
  }
};

// 从消息 detail 中提取纯文本内容：JSON 有 content 字段则取 content，否则原样返回
const getMessageText = (item: ChatInputItem): string => {
  const parsed = tryParseObject(item.detail);
  if (parsed && typeof parsed.content === 'string') return parsed.content;
  return item.detail || '';
};

// 渲染分组中的单条消息内容：字符串用 Markdown，对象用 JSON 格式化
const renderGroupedContent = (content: any): React.ReactNode => {
  if (content == null || content === '') return <span style={{ color: '#999' }}>无数据</span>;
  if (typeof content === 'string') {
    return (
      <div style={{ fontSize: 13, lineHeight: 1.6, color: '#333' }}>
        <ReactMarkdown remarkPlugins={[remarkGfm, remarkBreaks]}>{content}</ReactMarkdown>
      </div>
    );
  }
  return (
    <pre
      style={{
        margin: 0,
        fontSize: 12,
        lineHeight: 1.6,
        whiteSpace: 'pre-wrap',
        wordBreak: 'break-all',
        color: '#333',
        fontFamily: 'SFMono-Regular, Consolas, monospace',
      }}
    >
      {JSON.stringify(content, null, 2)}
    </pre>
  );
};

// 渲染单条消息：解析 detail 提取 content 字段，字符串用 Markdown，对象用 JSON 格式化
const renderMessageItem = (item: ChatInputItem): React.ReactNode => {
  const parsed = tryParseObject(item.detail);
  if (parsed && 'content' in parsed) {
    return renderGroupedContent(parsed.content);
  }
  return renderGroupedContent(item.detail);
};

// 从 assistant 消息 detail 中提取 content 与 tool_calls 两部分（OpenAI 标准 assistant message 结构）
const extractAssistantParts = (detail: string): { content?: string; toolCalls?: unknown } => {
  const parsed = tryParseObject(detail);
  if (!parsed) return { content: detail };
  const content = typeof parsed.content === 'string' ? parsed.content : undefined;
  const toolCalls = 'tool_calls' in parsed ? parsed.tool_calls : undefined;
  // tool_calls 为空数组时视为无工具调用
  const hasToolCalls = toolCalls !== undefined && !(Array.isArray(toolCalls) && toolCalls.length === 0);
  return { content, toolCalls: hasToolCalls ? toolCalls : undefined };
};

// 渲染 assistant 消息：细分为 content 与 tool_calls 两个子项，嵌套 Collapse 体现父子层级关系
const renderAssistantItem = (item: ChatInputItem): React.ReactNode => {
  const { content, toolCalls } = extractAssistantParts(item.detail);
  const subPanels: { key: string; title: string; body: React.ReactNode }[] = [];
  if (content !== undefined) subPanels.push({ key: 'content', title: 'content', body: renderGroupedContent(content) });
  if (toolCalls !== undefined) subPanels.push({ key: 'tool_calls', title: 'tool_calls', body: renderGroupedContent(toolCalls) });

  // 无 content 也无 tool_calls 时回退到普通渲染
  if (subPanels.length === 0) return renderMessageItem(item);

  return (
    <Collapse ghost defaultActiveKey={subPanels.map((p) => p.key)} style={{ paddingLeft: 8, borderLeft: '1px solid #e8e8e8' }}>
      {subPanels.map((p) => (
        <Collapse.Panel key={p.key} header={<span style={{ fontWeight: 500 }}>{p.title}</span>}>
          {p.body}
        </Collapse.Panel>
      ))}
    </Collapse>
  );
};

// tools（gen_ai.tools）事件：按 JSON 格式化展示
const renderToolsContent = (detail: string): React.ReactNode => {
  const jsonText = formatJsonDetail(detail);
  if (!jsonText) return <span style={{ color: '#999' }}>无数据</span>;
  return (
    <pre
      style={{
        margin: 0,
        fontSize: 12,
        lineHeight: 1.6,
        whiteSpace: 'pre-wrap',
        wordBreak: 'break-all',
        color: '#333',
        fontFamily: 'SFMono-Regular, Consolas, monospace',
      }}
    >
      {jsonText}
    </pre>
  );
};

// 分组展示视图：system / tools 独立分组；assistant、tool 及除最后一个 user 外的 user 归入会话历史；最后一个 user 作为当前轮次用户消息
const GroupedInputView: React.FC<{ items: ChatInputItem[] }> = ({ items }) => {
  const indexed = items.map((item, idx) => ({ ...item, idx }));

  // 最后一个 user 的原始索引（用于区分当前轮次与历史轮次）
  const userIdxList = indexed.filter((i) => i.label === 'user').map((i) => i.idx);
  const lastUserIdx = userIdxList.length > 0 ? userIdxList[userIdxList.length - 1] : -1;

  const systemItems = indexed.filter((i) => i.label === 'system');
  const toolsItems = indexed.filter((i) => i.label === 'tools');
  const historyItems = indexed.filter((i) => i.label === 'assistant' || i.label === 'tool' || (i.label === 'user' && i.idx !== lastUserIdx));
  const currentUserItem = lastUserIdx >= 0 ? indexed.find((i) => i.idx === lastUserIdx) : undefined;

  const panels: { key: string; title: string; content: React.ReactNode }[] = [];

  if (systemItems.length > 0) {
    panels.push({
      key: 'system',
      title: 'System Prompt',
      content: (
        <div>
          {systemItems.map((item) => (
            <div key={item.idx}>{renderMessageItem(item)}</div>
          ))}
        </div>
      ),
    });
  }

  if (toolsItems.length > 0) {
    panels.push({
      key: 'tools',
      title: '工具 (tools)',
      content: (
        <div>
          {toolsItems.map((item) => (
            <div key={item.idx}>{renderToolsContent(item.detail)}</div>
          ))}
        </div>
      ),
    });
  }

  if (historyItems.length > 0) {
    panels.push({
      key: 'history',
      title: '会话历史 (history)',
      content: (
        <div>
          <Collapse ghost defaultActiveKey={historyItems.map((item) => `history-${item.idx}`)}>
            {historyItems.map((item) => (
              <Collapse.Panel key={`history-${item.idx}`} header={<span style={{ fontWeight: 600 }}>{item.label}</span>}>
                {item.label === 'assistant' ? renderAssistantItem(item) : renderMessageItem(item)}
              </Collapse.Panel>
            ))}
          </Collapse>
        </div>
      ),
    });
  }

  if (currentUserItem) {
    panels.push({
      key: 'user',
      title: '当前轮次用户消息 (user)',
      content: renderMessageItem(currentUserItem),
    });
  }

  return (
    <Collapse defaultActiveKey={panels.map((p) => p.key)}>
      {panels.map((panel) => (
        <Collapse.Panel key={panel.key} header={<span style={{ fontWeight: 600 }}>{panel.title}</span>}>
          {panel.content}
        </Collapse.Panel>
      ))}
    </Collapse>
  );
};

// LLM Chat 输入面板：支持「分组展示」与「全文展示」两种视图切换，且整块可折叠
const ChatInputCollapse: React.FC<{ items: ChatInputItem[]; inputTokens?: number }> = ({ items, inputTokens }) => {
  const [viewMode, setViewMode] = useState<string>('grouped');
  const [collapsed, setCollapsed] = useState(false);

  return (
    <div style={{ flex: '0 0 auto', marginBottom: 16 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: collapsed ? 0 : 8 }}>
        <span
          style={{ display: 'inline-flex', alignItems: 'center', gap: 8, cursor: 'pointer', userSelect: 'none' }}
          onClick={() => setCollapsed((c) => !c)}
        >
          {collapsed ? <RightOutlined style={{ fontSize: 12, color: '#000000d9' }} /> : <DownOutlined style={{ fontSize: 12, color: '#000000d9' }} />}
          <span style={{ fontWeight: 600 }}>输入</span>
        </span>
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 12 }}>
          {inputTokens !== undefined && inputTokens > 0 && (
            <span style={{ color: '#666', fontSize: 12 }}>{formatTokenCount(inputTokens)} tokens</span>
          )}
          {!collapsed && (
            <Segmented
              size='small'
              value={viewMode}
              onChange={(val) => setViewMode(String(val))}
              options={[
                { label: '分组展示', value: 'grouped' },
                { label: '全文展示', value: 'full' },
              ]}
            />
          )}
        </span>
      </div>
      {!collapsed &&
        (viewMode === 'grouped' ? (
          <GroupedInputView items={items} />
        ) : (
          <Collapse>
            {items.map((item, idx) => {
              if (item.json) {
                const jsonText = formatJsonDetail(item.detail);
                return (
                  <Collapse.Panel key={idx} header={<span style={{ fontWeight: 500 }}>{item.label}</span>}>
                    {jsonText ? (
                      <pre
                        style={{
                          margin: 0,
                          padding: '4px 0',
                          fontSize: 12,
                          lineHeight: 1.6,
                          whiteSpace: 'pre-wrap',
                          wordBreak: 'break-all',
                          color: '#333',
                          fontFamily: 'SFMono-Regular, Consolas, monospace',
                        }}
                      >
                        {jsonText}
                      </pre>
                    ) : (
                      <span style={{ color: '#999' }}>无数据</span>
                    )}
                  </Collapse.Panel>
                );
              }
              const content = extractContent(item.detail);
              return (
                <Collapse.Panel key={idx} header={<span style={{ fontWeight: 500 }}>{item.label}</span>}>
                  {content ? (
                    <div
                      style={{
                        padding: '4px 0',
                        fontSize: 13,
                        lineHeight: 1.6,
                      }}
                    >
                      <ReactMarkdown remarkPlugins={[remarkGfm, remarkBreaks]}>{content}</ReactMarkdown>
                    </div>
                  ) : (
                    <span style={{ color: '#999' }}>无数据</span>
                  )}
                </Collapse.Panel>
              );
            })}
          </Collapse>
        ))}
    </div>
  );
};

// 渲染输出文本：JSON 对象则格式化展示，否则 Markdown 渲染
const renderOutputText = (text: string): React.ReactNode => {
  const parsed = tryParseObject(text);
  if (parsed) return renderGroupedContent(parsed);
  return renderGroupedContent(text);
};

// LLM Chat 输出结构化展示：输出消息（content）、推理内容（reasoning_content）、工具调用（tool_calls）
const ChatOutputView: React.FC<{ data: ChatOutputData; totalTokens?: number }> = ({ data, totalTokens }) => {
  const [collapsed, setCollapsed] = useState(false);
  const total = totalTokens || 0;

  const renderTokenText = (tokens?: number): string => {
    if (tokens === undefined) return '';
    const pct = total > 0 ? ` (${Math.round((tokens / total) * 100)}%)` : '';
    return `${tokens} tokens${pct}`;
  };

  const panels: { key: string; title: string; tokenText: string; body: React.ReactNode }[] = [];

  if (data.content !== undefined) {
    panels.push({
      key: 'content',
      title: '输出消息（content）',
      tokenText: renderTokenText(data.contentTokens),
      body: renderOutputText(data.content),
    });
  }
  if (data.reasoningContent !== undefined) {
    panels.push({
      key: 'reasoning',
      title: '推理内容（reasoning_content）',
      tokenText: renderTokenText(data.reasoningTokens),
      body: renderOutputText(data.reasoningContent),
    });
  }
  if (data.toolCalls !== undefined) {
    panels.push({
      key: 'tool_calls',
      title: '工具调用（tool_calls）',
      tokenText: '',
      body: renderToolsContent(data.toolCalls),
    });
  }

  if (panels.length === 0) return null;

  return (
    <div style={{ flex: '0 0 auto', marginBottom: 16 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: collapsed ? 0 : 8 }}>
        <span
          style={{ display: 'inline-flex', alignItems: 'center', gap: 8, cursor: 'pointer', userSelect: 'none' }}
          onClick={() => setCollapsed((c) => !c)}
        >
          {collapsed ? <RightOutlined style={{ fontSize: 12, color: '#000000d9' }} /> : <DownOutlined style={{ fontSize: 12, color: '#000000d9' }} />}
          <span style={{ fontWeight: 600 }}>输出</span>
        </span>
        {total > 0 && <span style={{ color: '#666', fontSize: 12 }}>{formatTokenCount(total)} tokens</span>}
      </div>
      {!collapsed && (
        <Collapse defaultActiveKey={panels.map((p) => p.key)}>
          {panels.map((panel) => (
            <Collapse.Panel
              key={panel.key}
              header={
                <span style={{ fontWeight: 500 }}>
                  {panel.title}
                  {panel.tokenText && <span style={{ color: '#666', marginLeft: 8, fontWeight: 400 }}>{panel.tokenText}</span>}
                </span>
              }
            >
              {panel.body}
            </Collapse.Panel>
          ))}
        </Collapse>
      )}
    </div>
  );
};

interface IoPanelProps {
  selectedSpan: any;
  inputContent?: string;
  outputContent?: string;
  chatInputItems?: ChatInputItem[];
  chatUsage?: ChatUsage;
  chatOutput?: ChatOutputData;
  isLlm?: boolean;
  apiSpanTraceId?: string;
  onApiTraceJump?: () => void;
}

const IoPanel: React.FC<IoPanelProps> = ({
  selectedSpan,
  inputContent,
  outputContent,
  chatInputItems,
  chatUsage,
  chatOutput,
  isLlm,
  apiSpanTraceId,
  onApiTraceJump,
}) => {
  // 根据 System / Tools / History / User 内容估算 input 细分 token
  // 分组规则与 GroupedInputView 保持一致：
  //   - system: label === 'system'
  //   - tools:  label === 'tools'（对 tools 分类使用完整 detail 而非 content 字段）
  //   - history: label === 'assistant' || label === 'tool' || (label === 'user' && idx !== 最后一个 user)
  //   - user: 最后一个 label === 'user'（当前轮次）
  const inputBreakdown = useMemo<TokenBreakdown | undefined>(() => {
    if (!chatInputItems || chatInputItems.length === 0) return undefined;
    const userIndices = chatInputItems
      .map((item, idx) => ({ label: item.label, idx }))
      .filter((i) => i.label === 'user')
      .map((i) => i.idx);
    const lastUserIdx = userIndices.length > 0 ? userIndices[userIndices.length - 1] : -1;
    let system = 0;
    let tools = 0;
    let history = 0;
    let user = 0;
    chatInputItems.forEach((item, idx) => {
      if (item.label === 'system') {
        system += estimateTokenCount(getMessageText(item));
      } else if (item.label === 'tools') {
        tools += estimateTokenCount(item.detail || '');
      } else if (item.label === 'assistant' || item.label === 'tool') {
        history += estimateTokenCount(getMessageText(item));
      } else if (item.label === 'user') {
        if (idx === lastUserIdx) user += estimateTokenCount(getMessageText(item));
        else history += estimateTokenCount(getMessageText(item));
      }
    });
    if (system === 0 && tools === 0 && history === 0 && user === 0) return undefined;
    return { system, tools, history, user };
  }, [chatInputItems]);

  return (
    <div className={styles.root} style={{ height: '100%', padding: '0 10px 10px' }}>
      {selectedSpan ? (
        <div style={{ display: 'flex', height: '100%', flexDirection: 'column', overflowY: 'auto' }}>
          {chatUsage && <TokenDistribution usage={chatUsage} inputBreakdown={inputBreakdown} />}
          {chatInputItems && chatInputItems.length > 0 ? (
            <ChatInputCollapse items={chatInputItems} inputTokens={chatUsage?.inputTokens} />
          ) : (
            <div style={{ flex: '0 0 auto', marginBottom: 16 }}>
              <IoBlock title='输入' value={inputContent} mdMode={isLlm} onViewTrace={apiSpanTraceId ? onApiTraceJump : undefined} />
            </div>
          )}
          {chatOutput ? (
            <ChatOutputView data={chatOutput} totalTokens={chatUsage?.outputTokens} />
          ) : (
            <IoBlock
              title='输出'
              value={outputContent}
              fill={!chatInputItems || chatInputItems.length === 0}
              mdMode={isLlm}
              onViewTrace={apiSpanTraceId ? onApiTraceJump : undefined}
            />
          )}
        </div>
      ) : (
        <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', color: '#999' }}>请选择一个Span查看输入输出</div>
      )}
    </div>
  );
};

export default IoPanel;
