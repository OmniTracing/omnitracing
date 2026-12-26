import React from 'react';
import { message } from 'antd';
import type { LogFilter } from './types';

/**
 * 构建日志查询语句
 * 将 filter 和用户输入的 query 合并为完整的查询条件
 *
 * @param filter - 日志过滤器（包含 service.name, service.namespace 等）
 * @param query - 用户输入的查询条件
 * @returns 完整的查询语句字符串
 *
 * @example
 * buildLogQuery({ service_name: 'app', namespace: 'prod' }, '_msg: "error"')
 * // 返回: '{service.name=app, service.namespace=prod} | _msg: "error"'
 */
export const buildLogQuery = (filter: LogFilter, query: string): string => {
  const conditions: string[] = [];

  // 添加 service.name 条件
  if (filter.service_name) {
    conditions.push(`service.name="${filter.service_name}"`);
  }

  // 添加 service.namespace 条件
  if (filter.namespace) {
    conditions.push(`service.namespace="${filter.namespace}"`);
  }

  // 构建 {key=value, ...} | query 格式
  let fullQuery = '';
  if (conditions.length > 0) {
    fullQuery = `{${conditions.join(', ')}}`;
  }

  console.log('fullQuery', query);

  if (query.trim()) {
    fullQuery = `${fullQuery} | ${query.trim()}`;
  }

  return fullQuery;
};

/**
 * 提取查询关键词映射（按字段隔离）
 * 返回 field -> values[]，例如 { 'tags.type': ['api'], '_msg': ['error'] }
 * 无明显 field 前缀的整串查询归到 _msg。
 * 这样高亮时可以只高亮「对应字段的 value」，避免 _msg 里的词串到其它字段上。
 */
export const extractKeywordMap = (query: string): Record<string, string[]> => {
  const map: Record<string, string[]> = {};
  const push = (field: string, value: string) => {
    const v = value.trim();
    if (!v) return;
    if (!map[field]) map[field] = [];
    if (!map[field].includes(v)) map[field].push(v);
  };
  if (!query) return map;

  // 统一规范化：将 field: value（冒号后的空格）归一化为 field:value
  let tempQuery = query.replace(/(\w):\s+/g, '$1:');

  // 1. 提取 _msg 相关格式中的内容
  const msgPatterns = [
    /\*`([^`]+)`\*/g, // *`value`*
    /\*'([^']+)'\*/g, // *'value'*
    /\*"([^"]+)"\*/g, // *"value"*
    /_msg:`([^`]+)`/g, // _msg:`value`
    /_msg:\*?'([^']+)'\*?/g, // _msg:'value' 或 _msg:*'value'*（兜底）
  ];
  let match;
  for (const regex of msgPatterns) {
    while ((match = regex.exec(tempQuery)) !== null) {
      if (match[1]) push('_msg', match[1]);
    }
  }
  tempQuery = tempQuery
    .replace(/\*`[^`]+`\*/g, ' ')
    .replace(/\*'[^']+'\*/g, ' ')
    .replace(/\*"[^"]+"\*/g, ' ')
    .replace(/_msg:`[^`]+`/g, ' ')
    .replace(/_msg:\*?'[^']+'\*?/g, ' ');

  // 2. 提取 field:"value" 或 field:'value'
  const quoteRegex = /([\w.]+):(["'])([^"']+)\1/g;
  while ((match = quoteRegex.exec(tempQuery)) !== null) {
    if (match[3]) push(match[1], match[3]);
  }
  tempQuery = tempQuery.replace(/[\w.]+:(["'])[^"']+\1/g, ' ');

  // 3. 提取 field:value（不含引号的普通值），排除 AND/OR/NOT
  const fieldValueRegex = /([\w.]+):([^\s"`,]+)/g;
  while ((match = fieldValueRegex.exec(tempQuery)) !== null) {
    const field = match[1];
    const value = match[2].trim();
    if (value && !/^(AND|OR|NOT)$/i.test(value)) {
      push(field, value);
    }
  }

  // 4. 无 field:value 格式时，整串视为 _msg 的值
  if (Object.keys(map).length === 0 && query.trim()) {
    let raw = query.trim();
    const quoteMatch = raw.match(/^(['"`])(.*)\1$/);
    if (quoteMatch) raw = quoteMatch[2];
    if (raw) push('_msg', raw);
  }

  return map;
};

/**
 * 提取查询关键词用于高亮（扁平数组，兼容旧调用，如 ContextDrawer）
 */
export const extractKeywords = (query: string): string[] => {
  const map = extractKeywordMap(query);
  return Array.from(new Set(Object.values(map).flat())).filter(Boolean);
};

/**
 * 转义正则特殊字符
 */
const escapeRegex = (str: string): string => {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
};

/**
 * 转义 HTML 特殊字符，防止 XSS
 */
const escapeHtml = (str: string): string => {
  const htmlEscapes: Record<string, string> = {
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;',
  };
  return str.replace(/[&<>"']/g, (char) => htmlEscapes[char]);
};

/**
 * 高亮文本（指定字段）
 * 只高亮 keywordMap[field]（不存在时回退 keywordMap['_msg']）中的关键词，
 * 确保高亮只发生在「对应字段的 value」上。
 * @param text 原始文本
 * @param field 当前字段名
 * @param keywordMap field->values 映射
 * @returns React 节点
 */
export const highlightField = (text: string, field: string, keywordMap: Record<string, string[]>): React.ReactNode => {
  if (!text) return text;
  const keywords = keywordMap[field] ?? keywordMap['_msg'] ?? [];
  if (!keywords.length) return text;

  let result = escapeHtml(String(text));
  keywords.forEach((kw) => {
    const keyword = kw.trim();
    if (!keyword) return;
    const escapedKeyword = escapeRegex(escapeHtml(keyword));
    const regex = new RegExp(`(${escapedKeyword})`, 'gi');
    result = result.replace(regex, '<mark class="log-highlight">$1</mark>');
  });

  return React.createElement('span', {
    dangerouslySetInnerHTML: { __html: result },
  });
};

/**
 * 高亮文本
 * @param text 原始文本
 * @param keywords 需要高亮的关键词列表
 * @returns React 节点
 */
export const highlightText = (text: string, keywords: string[]): React.ReactNode => {
  if (!keywords.length || !text) return text;

  // 先转义 HTML
  let result = escapeHtml(String(text));

  // 对每个关键词进行高亮
  keywords.forEach((kw) => {
    const keyword = kw.trim();
    if (!keyword) return;
    const escapedKeyword = escapeRegex(escapeHtml(keyword));
    const regex = new RegExp(`(${escapedKeyword})`, 'gi');
    result = result.replace(regex, '<mark class="log-highlight">$1</mark>');
  });

  return React.createElement('span', {
    dangerouslySetInnerHTML: { __html: result },
  });
};

/**
 * 复制文本到剪贴板
 */
export const copyToClipboard = (text: string): void => {
  if (navigator.clipboard) {
    navigator.clipboard
      .writeText(text)
      .then(() => {
        message.success('复制成功');
      })
      .catch(() => {
        message.error('复制失败');
      });
  } else {
    // 降级方案
    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.style.position = 'fixed';
    textarea.style.opacity = '0';
    document.body.appendChild(textarea);
    textarea.select();
    try {
      document.execCommand('copy');
      message.success('复制成功');
    } catch {
      message.error('复制失败');
    }
    document.body.removeChild(textarea);
  }
};

/**
 * 格式化时间显示
 * 支持毫秒时间戳（字符串或数字）和 ISO 时间字符串
 * 输出格式: YYYY-MM-DD HH:mm:ss.SSS
 */
export const formatTime = (timeStr?: string | number): string => {
  if (timeStr == null || timeStr === '') return '-';
  try {
    let timestamp: number;

    if (typeof timeStr === 'number') {
      timestamp = timeStr;
    } else if (/^\d+$/.test(timeStr)) {
      // 纯数字字符串，视为毫秒时间戳
      timestamp = Number(timeStr);
    } else {
      // ISO 时间字符串
      timestamp = new Date(timeStr).getTime();
    }

    if (isNaN(timestamp)) return String(timeStr);

    const date = new Date(timestamp);
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    const hours = String(date.getHours()).padStart(2, '0');
    const minutes = String(date.getMinutes()).padStart(2, '0');
    const seconds = String(date.getSeconds()).padStart(2, '0');
    const ms = String(date.getMilliseconds()).padStart(3, '0');

    return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}.${ms}`;
  } catch {
    return String(timeStr);
  }
};

/**
 * 计算直方图步长（Step）
 * 参考 grafana/components/CustomMonitoring/Item.tsx 的逻辑
 * @param startTs 起始时间（秒）
 * @param endTs 结束时间（秒）
 * @param minstep 全局步长配置（如 'auto', '1m', '5m' 等）
 * @returns 步长（秒）
 */
export const calculateHistogramStep = (startTs: number, endTs: number, minstep?: string): number => {
  const MINSTEP_AUTO = '$__auto_interval_minstep';
  const range = endTs - startTs;

  if (!minstep || minstep === MINSTEP_AUTO) {
    // Auto 模式：根据时间范围动态计算
    if (range > 3600) {
      return 10 * Math.round(range / 3600);
    }
    return 10;
  } else {
    // 固定步长：转换为秒
    return convertToSecondsLocal(minstep);
  }
};

/**
 * 将时间字符串转换为秒数
 * 支持格式：10s, 1m, 5m, 10m, 30m, 1h
 */
const convertToSecondsLocal = (timeStr: string): number => {
  const match = timeStr.match(/^(\d+)([smh])$/);
  if (!match) return 60; // 默认 60 秒

  const value = parseInt(match[1]);
  const unit = match[2];

  switch (unit) {
    case 's':
      return value;
    case 'm':
      return value * 60;
    case 'h':
      return value * 3600;
    default:
      return 60;
  }
};

/**
 * 判断值是否为对象（JSON 对象/数组）或被 URL encode 过。
 * 这类值在构建查询表达式时需要用反引号包裹，避免其中的特殊字符干扰语法解析。
 */
export const isObjectOrEncoded = (value: string): boolean => {
  const trimmed = value?.trim();
  if (!trimmed) return false;

  // 对象：JSON 对象或数组
  if (trimmed.startsWith('{') || trimmed.startsWith('[')) {
    try {
      const parsed = JSON.parse(trimmed);
      if (parsed && typeof parsed === 'object') return true;
    } catch {
      // 非合法 JSON，继续判断是否被 encode 过
    }
  }

  // 被 encode 过：能成功 decode 且结果与原值不同
  try {
    return decodeURIComponent(trimmed) !== trimmed;
  } catch {
    return false;
  }
};

/**
 * 长文本字段：值里可能带空格、引号、JSON 等特殊字符，
 * 构建过滤表达式时统一用 *`value`* 做模糊匹配，避免语法解析失败
 */
const FULL_TEXT_FIELDS = ['_msg', 'gen_ai.input-messages'];

/**
 * 构建字段过滤表达式（用于“添加到本次检索”等场景）
 * @param field 字段名
 * @param value 字段值
 * @returns 过滤表达式（不含 NOT 前缀）
 */
export const buildFieldFilter = (field: string, value: string): string => {
  if (FULL_TEXT_FIELDS.includes(field)) {
    return `${field}:*\`${value}\`*`;
  }
  // 对象或被 encode 过的值，用反引号包裹（字面量匹配）
  if (isObjectOrEncoded(value)) {
    return `${field}:\`${value}\``;
  }
  return `${field}:${value.includes(' ') ? `"${value}"` : value}`;
};
