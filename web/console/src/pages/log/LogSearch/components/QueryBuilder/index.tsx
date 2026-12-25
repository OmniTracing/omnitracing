import React, { useState, useEffect, useRef, useCallback, useMemo } from 'react';
import { Input, Popover, Checkbox } from 'antd';
import { HistoryOutlined } from '@ant-design/icons';
import type { FieldNameItem } from '../../types';
import styles from './index.module.less';

// ─── 类型定义 ────────────────────────────────────────────────────────────────

type Step = 'field' | 'operator' | 'value';

interface Operator {
  label: string;
  value: string;
  desc: string;
  needValue: boolean;
}

export const OPERATORS: Operator[] = [
  { label: ':', value: ':', desc: '分词检索', needValue: true },
  { label: ':*', value: ':*', desc: '存在检索', needValue: false },
  { label: 'AND', value: 'AND', desc: '逻辑与', needValue: false },
  { label: 'OR', value: 'OR', desc: '逻辑或', needValue: false },
  { label: 'NOT', value: 'NOT', desc: '逻辑非', needValue: false },
];

export const SYNTAX_EXAMPLES = [
  { label: '全文检索', example: '192.0.2.10（默认搜索msg）' },
  { label: '分词检索', example: 'severity:INFO AND message:test' },
  { label: '短语检索', example: '_msg: "my test message"' },
  { label: '存在检索', example: 'severity :*' },
  { label: '不存在检索', example: 'NOT severity :*' },
  { label: '不等于检索', example: 'NOT severity = DEBUG' },
];

/** 单个快捷筛选选项：value 为真实枚举值（拼进查询语句），label 为展示文案 */
export interface IQuickFilterItem {
  value: string;
  label: string;
}

/** 一组快捷筛选：field 为字段名，values 为可选项列表 */
export interface IQuickFilterGroup {
  field: string;
  label: string;
  values: IQuickFilterItem[];
}

/** 前端监控快捷筛选配置（tags.type + level） */
export const FRONTEND_QUICK_FILTERS: IQuickFilterGroup[] = [
  {
    field: 'tags.type',
    label: 'type',
    values: [
      { value: 'normal', label: '普通日志' },
      { value: 'pv', label: '页面访问' },
      { value: 'api', label: 'API 调用日志' },
      { value: 'custom_time', label: '自定义测速' },
      { value: 'custom_event', label: '自定义事件' },
      { value: 'assets_speed', label: '静态资源测速' },
      { value: 'page_performance', label: '页面性能测速' },
      { value: 'web_vitals', label: 'Web Vitals 指标' },
      { value: 'sdk_error', label: 'SDK 自身错误' },
      { value: 'session', label: 'Session 生命周期日志' },
      { value: 'sse', label: 'SSE 日志' },
    ],
  },
  {
    field: 'severity',
    label: 'severity',
    values: [
      { value: 'INFO', label: 'info日志' },
      { value: 'ERROR', label: '通用错误' },
      { value: 'PROMISE_ERROR', label: 'Promise 错误' },
      { value: 'AJAX_ERROR', label: 'AJAX 请求错误' },
      { value: 'SCRIPT_ERROR', label: 'js加载错误' },
      { value: 'IMAGE_ERROR', label: '图片加载错误' },
      { value: 'CSS_ERROR', label: 'CSS 加载错误' },
      { value: 'MEDIA_ERROR', label: '媒体资源错误' },
      { value: 'WEBSOCKET_ERROR', label: 'WebSocket 错误' },
      { value: 'BLANK_SCREEN', label: '白屏' },
      { value: 'CUSTOM_ERROR', label: '自定义错误' },
    ],
  },
];

// ─── 工具函数 ─────────────────────────────────────────────────────────────────

/**
 * 从光标位置向前提取当前正在输入的"词"
 * 词的边界：空格
 */
function extractCurrentWord(text: string, cursorPos: number): { word: string; wordStart: number; wordEnd: number } {
  const before = text.slice(0, cursorPos);
  const wordStart = before.lastIndexOf(' ') + 1;
  const afterCursor = text.slice(cursorPos);
  const spaceAfter = afterCursor.indexOf(' ');
  const wordEnd = spaceAfter === -1 ? text.length : cursorPos + spaceAfter;
  const word = text.slice(wordStart, wordEnd);
  return { word, wordStart, wordEnd };
}

/**
 * 在文本的 [start, end) 区间替换为 replacement，返回新文本和新光标位置
 */
function replaceWord(text: string, start: number, end: number, replacement: string): { newText: string; newCursor: number } {
  const newText = text.slice(0, start) + replacement + text.slice(end);
  const newCursor = start + replacement.length;
  return { newText, newCursor };
}

/**
 * 构建某字段快捷筛选片段：同一组（同一 field）内多个选中值用 OR 组合（括号内），
 * 单个值直接 field:value。
 * 例如：['api','pv'] -> 'tags.type:(api OR pv)'；['api'] -> 'tags.type:api'
 */
function buildQuickFilterFragment(field: string, values: string[]): string {
  if (!values.length) return '';
  const parts = values.map((v) => (v.includes(' ') ? `"${v}"` : v));
  if (parts.length === 1) return `${field}:${parts[0]}`;
  return `${field}:(${parts.join(' OR ')})`;
}

/**
 * 从 query 中移除指定字段的所有快捷筛选条件（含组内 OR 括号形式与单值形式），
 * 并清理残留的孤立连接词（AND/OR），返回净化后的 query。
 */
function stripQuickFilterField(query: string, field: string): string {
  const esc = field.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  let q = query;
  // 移除非开头的 " AND field:..." / " OR field:..." 片段
  q = q.replace(new RegExp(`\\s+(?:AND|OR)\\s+(?:${esc}:\\([^)]*\\)|${esc}:"[^"]*"|${esc}:\\S+)`, 'g'), '');
  // 移除开头的片段
  q = q.replace(new RegExp(`^(?:${esc}:\\([^)]*\\)|${esc}:"[^"]*"|${esc}:\\S+)\\s*`, ''), '');
  // 清理因移除片段残留的开头连接词
  q = q.replace(/^(?:\s*AND\s+|\s*OR\s+)/, '');
  return q.trim();
}

/**
 * 将某个字段的快捷筛选片段拼接回 query（非开头时以 AND 连接，组与组之间为 AND）
 */
function joinQuickFilter(query: string, fragment: string): string {
  if (!fragment) return query;
  return query ? `${query} AND ${fragment}` : fragment;
}

/**
 * 分析光标前的所有词，推断当前应该展示哪个步骤
 *
 * 顺序规则：field → operator → value → logical
 *
 * 分析最后一个完整词（光标前，不含当前正在输入的词）：
 *   - 空（没有前置词）→ field
 *   - 是逻辑操作符（AND/OR/NOT）→ field
 *   - 包含 : 或 = 且操作符后有值（如 level:error）→ logical
 *   - 包含 : 或 = 且操作符后无值（如 level: 或 level:）→ value
 *   - 是纯字段名（匹配 allFields）→ operator
 *   - 其他（不匹配字段，也不含操作符）→ logical
 */
function inferStepFromContext(
  beforeText: string, // 光标前去掉当前词的文本（即 text.slice(0, wordStart)）
  allFields: FieldNameItem[],
): {
  step: StepEx;
  selectedField: string;
  selectedOperator: Operator | null;
  filterText: string;
} {
  const trimmed = beforeText.trim();

  // 没有前置内容，展示字段列表
  if (!trimmed) {
    return { step: 'field', selectedField: '', selectedOperator: null, filterText: '' };
  }

  // 取最后一个完整词
  const words = trimmed.split(/\s+/);
  const lastWord = words[words.length - 1];

  // 最后一个词是逻辑操作符，展示字段列表
  const isLogical = LOGICAL_OPERATORS.some((o) => o.value === lastWord.toUpperCase());
  if (isLogical) {
    return { step: 'field', selectedField: '', selectedOperator: null, filterText: '' };
  }

  // 最后一个词包含操作符（如 level: 或 level:error 或 level=debug）
  const opMatch = lastWord.match(/^([^:=]+)([:=][*]?)(.*)?$/);
  if (opMatch) {
    const field = opMatch[1];
    const op = OPERATORS.find((o) => o.value === opMatch[2]) ?? null;
    const val = opMatch[3] ?? '';

    if (val) {
      // 操作符后有值（如 level:error），说明这个条件已完整，展示逻辑操作符
      return { step: 'logical', selectedField: field, selectedOperator: op, filterText: '' };
    } else {
      // 操作符后无值（如 level: 或 level=），展示值列表
      return { step: 'value', selectedField: field, selectedOperator: op, filterText: '' };
    }
  }

  // 最后一个词匹配字段名，展示操作符列表
  const matchesField = allFields.some((f) => f.value.toLowerCase() === lastWord.toLowerCase());
  if (matchesField) {
    return { step: 'operator', selectedField: lastWord, selectedOperator: null, filterText: '' };
  }

  // 其他情况（值不匹配字段，前面已有内容），展示逻辑操作符
  return { step: 'logical', selectedField: '', selectedOperator: null, filterText: '' };
}

// ─── useQueryBuilder hook ─────────────────────────────────────────────────────

export const LOGICAL_OPERATORS: Operator[] = [
  { label: 'AND', value: 'AND', desc: '逻辑与', needValue: false },
  { label: 'OR', value: 'OR', desc: '逻辑或', needValue: false },
  { label: 'NOT', value: 'NOT', desc: '逻辑非', needValue: false },
];

export interface UseQueryBuilderOptions {
  allFields: FieldNameItem[];
  getFieldValuesAsync: (fieldName: string, filterText?: string, withExecutedQuery?: boolean) => Promise<{ value: string; hits: number }[]>;
}

type StepEx = Step | 'logical';

export interface UseQueryBuilderReturn {
  step: StepEx;
  selectedField: string;
  filterText: string;
  fieldValues: { value: string; hits: number }[];
  valuesLoading: boolean;
  activeIndex: number;
  setActiveIndex: (idx: number) => void;
  currentList: { label: string; sub: string }[];
  confirmItem: (label: string) => string | null;
  goBack: () => void;
  reset: () => void;
  handleKeyDown: (e: React.KeyboardEvent<HTMLTextAreaElement>, onConfirm: (text: string) => void) => void;
  /** 根据完整 query 和光标位置更新内部状态 */
  updateFromInput: (query: string, cursorPos: number) => void;
}

export function useQueryBuilder({ allFields, getFieldValuesAsync }: UseQueryBuilderOptions): UseQueryBuilderReturn {
  const [step, setStep] = useState<StepEx>('field');
  const [selectedField, setSelectedField] = useState<string>('');
  const [selectedOperator, setSelectedOperator] = useState<Operator | null>(null);
  const [filterText, setFilterText] = useState('');
  const [fieldValues, setFieldValues] = useState<{ value: string; hits: number }[]>([]);
  const [valuesLoading, setValuesLoading] = useState(false);
  const [activeIndex, setActiveIndex] = useState(-1);

  const debounceTimer = useRef<number>();

  const filteredFields = useMemo(() => {
    if (!filterText) return allFields;
    const lower = filterText.toLowerCase();
    return allFields.filter((f) => f.value.toLowerCase().includes(lower));
  }, [allFields, filterText]);

  const currentList = useMemo(() => {
    if (step === 'field') return filteredFields.map((f) => ({ label: f.value, sub: String(f.hits) }));
    if (step === 'operator') return OPERATORS.map((o) => ({ label: o.label, sub: o.desc }));
    if (step === 'logical') return LOGICAL_OPERATORS.map((o) => ({ label: o.label, sub: o.desc }));
    return fieldValues.map((v) => ({ label: v.value, sub: String(v.hits) }));
  }, [step, filteredFields, fieldValues]);

  const loadFieldValues = useCallback(
    async (text: string) => {
      if (!selectedField) return;
      setValuesLoading(true);
      try {
        const vals = await getFieldValuesAsync(selectedField, text || undefined, false);
        setFieldValues(vals);
      } finally {
        setValuesLoading(false);
      }
    },
    [selectedField, getFieldValuesAsync],
  );

  useEffect(() => {
    if (step === 'value') {
      loadFieldValues(filterText);
    }
  }, [step]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (step !== 'value') return;
    window.clearTimeout(debounceTimer.current);
    debounceTimer.current = window.setTimeout(() => {
      loadFieldValues(filterText);
    }, 300);
    return () => window.clearTimeout(debounceTimer.current);
  }, [filterText, step]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    setActiveIndex(-1);
  }, [step, filteredFields, fieldValues]);

  /**
   * 根据完整 query 和光标位置，分析上下文，更新内部步骤和过滤文本
   *
   * 两种情况：
   * A. 当前词非空（用户正在输入）：
   *    - 当前词包含操作符（如 level:er）→ step=value，filterText=er
   *    - 当前词是逻辑操作符前缀（如 AN）→ step=logical，filterText=AN
   *    - 当前词匹配字段名 → step=field，filterText=当前词
   *    - 其他 → 根据前置上下文推断（可能是值，展示 logical）
   *
   * B. 当前词为空（用户刚输入空格）：
   *    - 根据光标前最后一个完整词推断下一步
   */
  const updateFromInput = useCallback(
    (query: string, cursorPos: number) => {
      const { word, wordStart } = extractCurrentWord(query, cursorPos);
      const beforeText = query.slice(0, wordStart);

      // ── 情况 A：当前词非空，用户正在输入 ──────────────────────────────
      if (word) {
        // A1. 当前词包含操作符（如 level:er、level=de）
        const opMatch = word.match(/^([^:=]+)([:=][*]?)(.*)?$/);
        if (opMatch) {
          const field = opMatch[1];
          const op = OPERATORS.find((o) => o.value === opMatch[2]) ?? null;
          const val = opMatch[3] ?? '';
          setSelectedField(field);
          setSelectedOperator(op);
          setFilterText(val);
          setStep('value');
          return;
        }

        // A2. 当前词是逻辑操作符的前缀（如 AN、OR、NO）
        const upperWord = word.toUpperCase();
        const isLogicalPrefix = LOGICAL_OPERATORS.some((o) => o.value.startsWith(upperWord));
        if (isLogicalPrefix) {
          setSelectedField('');
          setSelectedOperator(null);
          setFilterText(word);
          setStep('logical');
          return;
        }

        // A3. 当前词匹配字段名（过滤字段列表）
        const matchesField = allFields.some((f) => f.value.toLowerCase().includes(word.toLowerCase()));
        if (matchesField) {
          setSelectedField('');
          setSelectedOperator(null);
          setFilterText(word);
          setStep('field');
          return;
        }

        // A4. 其他情况：根据前置上下文推断
        // 如果前面有 field:op 结构，说明当前词是值，展示 logical
        // 如果前面没有内容，展示 field
        if (!beforeText.trim()) {
          setSelectedField('');
          setSelectedOperator(null);
          setFilterText(word);
          setStep('field');
        } else {
          setSelectedField('');
          setSelectedOperator(null);
          setFilterText(word);
          setStep('logical');
        }
        return;
      }

      // ── 情况 B：当前词为空，用户刚输入空格，根据前置上下文推断 ──────────
      const inferred = inferStepFromContext(beforeText, allFields);
      setSelectedField(inferred.selectedField);
      setSelectedOperator(inferred.selectedOperator);
      setFilterText(inferred.filterText);
      setStep(inferred.step);
    },
    [allFields],
  );

  /**
   * 选中列表项，返回应该替换当前词的文本片段
   * 注意：这里只返回"当前词位置应该放什么"，不包含前面已有的内容
   */
  const confirmItem = useCallback(
    (label: string): string | null => {
      if (step === 'logical') {
        setStep('field');
        setSelectedField('');
        setSelectedOperator(null);
        setFilterText('');
        return `${label} `;
      }

      if (step === 'field') {
        setSelectedField(label);
        setFilterText('');
        setStep('operator');
        return label;
      }

      if (step === 'operator') {
        const op = OPERATORS.find((o) => o.label === label)!;
        setSelectedOperator(op);

        if (!op.needValue) {
          if (op.value === 'AND' || op.value === 'OR' || op.value === 'NOT') {
            return `${label} `;
          }
          return `${selectedField}${op.value} `;
        }

        setFilterText('');
        setStep('value');
        return `${selectedField}${op.value}`;
      }

      if (step === 'value') {
        const needsQuote = label.includes(' ');
        const quotedVal = needsQuote ? `"${label}"` : label;
        // 不在这里 setStep，让 handleConfirmText 写入新 query 后调用 updateFromInput 重新推断
        // 新 query 末尾有空格，inferStepFromContext 会正确推断为 logical
        return `${selectedField}${selectedOperator?.value ?? ''}${quotedVal} `;
      }

      return null;
    },
    [step, selectedField, selectedOperator],
  );

  const goBack = useCallback(() => {
    if (step === 'value') {
      setStep('operator');
      setFilterText('');
    } else if (step === 'operator') {
      setStep('field');
      setSelectedField('');
      setFilterText('');
    }
  }, [step]);

  const reset = useCallback(() => {
    setStep('field');
    setSelectedField('');
    setSelectedOperator(null);
    setFilterText('');
    setFieldValues([]);
    setActiveIndex(0);
  }, []);

  const handleKeyDown = useCallback(
    (e: React.KeyboardEvent<HTMLTextAreaElement>, onConfirm: (text: string) => void) => {
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        setActiveIndex((i) => Math.min(i + 1, currentList.length - 1));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setActiveIndex((i) => Math.max(i - 1, 0));
      } else if (e.key === 'Enter') {
        e.preventDefault();
        if (activeIndex >= 0 && currentList[activeIndex]) {
          const text = confirmItem(currentList[activeIndex].label);
          if (text !== null) onConfirm(text);
        }
      }
    },
    [currentList, activeIndex, confirmItem],
  );

  return {
    step: step as StepEx,
    selectedField,
    filterText,
    fieldValues,
    valuesLoading,
    activeIndex,
    setActiveIndex,
    currentList,
    confirmItem,
    goBack,
    reset,
    handleKeyDown,
    updateFromInput,
  };
}

// ─── QueryBuilder 组件 ────────────────────────────────────────────────────────

export interface QueryBuilderProps {
  query: string;
  onQueryChange: (query: string) => void;
  onSearch: () => void;
  placeholder?: string;
  allFields?: FieldNameItem[];
  getFieldValuesAsync?: (fieldName: string, filterText?: string, withExecutedQuery?: boolean) => Promise<{ value: string; hits: number }[]>;
  className?: string;
  /** 前端监控快捷筛选配置（feType=frontend 时传入，在面板中展示） */
  quickFilters?: IQuickFilterGroup[];
  /** 历史搜索记录 */
  history?: string[];
  /** 点击历史记录回调 */
  onHistorySelect?: (query: string) => void;
}

const QueryBuilder: React.FC<QueryBuilderProps> = ({
  query,
  onQueryChange,
  onSearch,
  placeholder = '输入查询语句，例如: severity:ERROR，按 Enter 查询',
  allFields = [],
  getFieldValuesAsync,
  className,
  quickFilters,
  history = [],
  onHistorySelect,
}) => {
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [inputWidth, setInputWidth] = useState<number>(0);
  // 面板最大高度：根据输入框位置 + 最近可滚动祖先 + 视口高度动态计算，避免遮挡下方内容
  const [panelMaxHeight, setPanelMaxHeight] = useState<number>(480);
  const textareaRef = useRef<HTMLTextAreaElement>(null) as React.MutableRefObject<any>;
  const wrapperRef = useRef<HTMLDivElement>(null);
  const listRef = useRef<HTMLDivElement>(null);

  // 记录光标位置
  const cursorPosRef = useRef<number>(0);

  // 动态监听 Input 宽度
  useEffect(() => {
    const el = wrapperRef.current;
    if (!el) return;
    setInputWidth(el.offsetWidth);
    const observer = new ResizeObserver((entries) => {
      setInputWidth(entries[0].contentRect.width);
    });
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  // 计算面板最大高度：
  // - 面板顶部 = 输入框底部 + 12px（Antd Popover 实际视觉间距，含 arrow 占位偏移）
  // - 面板可用底边 = min(视口底部, 最近可滚动祖先的底部) - 24px 底部安全边距
  // - 结果夹在 [120, 520] 之间；下限低是为了矮屏也不溢出遮挡
  // 数值说明：Popover gap 与底部边距经过实测校准（680 视口下面板需 ≤ 380px 才不遮挡）
  const calcPanelMaxHeight = useCallback(() => {
    const el = wrapperRef.current;
    if (!el) return;
    const rect = el.getBoundingClientRect();
    const panelTop = rect.bottom + 12; // Popover 视觉间距（含 arrow 占位）

    // 向上找最近的可滚动祖先，取其底部作为可视下界（避免被外层滚动容器裁掉/溢出）
    let scrollableBottom = window.innerHeight;
    let node: HTMLElement | null = el.parentElement;
    while (node && node !== document.body) {
      const style = window.getComputedStyle(node);
      const overflowY = style.overflowY;
      if ((overflowY === 'auto' || overflowY === 'scroll') && node.scrollHeight > node.clientHeight) {
        scrollableBottom = Math.min(scrollableBottom, node.getBoundingClientRect().bottom);
        break;
      }
      node = node.parentElement;
    }

    const available = scrollableBottom - panelTop - 24;
    setPanelMaxHeight(Math.max(120, Math.min(available, 520)));
  }, []);

  // 面板打开时算一次；窗口 resize / 外层 scroll 时重算
  useEffect(() => {
    if (!dropdownOpen) return;
    calcPanelMaxHeight();
    window.addEventListener('resize', calcPanelMaxHeight);
    window.addEventListener('scroll', calcPanelMaxHeight, true);
    return () => {
      window.removeEventListener('resize', calcPanelMaxHeight);
      window.removeEventListener('scroll', calcPanelMaxHeight, true);
    };
  }, [dropdownOpen, calcPanelMaxHeight]);

  const qb = useQueryBuilder({
    allFields,
    getFieldValuesAsync: getFieldValuesAsync ?? (() => Promise.resolve([])),
  });

  // 滚动到激活项
  useEffect(() => {
    const el = listRef.current?.querySelector(`[data-idx="${qb.activeIndex}"]`) as HTMLElement;
    el?.scrollIntoView({ block: 'nearest' });
  }, [qb.activeIndex]);

  const closeDropdown = useCallback(() => {
    setDropdownOpen(false);
    qb.reset();
  }, [qb]);

  // 点击面板与输入框之外的区域时收起下拉。
  // 仅靠 textarea 的 onBlur 不可靠：焦点一旦转移到 popover 内的 checkbox 等元素，
  // 再点外部时 textarea 不会再触发 blur，导致面板无法关闭。
  useEffect(() => {
    if (!dropdownOpen) return;
    const onDocMouseDown = (e: MouseEvent) => {
      const target = e.target as HTMLElement;
      // 浮层已通过 getPopupContainer 渲染进 wrapper，wrapperRef 同时覆盖输入框与面板区域
      if (wrapperRef.current?.contains(target)) return;
      closeDropdown();
    };
    document.addEventListener('mousedown', onDocMouseDown);
    return () => document.removeEventListener('mousedown', onDocMouseDown);
  }, [dropdownOpen, closeDropdown]);

  // 判断某个 field:value 是否已存在于当前 query（支持组内 OR 括号形式，用于快捷筛选高亮）
  const isFilterActive = useCallback(
    (field: string, value: string) => {
      const esc = field.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      // 组内 OR 括号形式：field:(v1 OR v2 OR ...)
      const groupMatch = query.match(new RegExp(`${esc}:\\(([^)]*)\\)`));
      if (groupMatch) {
        const inner = groupMatch[1];
        const selectedVals = inner.split(/\s+OR\s+/).map((s) => s.replace(/^"|"$/g, '').trim());
        return selectedVals.includes(value);
      }
      // 单值形式：field:value
      const fragment = `${field}:${value.includes(' ') ? `"${value}"` : value}`;
      return query.includes(fragment);
    },
    [query],
  );

  /**
   * 将选中的文本片段替换到 Input 当前词的位置
   *
   * 关键规则：
   * - step=field/operator/value 时：confirmItem 返回的文本已包含完整的词（如 "level:"），
   *   直接替换当前词即可
   * - step=logical 时：当前词是值（如 "123"），confirmItem 返回 "AND "，
   *   需要保留当前词，在其后追加逻辑操作符
   * - step=logical 且当前词为空时：直接插入逻辑操作符
   */
  const handleConfirmText = useCallback(
    (text: string) => {
      const cursorPos = cursorPosRef.current;
      const { word, wordStart, wordEnd } = extractCurrentWord(query, cursorPos);

      // 记录调用前的步骤，用于后续判断是否需要重新推断
      const prevStep = qb.step;

      // logical 步骤下的当前词处理：
      // - 当前词是逻辑操作符前缀（如 "an" → 选中 AND）：直接替换成操作符
      // - 当前词是值（如 "123" 后面选 AND）：保留当前词，在其后追加操作符
      // - 当前词为空：直接插入操作符
      const upperWord = word.toUpperCase();
      const isLogicalPrefix = word && LOGICAL_OPERATORS.some((o) => o.value.startsWith(upperWord));
      const finalText = qb.step === 'logical' && word && !isLogicalPrefix ? `${word} ${text}` : text;

      const { newText, newCursor } = replaceWord(query, wordStart, wordEnd, finalText);
      onQueryChange(newText);

      // 同步更新 cursorPosRef，确保下次选列表项时基于正确的光标位置
      cursorPosRef.current = newCursor;

      // 只有选完 value 后才需要重新推断步骤（推断为 logical）
      // 其他步骤（field→operator、operator→value、logical→field）由 confirmItem 自己管理 step
      if (prevStep === 'value') {
        qb.updateFromInput(newText, newCursor);
      }

      setTimeout(() => {
        const el = textareaRef.current;
        if (el) {
          el?.setSelectionRange && el?.setSelectionRange(newCursor, newCursor);
          el?.focus();
        }
      }, 0);
    },
    [query, onQueryChange, qb.step, qb.updateFromInput],
  );

  const handleFocus = () => {
    if (getFieldValuesAsync) setDropdownOpen(true);
  };

  const handleBlur = () => {
    setTimeout(() => {
      const active = document.activeElement;
      // 浮层渲染在 wrapper 内，点击面板元素（如 Checkbox）时 activeElement 仍在 wrapper 内，不关闭
      if (wrapperRef.current?.contains(active as HTMLElement)) return;
      closeDropdown();
    }, 150);
  };

  const handleChange = (e: React.ChangeEvent<HTMLTextAreaElement>) => {
    const val = e.target.value;
    const cursor = e.target.selectionStart ?? val.length;
    cursorPosRef.current = cursor;

    // Input 始终是主体，直接更新 query
    onQueryChange(val);

    // 同步更新下拉面板的过滤状态
    if (getFieldValuesAsync) {
      qb.updateFromInput(val, cursor);
      setDropdownOpen(true);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    // 更新光标位置
    const el = e.currentTarget;
    cursorPosRef.current = el.selectionStart ?? 0;

    if (dropdownOpen && getFieldValuesAsync) {
      if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
        qb.handleKeyDown(e, handleConfirmText);
        return;
      }
      if (e.key === 'Enter') {
        // 有选中项时，交给 qb 处理（确认选中）
        if (qb.activeIndex >= 0) {
          qb.handleKeyDown(e, handleConfirmText);
          return;
        }
        // 没有选中项时，触发搜索
      }
      if (e.key === 'Escape') {
        closeDropdown();
        return;
      }
    }

    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      closeDropdown();
      onSearch();
    }
  };

  // ── 面板内容 ──────────────────────────────────────────────────────────────
  const panelContent = getFieldValuesAsync ? (
    <div
      className={styles.panel}
      style={{
        ...(inputWidth ? { width: inputWidth } : null),
        maxHeight: panelMaxHeight,
      }}
    >
      <div className={styles.panelLeft}>
        <div className={styles.listWrap} ref={listRef}>
          {qb.step === 'field' && <div className={styles.sectionTitle}>字段</div>}
          {qb.step === 'logical' && <div className={styles.sectionTitle}>逻辑操作符</div>}
          {qb.valuesLoading ? (
            <div className={styles.loading}>加载中...</div>
          ) : qb.currentList.length === 0 ? (
            <div className={styles.empty}>暂无数据</div>
          ) : (
            qb.currentList.map((item, idx) => (
              <div
                key={item.label}
                data-idx={idx}
                className={`${styles.listItem} ${idx === qb.activeIndex ? styles.active : ''}`}
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => {
                  const text = qb.confirmItem(item.label);
                  if (text !== null) handleConfirmText(text);
                }}
              >
                <span className={styles.itemLabel}>{item.label}</span>
                {item.sub && <span className={styles.itemSub}>{item.sub}</span>}
              </div>
            ))
          )}
        </div>

        {/* 历史搜索记录：仅在选择字段阶段展示在字段列表下方 */}
        {qb.step === 'field' && history.length > 0 && (
          <div className={styles.history}>
            <div className={styles.historyTitle}>
              <span>历史搜索记录</span>
              <span className={styles.historyCount}>{history.length}</span>
            </div>
            <div className={styles.historyList}>
              {history.map((h) => (
                <div
                  key={h}
                  className={styles.historyItem}
                  title={h}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => {
                    onHistorySelect?.(h);
                    closeDropdown();
                  }}
                >
                  <HistoryOutlined className={styles.historyIcon} />
                  <span className={styles.historyText}>{h}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        <div className={styles.footer}>
          <span>
            <kbd>↑↓</kbd> 移动光标
          </span>
          <span>
            <kbd>↵</kbd> 确认结果
          </span>
          <span>
            <kbd>esc</kbd> 退出搜索
          </span>
        </div>
      </div>

      {/* 快捷筛选中栏（仅前端监控）：字段列表右侧、语法说明左侧 */}
      {quickFilters && quickFilters.length > 0 && (
        <div className={styles.quickFilters}>
          <div className={styles.quickFiltersTitle}>快捷筛选</div>
          <div className={styles.quickFilterGroups}>
            {quickFilters.map((group) => {
              const selected = group.values.filter((item) => isFilterActive(group.field, item.value)).map((item) => item.value);
              return (
                <div className={styles.quickFilterGroup} key={group.field}>
                  <span className={styles.quickFilterLabel}>{group.label}：</span>
                  <Checkbox.Group
                    className={styles.quickFilterTags}
                    value={selected}
                    onChange={(vals) => {
                      const next = vals as string[];
                      // 整组重算：从 query 中移除该字段已有条件，再按选中值拼回组内 OR 片段
                      const stripped = stripQuickFilterField(query, group.field);
                      const fragment = buildQuickFilterFragment(group.field, next);
                      onQueryChange(joinQuickFilter(stripped, fragment));
                    }}
                  >
                    {group.values.map((item) => (
                      <Checkbox key={item.value} value={item.value} className={styles.quickFilterCheckbox}>
                        {item.label}
                      </Checkbox>
                    ))}
                  </Checkbox.Group>
                </div>
              );
            })}
          </div>
        </div>
      )}

      <div className={styles.panelRight}>
        <div className={styles.syntaxTitle}>语法说明</div>
        <div className={styles.syntaxSubtitle}>
          <span>例如：</span>
          <a className={styles.syntaxLink} target='_blank' rel='noopener noreferrer' href='https://docs.victoriametrics.com/victorialogs/logsql/'>
            查看更多检索语法
          </a>
        </div>
        <ul className={styles.syntaxList}>
          {SYNTAX_EXAMPLES.map((s) => (
            <li key={s.label}>
              <span className={styles.syntaxLabel}>{s.label}：</span>
              <code className={styles.syntaxCode}>{s.example}</code>
            </li>
          ))}
        </ul>
        <div className={styles.syntaxTip}>检索语句用空格连接视为"与"逻辑，查看更多检索语法</div>
      </div>
    </div>
  ) : null;

  return (
    <div className={`${styles.wrapper}${className ? ` ${className}` : ''}`} ref={wrapperRef}>
      <Popover
        open={dropdownOpen}
        trigger={[]}
        placement='bottomLeft'
        overlayClassName='query-builder-pop'
        overlayInnerStyle={{ padding: 0 }}
        getPopupContainer={() => wrapperRef.current || document.body}
        content={panelContent}
      >
        <Input.TextArea
          ref={textareaRef}
          className={styles.queryInput}
          placeholder={placeholder}
          value={query}
          onChange={handleChange}
          onKeyDown={handleKeyDown}
          onFocus={handleFocus}
          onBlur={handleBlur}
          autoSize={{ minRows: 1, maxRows: 4 }}
        />
      </Popover>
    </div>
  );
};

export default QueryBuilder;
