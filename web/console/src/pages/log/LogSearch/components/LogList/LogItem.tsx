import React, { useCallback, forwardRef, useState, useMemo, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { Button, Space, Dropdown, Modal, Tag } from 'antd';
import {
  RightOutlined,
  DownOutlined,
  MoreOutlined,
  CopyOutlined,
  LinkOutlined,
  FilterOutlined,
  CodeOutlined,
  UserOutlined,
  StopOutlined,
} from '@ant-design/icons';
import type { MenuProps } from 'antd';
import { LogEntry } from '../../types';
import { LOG_LEVEL_COLORS, FRONTEND_SEVERITY_COLORS, SPECIAL_FIELDS, HIDDEN_FIELDS } from '../../constants';
import { highlightText, highlightField, copyToClipboard, formatTime } from '../../utils';
import { updateCurrentUrlWithParams } from '@/utils';
import { FRONTEND_QUICK_FILTERS } from '../QueryBuilder';
import styles from './LogItem.module.less';

/** 前端日志 severity -> 中文 label 映射（复用 QueryBuilder 的 FRONTEND_QUICK_FILTERS，保证单一数据源） */
const FRONTEND_SEVERITY_LABELS: Record<string, string> = (() => {
  const group = FRONTEND_QUICK_FILTERS.find((g) => g.field === 'severity');
  const map: Record<string, string> = {};
  group?.values.forEach((item) => {
    map[item.value] = item.label;
  });
  return map;
})();

/** 前端日志 tags.type -> 中文 label 映射（复用 QueryBuilder 的 FRONTEND_QUICK_FILTERS，保证单一数据源） */
const FRONTEND_TYPE_LABELS: Record<string, string> = (() => {
  const group = FRONTEND_QUICK_FILTERS.find((g) => g.field === 'tags.type');
  const map: Record<string, string> = {};
  group?.values.forEach((item) => {
    map[item.value] = item.label;
  });
  return map;
})();

/** 长文本字段：内容超过阈值时截断展示，点"更多"查看完整内容 */
const LONG_TEXT_FIELDS = ['_msg', 'tags.data', 'gen_ai.input-messages'];

/** 长文本字段的截断长度 */
const LONG_TEXT_TRUNCATE_LENGTH = 1000;

interface LogItemProps {
  log: LogEntry;
  index: number;
  /** 收起时显示的字段列表 */
  selectedFields: string[];
  /** 高亮关键词 */
  keywords: string[];
  /** 按字段隔离的关键词映射（field -> values[]），用于精确高亮对应字段的 value */
  keywordMap: Record<string, string[]>;
  /** 是否展开（受控） */
  expanded: boolean;
  /** 展开状态变化回调 */
  onExpandChange: (expanded: boolean) => void;
  /** 查看上下文回调 (Phase 7 实现) */
  onViewContext?: (log: LogEntry) => void;
  /** 查看 Trace 回调 (Phase 7 实现) */
  onViewTrace?: (traceId: string) => void;
  /** 查看 Session 回调：点击 Session 标签时触发，传入 session.id */
  onViewSession?: (sessionId: string) => void;
  /** 查看全链路日志回调 */
  onViewFullLinkLogs?: (traceId: string, logTime?: string) => void;
  showTraceTag?: boolean;
  showSessionTag?: boolean;
  /** 添加过滤条件回调 */
  onAddFilter?: (field: string, value: string) => void;
  /** 从本次检索中排除回调 */
  onExcludeFilter?: (field: string, value: string) => void;
  showOperation?: boolean;
  style?: React.CSSProperties;
  /** 前端/后端日志区分：frontend 为前端监控，severity 颜色按 FRONTEND_SEVERITY_COLORS 区分 */
  feType?: 'frontend' | 'backend';
}

/** 不需要高亮的字段 */
const NO_HIGHLIGHT_FIELDS = [SPECIAL_FIELDS.TIME, '_stream_id', '_stream'];

/** 弹窗内数据块样式 */
const modalBlockStyle: React.CSSProperties = {
  maxHeight: '40vh',
  overflow: 'auto',
  whiteSpace: 'pre-wrap',
  wordBreak: 'break-all',
  fontFamily: 'Consolas, Menlo, Monaco, Courier New, monospace',
  background: '#f6f8fa',
  border: '1px solid #e8e8e8',
  borderRadius: 4,
  padding: 12,
};

/** 弹窗内数据块标题样式 */
const modalBlockLabelStyle: React.CSSProperties = {
  fontSize: 13,
  fontWeight: 600,
  color: 'rgba(0,0,0,0.65)',
  margin: '8px 0 6px',
};

interface FrontendDetailField {
  key: string;
  fallbackKeys?: string[];
  span?: 1 | 2;
  link?: boolean;
  copyable?: boolean;
}

interface FrontendDetailGroup {
  title: string;
  rows: FrontendDetailField[][];
}

const FRONTEND_DETAIL_GROUPS: FrontendDetailGroup[] = [
  {
    title: '事件基础信息',
    rows: [
      [{ key: 'tags.level', fallbackKeys: ['level', SPECIAL_FIELDS.SEVERITY] }, { key: 'severity' }],
      [{ key: 'service.name' }, { key: 'service.namespace' }],
      [{ key: 'tags.plugin' }, { key: 'tags.type' }],
      [{ key: '_time', fallbackKeys: [SPECIAL_FIELDS.TIME] }, { key: 'platform' }],
      [{ key: 'scope.name' }, { key: 'scope.version' }],
    ],
  },
  {
    title: 'aegisSDK信息',
    rows: [
      [{ key: 'tags.aegis.scheme' }, { key: 'tags.aegis.version' }],
      [{ key: 'tags.scheme' }, { key: 'tags.aegisv2_goto' }],
    ],
  },
  {
    title: '设备信息',
    rows: [
      [{ key: 'tags.aegisv2_userAgent', span: 2 }],
      [{ key: 'tags.brand' }, { key: 'tags.browser' }],
      [{ key: 'tags.browserVersion' }, { key: 'tags.device' }],
      [{ key: 'tags.osVersion' }, { key: 'tags.platform' }],
      [{ key: 'tags.sr' }, { key: 'tags.vp' }],
    ],
  },
  {
    title: '接口请求',
    rows: [
      [{ key: 'tags.url', span: 2, link: true }],
      [{ key: 'tags.method' }, { key: 'tags.status' }],
      [{ key: 'tags.duration' }, { key: 'tags.ret' }],
      [{ key: 'tags.requestBy' }, { key: 'tags.requestType' }],
      [{ key: 'tags.requestTime' }, { key: 'tags.responseTime' }],
      [{ key: 'tags.connectTime' }, { key: 'tags.domainLookup' }],
      [{ key: 'tags.preHandleTime' }, { key: 'tags.tcpAndRequestGap' }],
      [{ key: 'tags.tlsTime' }, { key: 'tags.transferSize' }],
      [{ key: 'tags.isHttps' }, { key: 'tags.isErr' }],
      [{ key: 'network.protocol.name' }, { key: 'network.protocol.version' }],
      [{ key: 'tags.nextHopProtocol' }, { key: 'url.scheme' }],
      [{ key: 'tags.param', span: 2 }],
      [{ key: 'tags.urlQuery', span: 2 }],
      [{ key: 'tags.data', span: 2 }],
    ],
  },
  {
    title: 'IP与网络',
    rows: [[{ key: 'tags.ip' }, { key: 'tags.netType' }]],
  },
  {
    title: '页面 / 来源',
    rows: [[{ key: 'tags.from', span: 2, link: true }], [{ key: 'tags.referer', span: 2, link: true }], [{ key: 'tags.view', span: 2 }]],
  },
  {
    title: '用户身份',
    rows: [[{ key: 'tags.aid' }, { key: 'tags.uid' }]],
  },
  {
    title: 'Session与Trace',
    rows: [
      [
        { key: 'tags.session.id', copyable: true },
        { key: 'trace.sampled', fallbackKeys: ['tags.sampled'] },
      ],
      [{ key: 'tags.session', span: 2 }],
      [
        { key: 'tags.span', fallbackKeys: [SPECIAL_FIELDS.SPAN_ID], copyable: true },
        { key: 'tags.trace', fallbackKeys: [SPECIAL_FIELDS.TRACE_ID], copyable: true },
      ],
    ],
  },
  {
    title: '其他',
    rows: [],
  },
];

const FRONTEND_DETAIL_GROUP_FIELD_KEYS = new Set(
  FRONTEND_DETAIL_GROUPS.flatMap((group) => group.rows.flatMap((row) => row.flatMap((field) => [field.key, ...(field.fallbackKeys || [])]))),
);

const chunkFrontendDetailFields = (fields: FrontendDetailField[]): FrontendDetailField[][] => {
  const rows: FrontendDetailField[][] = [];
  for (let i = 0; i < fields.length; i += 2) {
    rows.push(fields.slice(i, i + 2));
  }
  return rows;
};

const LogItem = forwardRef<HTMLDivElement, LogItemProps>(
  (
    {
      log,
      index,
      selectedFields,
      keywords,
      keywordMap,
      expanded,
      onExpandChange,
      onViewContext,
      onViewTrace,
      onViewSession,
      onViewFullLinkLogs,
      showTraceTag = true,
      showSessionTag,
      onAddFilter,
      onExcludeFilter,
      showOperation = true,
      style,
      feType = 'backend',
    },
    ref,
  ) => {
    const [isModalOpen, setIsModalOpen] = React.useState(false);
    const [modalContent, setModalContent] = React.useState('');
    const [modalTitle, setModalTitle] = React.useState('完整内容');
    // 'full' = 完整内容；'json' = JSON 格式化（上原数据 / 下格式化结果）
    const [modalMode, setModalMode] = React.useState<'full' | 'json'>('full');
    // 弹窗内容对应的来源字段（用于弹窗内选中文本后“添加到本次检索”）
    const [modalField, setModalField] = React.useState('');
    const [formattedContent, setFormattedContent] = React.useState('');
    const [isDropdownOpen, setIsDropdownOpen] = React.useState(false);
    const [selectionMenu, setSelectionMenu] = useState<{
      visible: boolean;
      x: number;
      y: number;
      text: string;
      field: string;
    } | null>(null);
    // 记录当前触发菜单的 valueSpan 元素，用于判断是否点在了同一个字段上
    const activeValueElRef = React.useRef<HTMLElement | null>(null);

    const severity = log.severity || log[SPECIAL_FIELDS.SEVERITY];
    // 前端监控日志的 severity 取值与后端不同，需要按 FRONTEND_SEVERITY_COLORS 区分颜色
    const levelColor = severity
      ? feType === 'frontend'
        ? FRONTEND_SEVERITY_COLORS[severity] || FRONTEND_SEVERITY_COLORS[severity?.toUpperCase()]
        : LOG_LEVEL_COLORS[severity] || LOG_LEVEL_COLORS[severity?.toUpperCase()]
      : undefined;
    const traceId = log[SPECIAL_FIELDS.TRACE_ID];
    const traceSampled = (log as any)['trace.sampled'] === true && traceId;
    const sessionId = log['tags.session.id'];
    const frontendUid = log['tags.uid'];
    const frontendType = log['tags.type'];
    const isFrontendApi = feType === 'frontend' && (frontendType === 'api' || frontendType === 'sse');
    const isFrontendAssetsSpeed = feType === 'frontend' && frontendType === 'assets_speed';

    // 切换展开状态
    const toggleExpand = useCallback(() => {
      const selection = window.getSelection();
      if (selection && selection.toString().length > 0) {
        return;
      }
      onExpandChange(!expanded);
    }, [expanded, onExpandChange]);

    // 处理文本选择
    const handleMouseUp = useCallback((e: React.MouseEvent) => {
      const selection = window.getSelection();
      if (!selection || selection.toString().length === 0) {
        // 如果没有选中文本，且点击的不是菜单项，则关闭菜单
        // 注意：这里可能会与 Dropdown 的点击冲突，需要小心
        // 实际上 Dropdown 的遮罩或点击外部处理会负责关闭，这里主要处理“取消选择”的情况
        return;
      }

      const text = selection.toString();
      let node = selection.anchorNode;

      // 如果是文本节点，取其父元素
      if (node && node.nodeType === Node.TEXT_NODE) {
        node = node.parentElement;
      }

      // 使用 closest 查找最近的带 data-field 的元素
      const element = node instanceof Element ? node.closest('[data-field]') : null;
      let field = '';
      if (element) {
        field = element.getAttribute('data-field') || '';
      }

      // 如果 anchorNode 没找到，尝试 focusNode
      if (!field) {
        let focusNode = selection.focusNode;
        if (focusNode && focusNode.nodeType === Node.TEXT_NODE) {
          focusNode = focusNode.parentElement;
        }
        const focusElement = focusNode instanceof Element ? focusNode.closest('[data-field]') : null;
        if (focusElement) {
          field = focusElement.getAttribute('data-field') || '';
        }
      }

      if (field) {
        const range = selection.getRangeAt(0);
        const rect = range.getBoundingClientRect();
        if (element instanceof HTMLElement) {
          activeValueElRef.current = element;
        }
        setSelectionMenu({
          visible: true,
          x: rect.left + rect.width / 2,
          y: rect.bottom,
          text,
          field,
        });
      } else {
        activeValueElRef.current = null;
        setSelectionMenu(null);
      }
    }, []);

    // 弹窗（更多/完整内容）内选中文本后弹出复制 / JSON 格式化菜单
    const handleModalMouseUp = useCallback(
      (e: React.MouseEvent) => {
        const selection = window.getSelection();
        if (!selection || selection.toString().length === 0) return;

        const text = selection.toString();
        const range = selection.getRangeAt(0);
        const rect = range.getBoundingClientRect();
        activeValueElRef.current = null;
        setSelectionMenu({
          visible: true,
          x: rect.left + rect.width / 2,
          y: rect.bottom,
          text,
          field: modalField,
        });
      },
      [modalField],
    );

    // 监听全局点击以关闭选择菜单
    useEffect(() => {
      const handleClickOutside = (e: MouseEvent) => {
        const target = e.target as HTMLElement;
        // 点击菜单浮层自身时不关闭
        if (target.closest('.ant-dropdown')) {
          return;
        }
        // 只有点击“当前触发菜单的那个 valueSpan”时才不关闭；
        // 点其它任何区域（含其它字段、label、空白）都应收起菜单
        if (activeValueElRef.current && activeValueElRef.current.contains(target)) {
          return;
        }
        setSelectionMenu(null);
      };
      document.addEventListener('mousedown', handleClickOutside);
      return () => {
        document.removeEventListener('mousedown', handleClickOutside);
      };
    }, []);

    // 选中文本菜单项
    const selectionMenuItems: MenuProps['items'] = useMemo(
      () => [
        {
          key: 'copy',
          label: '复制',
          icon: <CopyOutlined />,
          onClick: () => {
            if (selectionMenu) {
              copyToClipboard(selectionMenu.text);
              setSelectionMenu(null);
              // 清除选择
              window.getSelection()?.removeAllRanges();
            }
          },
        },
        {
          key: 'addFilter',
          label: '添加到本次检索',
          icon: <FilterOutlined />,
          disabled: !selectionMenu?.field,
          onClick: () => {
            if (selectionMenu && onAddFilter && selectionMenu.field) {
              onAddFilter(selectionMenu.field, selectionMenu.text);
              setSelectionMenu(null);
              // 清除选择
              window.getSelection()?.removeAllRanges();
            }
          },
        },
        {
          key: 'excludeFilter',
          label: '从本次检索中排除',
          icon: <StopOutlined />,
          disabled: !selectionMenu?.field,
          onClick: () => {
            if (selectionMenu && onExcludeFilter && selectionMenu.field) {
              onExcludeFilter(selectionMenu.field, selectionMenu.text);
              setSelectionMenu(null);
              // 清除选择
              window.getSelection()?.removeAllRanges();
            }
          },
        },
        {
          key: 'jsonFormat',
          label: 'JSON 格式化',
          icon: <CodeOutlined />,
          onClick: () => {
            if (selectionMenu) {
              let formatted = selectionMenu.text;
              try {
                formatted = JSON.stringify(JSON.parse(selectionMenu.text), null, 2);
              } catch {
                // 非 JSON 文本，保持原样
              }
              setModalContent(selectionMenu.text);
              setFormattedContent(formatted);
              setModalMode('json');
              setModalTitle('JSON 格式化');
              // 记录来源字段，便于在弹窗内继续“添加到本次检索”
              setModalField(selectionMenu.field);
              setIsModalOpen(true);
              setSelectionMenu(null);
              // 清除选择
              window.getSelection()?.removeAllRanges();
            }
          },
        },
      ],
      [selectionMenu, onAddFilter, onExcludeFilter],
    );

    // 操作菜单
    const actionMenu: MenuProps['items'] = [
      {
        key: 'context',
        label: '查看上下文',
        onClick: ({ domEvent }) => {
          domEvent.stopPropagation();
          setIsDropdownOpen(false);
          onViewContext?.(log);
        },
      },
      ...(feType !== 'frontend'
        ? [
            {
              key: 'fullLink',
              label: '查看全链路日志',
              disabled: !traceId,
              onClick: ({ domEvent }: any) => {
                domEvent.stopPropagation();
                setIsDropdownOpen(false);
                if (traceId && onViewFullLinkLogs) {
                  onViewFullLinkLogs(traceId, log._time);
                }
              },
            },
          ]
        : []),
      {
        key: 'copy',
        label: '复制',
        onClick: ({ domEvent }) => {
          domEvent.stopPropagation();
          setIsDropdownOpen(false);
          copyToClipboard(typeof log._msg === 'object' ? JSON.stringify(log._msg) : String(log._msg || ''));
        },
      },
    ];

    // 渲染字段值（带高亮和特殊操作）
    const renderFieldValue = (field: string, value: any, inDetail = false) => {
      if (value == null) return '-';

      const strValue = typeof value === 'object' ? JSON.stringify(value) : String(value);

      // 前端日志的 severity 仅在摘要行展示为中文 label（原数据），详情区保持原始值
      if (feType === 'frontend' && field === SPECIAL_FIELDS.SEVERITY && !inDetail) {
        const label = FRONTEND_SEVERITY_LABELS[strValue] || FRONTEND_SEVERITY_LABELS[strValue?.toUpperCase()];
        return label ? `${label}（${strValue}）` : strValue;
      }

      // 前端日志的 tags.type 仅在摘要行展示为中文 label（原数据），详情区保持原始值
      if (feType === 'frontend' && field === 'tags.type' && !inDetail) {
        const label = FRONTEND_TYPE_LABELS[strValue];
        return label ? `${label}（${strValue}）` : strValue;
      }

      // 长文本字段（_msg / tags.data / gen_ai.input-messages）：超过阈值时截断并显示"更多"
      if (LONG_TEXT_FIELDS.includes(field) && strValue.length > LONG_TEXT_TRUNCATE_LENGTH) {
        const truncated = strValue.slice(0, LONG_TEXT_TRUNCATE_LENGTH);
        return (
          <span>
            {highlightField(truncated, '_msg', keywordMap)}
            ...{' '}
            <a
              onClick={(e) => {
                e.stopPropagation();
                setModalContent(strValue);
                setModalMode('full');
                setModalTitle('完整内容');
                setModalField(field);
                setIsModalOpen(true);
              }}
            >
              更多
            </a>
          </span>
        );
      }

      // traceId 特殊处理
      if (field === SPECIAL_FIELDS.TRACE_ID && value) {
        return (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, verticalAlign: 'bottom' }}>
            <span>{highlightField(strValue, field, keywordMap)}</span>
            <Button
              type='text'
              size='small'
              icon={<CopyOutlined />}
              onClick={(e) => {
                e.stopPropagation();
                copyToClipboard(strValue);
              }}
              style={{ padding: 0, height: 'auto', lineHeight: 1 }}
            />
          </span>
        );
      }

      // spanId 特殊处理
      if (field === SPECIAL_FIELDS.SPAN_ID && value) {
        return (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, verticalAlign: 'bottom' }}>
            <span>{highlightField(strValue, field, keywordMap)}</span>
            <Button
              type='text'
              size='small'
              icon={<CopyOutlined />}
              onClick={(e) => {
                e.stopPropagation();
                copyToClipboard(strValue);
              }}
              style={{ padding: 0, height: 'auto', lineHeight: 1 }}
            />
          </span>
        );
      }

      // STACK_TRACE 特殊处理
      if (field === SPECIAL_FIELDS.STACK_TRACE) {
        return (
          <span style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-all', display: 'block', fontFamily: 'monospace' }}>
            {highlightField(strValue, field, keywordMap)}
          </span>
        );
      }

      // 时间字段格式化
      if (field === SPECIAL_FIELDS.TIME) {
        return formatTime(strValue);
      }

      // 前端 API 的 tags.duration 追加 ms
      if (field === 'tags.duration') {
        return `${strValue}ms`;
      }

      // 普通字段带高亮（仅高亮该字段对应的关键词）
      return highlightField(strValue, field, keywordMap);
    };

    // 获取收起状态显示的字段值
    const getSummaryFieldValue = (field: string) => {
      const value = log[field];
      return renderFieldValue(field, value);
    };

    // 获取所有字段用于展开显示（过滤隐藏字段）
    const getAllFields = () => {
      return Object.entries(log).filter(
        ([key]) => !HIDDEN_FIELDS.includes(key as (typeof HIDDEN_FIELDS)[number]) && (!key.startsWith('_') || key === '_msg'),
      );
    };

    const getFrontendDetailFieldValue = (field: FrontendDetailField) => {
      const keys = [field.key, ...(field.fallbackKeys || [])];
      const matchedKey = keys.find((key) => log[key] !== undefined && log[key] !== null && log[key] !== '');
      return {
        dataKey: matchedKey || field.key,
        value: matchedKey ? log[matchedKey] : undefined,
      };
    };

    const getFrontendOtherRows = () => {
      const groupedKeys = new Set(FRONTEND_DETAIL_GROUP_FIELD_KEYS);
      return chunkFrontendDetailFields(
        getAllFields()
          .filter(([key]) => !groupedKeys.has(key) && key !== SPECIAL_FIELDS.MESSAGE && key !== 'message')
          .map(([key]) => ({ key })),
      );
    };

    const openSelectionMenu = (e: React.MouseEvent<HTMLElement>, field: string, value: any) => {
      e.stopPropagation();
      // 框选文本时，handleMouseUp 已正确读取选中内容并弹出菜单，
      // 这里直接返回，避免用整个字段值覆盖框选结果
      const selection = window.getSelection();
      if (selection && selection.toString().length > 0) {
        return;
      }
      const raw = typeof value === 'object' ? JSON.stringify(value) : String(value ?? '');
      activeValueElRef.current = e.currentTarget as HTMLElement;
      setSelectionMenu({ visible: true, x: e.clientX, y: e.clientY, text: raw, field });
    };

    const renderFrontendDetailValue = (field: FrontendDetailField) => {
      const { dataKey, value } = getFrontendDetailFieldValue(field);
      if (value === undefined || value === null || value === '') {
        return <span className={styles.emptyValue}>-</span>;
      }
      const strValue = typeof value === 'object' ? JSON.stringify(value) : String(value);
      const hasBuiltinCopy = dataKey === SPECIAL_FIELDS.TRACE_ID || dataKey === SPECIAL_FIELDS.SPAN_ID;
      const content =
        field.link && /^https?:\/\//.test(strValue) ? (
          <>
            <a href={strValue} target='_blank' rel='noreferrer' onClick={(e) => e.stopPropagation()} title='打开链接'>
              <LinkOutlined className={styles.frontendDetailLinkIcon} />
            </a>
            {highlightField(strValue, dataKey, keywordMap)}
          </>
        ) : (
          renderFieldValue(dataKey, value, true)
        );

      return (
        <span className={styles.valueSpan} title='单击可复制 / 检索 / 格式化' onClick={(e) => openSelectionMenu(e, dataKey, value)}>
          {content}
          {field.copyable && !hasBuiltinCopy && (
            <Button
              type='text'
              size='small'
              icon={<CopyOutlined />}
              className={styles.frontendDetailCopyBtn}
              onClick={(e) => {
                e.stopPropagation();
                copyToClipboard(strValue);
              }}
            />
          )}
        </span>
      );
    };

    const renderFrontendDetailCell = (field: FrontendDetailField) => {
      const { dataKey } = getFrontendDetailFieldValue(field);
      return (
        <React.Fragment key={field.key}>
          <div className={styles.frontendDetailFieldLabel}>{field.key}</div>
          <div className={styles.frontendDetailFieldValue} data-field={dataKey}>
            {renderFrontendDetailValue(field)}
          </div>
        </React.Fragment>
      );
    };

    const renderFrontendDetailGroup = (group: FrontendDetailGroup, rows: FrontendDetailField[][] = group.rows) => {
      if (!rows.length) return null;
      return (
        <div key={group.title} className={styles.frontendDetailGroup}>
          <div className={styles.frontendDetailGroupTitle}>{group.title}</div>
          <div className={styles.frontendDetailGroupContent}>
            {rows.map((row, rowIndex) => {
              const first = row[0];
              if (first?.span === 2 || row.length === 1) {
                return (
                  <div key={rowIndex} className={`${styles.frontendDetailRow} ${styles.frontendDetailRowSingle}`}>
                    {renderFrontendDetailCell(first)}
                  </div>
                );
              }
              return (
                <div key={rowIndex} className={styles.frontendDetailRow}>
                  {row.map(renderFrontendDetailCell)}
                </div>
              );
            })}
          </div>
        </div>
      );
    };

    const renderFrontendDetails = () => {
      const otherRows = getFrontendOtherRows();
      const message = log[SPECIAL_FIELDS.MESSAGE] ?? log.message;
      const showInterfaceRequestGroup = isFrontendApi || isFrontendAssetsSpeed;
      const groups = showInterfaceRequestGroup ? FRONTEND_DETAIL_GROUPS : FRONTEND_DETAIL_GROUPS.filter((group) => group.title !== '接口请求');
      return (
        <div className={styles.frontendDetails}>
          <div className={styles.frontendMessageRow}>
            <div className={styles.frontendMessageLabel}>message</div>
            <div className={styles.frontendMessageValue} data-field={SPECIAL_FIELDS.MESSAGE}>
              <span
                className={styles.valueSpan}
                title='单击可复制 / 检索 / 格式化'
                onClick={(e) => openSelectionMenu(e, SPECIAL_FIELDS.MESSAGE, message)}
              >
                {renderFieldValue(SPECIAL_FIELDS.MESSAGE, message, true)}
              </span>
            </div>
          </div>
          {groups.map((group) => {
            if (group.title === '其他') {
              return renderFrontendDetailGroup(group, [...group.rows, ...otherRows]);
            }
            return renderFrontendDetailGroup(group);
          })}
        </div>
      );
    };

    // 格式化时间前缀
    const timePrefix = formatTime(log[SPECIAL_FIELDS.TIME]);
    const timeMatch = timePrefix.match(/^(.+)(\.\d+)$/);
    const timeMain = timeMatch ? timeMatch[1] : timePrefix;
    const timeMs = timeMatch ? timeMatch[2] : '';

    // 过滤掉隐藏字段后的已选字段
    const visibleSelectedFields = useMemo(() => {
      let fields = selectedFields.filter((f) => {
        if (HIDDEN_FIELDS.includes(f as (typeof HIDDEN_FIELDS)[number])) return false;
        if (feType === 'frontend' && f === 'service.name') return false;
        return true;
      });

      // 前端 API 日志：追加 tags.url 和 tags.duration，并确保 tags.status 在 tags.url 后面
      if (isFrontendApi) {
        if (!fields.includes('tags.url')) fields = [...fields, 'tags.url'];
        if (!fields.includes('tags.status')) fields = [...fields, 'tags.status'];
        if (!fields.includes('tags.duration')) fields = [...fields, 'tags.duration'];

        const urlIndex = fields.indexOf('tags.url');
        const statusIndex = fields.indexOf('tags.status');
        if (urlIndex !== -1 && statusIndex !== -1 && statusIndex < urlIndex) {
          const withoutStatus = fields.filter((f) => f !== 'tags.status');
          const nextUrlIndex = withoutStatus.indexOf('tags.url');
          fields = [...withoutStatus.slice(0, nextUrlIndex + 1), 'tags.status', ...withoutStatus.slice(nextUrlIndex + 1)];
        }
      }

      // 前端静态资源速度日志：外层摘要追加错误信息
      if (isFrontendAssetsSpeed && !fields.includes('tags.errorMsg')) {
        fields = [...fields, 'tags.errorMsg'];
      }

      return fields;
    }, [selectedFields, feType, isFrontendApi, isFrontendAssetsSpeed]);

    return (
      <>
        <div
          className={styles.logItem}
          ref={ref}
          style={{
            borderLeft: `4px solid ${levelColor || 'transparent'}`,
            ...style,
          }}
          onMouseUp={handleMouseUp}
        >
          {/* 收起状态 - 摘要行 */}
          <div className={styles.summary} onClick={toggleExpand}>
            <div className={styles.left}>
              {/* 展开箭头 */}
              <span className={styles.arrow}>{expanded ? <DownOutlined /> : <RightOutlined />}</span>

              {/* 核心字段 */}
              <div className={styles.fields}>
                {/* 时间前缀 */}
                <span className={styles.timePrefix}>
                  <span className={styles.timeMain}>{timeMain}</span>
                  <span className={styles.timeMs}>{timeMs}</span>
                </span>

                {showTraceTag && traceSampled && (
                  <span
                    className={styles.traceTag}
                    onClick={(e) => {
                      e.stopPropagation();
                      if (onViewTrace) {
                        onViewTrace(traceId);
                      } else {
                        updateCurrentUrlWithParams({ traceId }, false);
                      }
                    }}
                  >
                    Trace
                  </span>
                )}

                {showSessionTag !== false && sessionId && (
                  <span
                    className={styles.traceTag}
                    onClick={(e) => {
                      e.stopPropagation();
                      onViewSession?.(sessionId);
                    }}
                    style={{ marginRight: 6 }}
                  >
                    Session
                  </span>
                )}

                {feType === 'frontend' && frontendUid && frontendUid !== 'undefined' && (
                  <span className={styles.frontendUid}>
                    <UserOutlined /> @{frontendUid}
                  </span>
                )}

                {visibleSelectedFields.map((field) => {
                  const value = log[field];
                  if (value == null) return null;

                  return (
                    <span key={field} className={styles.field}>
                      <span className={styles.fieldName}>{field}:</span>
                      <span className={styles.fieldValue} data-field={field}>
                        {getSummaryFieldValue(field)}
                      </span>
                    </span>
                  );
                })}
              </div>
            </div>

            {/* 右侧操作按钮 */}
            {showOperation && (
              <Dropdown menu={{ items: actionMenu }} arrow open={isDropdownOpen} onOpenChange={(open) => setIsDropdownOpen(open)}>
                <Button
                  type='link'
                  size='small'
                  className={`${styles.actionBtn} ${isDropdownOpen ? styles.actionBtnVisible : ''}`}
                  onClick={(e) => e.stopPropagation()}
                >
                  操作
                </Button>
              </Dropdown>
            )}
          </div>

          {/* 展开状态 - 详情区域 */}
          {expanded && (
            <div className={styles.details}>
              {feType === 'frontend'
                ? renderFrontendDetails()
                : getAllFields().map(([key, value]) => (
                    <div key={key} className={styles.detailRow}>
                      <div className={styles.detailLabel}>{key}:</div>
                      <div className={styles.detailValue} data-field={key}>
                        <span className={styles.valueSpan} title='单击可复制 / 检索 / 格式化' onClick={(e) => openSelectionMenu(e, key, value)}>
                          {renderFieldValue(key, value, true)}
                        </span>
                      </div>
                    </div>
                  ))}
            </div>
          )}
        </div>

        {/* 文本选择菜单 */}
        {selectionMenu?.visible
          ? (createPortal(
              <div
                style={{
                  position: 'fixed',
                  left: selectionMenu.x,
                  top: selectionMenu.y,
                  zIndex: 2000, // 确保在 Modal 之上
                  pointerEvents: 'none', // 让点击穿透这个定位点
                }}
              >
                <Dropdown menu={{ items: selectionMenuItems }} open={true} getPopupContainer={(node) => node} placement='bottom' arrow>
                  <div style={{ width: 160, height: 1, pointerEvents: 'auto' }} />
                </Dropdown>
              </div>,
              document.body,
            ) as unknown as React.ReactNode)
          : null}

        <Modal title={modalTitle} open={isModalOpen} onCancel={() => setIsModalOpen(false)} footer={null} width={1200}>
          <div onMouseUp={handleModalMouseUp}>
            {modalMode === 'json' ? (
              <>
                <div style={{ textAlign: 'left', paddingBottom: 12 }}>
                  <Button
                    type='primary'
                    onClick={() => {
                      let formatted = modalContent;
                      try {
                        formatted = JSON.stringify(JSON.parse(modalContent), null, 2);
                      } catch {
                        // 非 JSON 文本，保持原样
                      }
                      setFormattedContent(formatted);
                    }}
                  >
                    格式化
                  </Button>
                </div>
                <div style={{ display: 'flex', gap: 16, minHeight: 400 }}>
                  {/* 原数据 */}
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={modalBlockLabelStyle}>原数据</div>
                    <div style={{ ...modalBlockStyle, maxHeight: '60vh' }}>{highlightText(modalContent, keywords)}</div>
                  </div>
                  {/* 格式化后的数据 */}
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={modalBlockLabelStyle}>格式化结果</div>
                    <div style={{ ...modalBlockStyle, maxHeight: '60vh' }}>{highlightText(formattedContent || '', keywords)}</div>
                  </div>
                </div>
              </>
            ) : (
              <div
                style={{
                  maxHeight: '60vh',
                  overflow: 'auto',
                  whiteSpace: 'pre-wrap',
                  wordBreak: 'break-all',
                  fontFamily: 'Consolas, Menlo, Monaco, Courier New, monospace',
                }}
              >
                {highlightText(modalContent, keywords)}
              </div>
            )}
          </div>
        </Modal>
      </>
    );
  },
);

LogItem.displayName = 'LogItem';

export default LogItem;
