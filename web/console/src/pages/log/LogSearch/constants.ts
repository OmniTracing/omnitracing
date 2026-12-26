/** 默认查询数量 */
export const DEFAULT_LOG_LIMIT = 100;

/** 默认排序方向 (backward = 最新在前) */
export const DEFAULT_DIRECTION = 'backward';

/** 字段面板宽度 */
export const FIELD_PANEL_WIDTH = 280;

/** 特殊字段名 */
export const SPECIAL_FIELDS = {
  TIME: '_time',
  STREAM_ID: '_stream_id',
  STREAM: '_stream',
  MESSAGE: '_msg',
  SEVERITY: 'severity',
  SERVICE_NAME: 'service.name',
  SERVICE_NAMESPACE: 'service.namespace',
  SERVICE_INSTANCE_ID: 'service.instance.id',
  TRACE_ID: 'trace_id',
  SPAN_ID: 'span_id',
  STACK_TRACE: 'exception.stacktrace',
} as const;

/** 日志级别颜色映射（后端日志通用：DEBUG/INFO/WARN/ERROR 等） */
export const LOG_LEVEL_COLORS: Record<string, string> = {
  error: '#ff4d4f',
  ERROR: '#ff4d4f',
  warn: '#faad14',
  WARN: '#faad14',
  warning: '#faad14',
  WARNING: '#faad14',
  info: '#52c41a',
  INFO: '#52c41a',
  debug: '#1890ff',
  DEBUG: '#1890ff',
  trace: '#8c8c8c',
  TRACE: '#8c8c8c',
};

/**
 * 前端监控日志 severity 颜色映射
 * value 与 QueryBuilder 的 FRONTEND_QUICK_FILTERS 中 field='severity' 的取值保持一致：
 * INFO / ERROR / PROMISE_ERROR / AJAX_ERROR / SCRIPT_ERROR / IMAGE_ERROR /
 * CSS_ERROR / MEDIA_ERROR / WEBSOCKET_ERROR / BLANK_SCREEN / CUSTOM_ERROR
 * 用于前端日志（feType=frontend）时区分各类错误的颜色。
 */
export const FRONTEND_SEVERITY_COLORS: Record<string, string> = {
  INFO: '#52c41a',
  ERROR: '#ff4d4f',
  PROMISE_ERROR: '#ff4d4f',
  AJAX_ERROR: '#ff4d4f',
  SCRIPT_ERROR: '#ff4d4f',
  IMAGE_ERROR: '#ff4d4f',
  CSS_ERROR: '#ff4d4f',
  MEDIA_ERROR: '#ff4d4f',
  WEBSOCKET_ERROR: '#ff4d4f',
  BLANK_SCREEN: '#ff4d4f',
  CUSTOM_ERROR: '#ff4d4f',
};

export const SIDER_DEFAULT_FIELDS = [
  SPECIAL_FIELDS.SEVERITY,
  SPECIAL_FIELDS.MESSAGE,
  SPECIAL_FIELDS.TRACE_ID,
  SPECIAL_FIELDS.SERVICE_NAMESPACE,
  SPECIAL_FIELDS.SERVICE_NAME,
  SPECIAL_FIELDS.STREAM_ID,
  SPECIAL_FIELDS.SERVICE_INSTANCE_ID,
  SPECIAL_FIELDS.SPAN_ID,
];

/** 默认显示的字段 */
export const DEFAULT_VISIBLE_FIELDS = [SPECIAL_FIELDS.TIME, SPECIAL_FIELDS.SEVERITY, SPECIAL_FIELDS.MESSAGE];

/** 前端日志默认显示的字段（标准 OTel event.name 位于 _msg 之前） */
export const FRONTEND_DEFAULT_VISIBLE_FIELDS = [SPECIAL_FIELDS.TIME, 'severity_text', 'event.name', SPECIAL_FIELDS.MESSAGE];

/** 隐藏字段列表 - 不在可选字段列表和日志内容中展示 */
export const HIDDEN_FIELDS = ['idx', '_time'] as const;

/** API 路径 */
export const LOG_API = {
  QUERY: '/api/n9e/log/query',
  TAIL: '/api/n9e/log/tail',
  HISTOGRAM: '/api/n9e/log/hitstat',
  FIELD_NAMES: '/api/n9e/log/field_names',
  FIELD_VALUES: '/api/n9e/log/field_values',
} as const;
