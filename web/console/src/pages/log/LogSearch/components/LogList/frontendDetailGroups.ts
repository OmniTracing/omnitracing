import { SPECIAL_FIELDS } from '../../constants';

export interface FrontendDetailField {
  key: string;
  fallbackKeys?: string[];
  span?: 1 | 2;
  mode?: 'link' | 'copyable';
}

export interface FrontendDetailGroup {
  title: string;
  rows: FrontendDetailField[][];
  eventMatch?: string[];
}

export const FRONTEND_DETAIL_GROUPS: FrontendDetailGroup[] = [
  {
    title: '事件基础信息',
    rows: [
      [
        { key: 'event.name', fallbackKeys: ['event_name', 'tags.type'] },
        { key: 'severity_text', fallbackKeys: ['severity', 'tags.level', 'level'] },
      ],
      [{ key: 'service.name' }, { key: 'service.namespace' }],
      [{ key: 'deployment.environment' }, { key: 'service.type' }],
      [{ key: '_time', fallbackKeys: [SPECIAL_FIELDS.TIME] }, { key: 'severity_number' }],
      [{ key: 'scope.name' }, { key: 'scope.version' }],
    ],
  },
  {
    title: 'OTel SDK 信息',
    rows: [[{ key: 'telemetry.sdk.name' }, { key: 'telemetry.sdk.language' }]],
  },
  {
    title: '设备与浏览器',
    rows: [
      [
        { key: 'browser.name', fallbackKeys: ['tags.browser'] },
        { key: 'browser.platform', fallbackKeys: ['tags.platform'] },
      ],
      [
        { key: 'os.type', fallbackKeys: ['tags.osVersion'] },
        { key: 'device.brand', fallbackKeys: ['tags.brand'] },
      ],
      [{ key: 'device.type', fallbackKeys: ['tags.device'] }],
    ],
  },
  {
    title: '页面与交互',
    rows: [
      [{ key: 'url.path', fallbackKeys: ['tags.from', 'tags.url'], span: 2, mode: 'link' }],
      [{ key: 'view.id', mode: 'copyable' }, { key: 'view.name' }],
      [{ key: 'action.id', mode: 'copyable' }, { key: 'action.name' }],
      [{ key: 'action.type' }, { key: 'action.target' }],
    ],
  },
  {
    title: '接口请求 / 资源',
    eventMatch: ['browser.http', 'browser.resource', 'api', 'sse', 'assets_speed'],
    rows: [
      [
        { key: 'http.request.method', fallbackKeys: ['tags.method'] },
        { key: 'http.response.status_code', fallbackKeys: ['tags.status'] },
      ],
      [
        { key: 'duration_ms', fallbackKeys: ['tags.duration'] },
        { key: 'http.response.retcode', fallbackKeys: ['tags.ret'] },
      ],
      [{ key: 'resource.type' }, { key: 'resource.success' }],
    ],
  },
  {
    title: '页面性能 / Web Vitals',
    eventMatch: ['browser.navigation', 'browser.web_vital', 'page_performance', 'web_vitals'],
    rows: [
      [{ key: 'browser.web_vital.name' }, { key: 'browser.web_vital.value' }],
      [{ key: 'browser.web_vital.rating' }, { key: 'browser.navigation.first_screen_ms' }],
      [{ key: 'browser.navigation.dns_ms' }, { key: 'browser.navigation.tcp_ms' }],
      [{ key: 'browser.navigation.ssl_ms' }, { key: 'browser.navigation.ttfb_ms' }],
      [{ key: 'browser.navigation.content_download_ms' }, { key: 'browser.navigation.dom_parse_ms' }],
      [{ key: 'browser.navigation.resource_download_ms' }],
    ],
  },
  {
    title: '异常信息',
    eventMatch: ['exception'],
    rows: [
      [{ key: 'exception.type' }, { key: 'error.kind' }],
      [{ key: 'exception.message', span: 2 }],
      [{ key: 'exception.stacktrace', span: 2 }],
    ],
  },
  {
    title: '用户身份',
    rows: [
      [
        { key: 'client.id', fallbackKeys: ['tags.aid'], mode: 'copyable' },
        { key: 'user.id', fallbackKeys: ['tags.uid'] },
      ],
    ],
  },
  {
    title: 'Session 与 Trace',
    rows: [
      [
        { key: 'session.id', fallbackKeys: ['tags.session.id'], mode: 'copyable' },
        { key: 'trace.sampled', fallbackKeys: ['tags.sampled'] },
      ],
      [
        { key: SPECIAL_FIELDS.SPAN_ID, fallbackKeys: ['tags.span'], mode: 'copyable' },
        { key: SPECIAL_FIELDS.TRACE_ID, fallbackKeys: ['tags.trace'], mode: 'copyable' },
      ],
    ],
  },
  {
    title: '其他',
    rows: [],
  },
];

export const FRONTEND_DETAIL_GROUP_FIELD_KEYS = new Set(
  FRONTEND_DETAIL_GROUPS.flatMap((group) =>
    group.rows.flatMap((row) => row.flatMap((field) => [field.key, ...(field.fallbackKeys || [])])),
  ),
);

export const filterFrontendDetailGroups = (eventName?: string): FrontendDetailGroup[] =>
  FRONTEND_DETAIL_GROUPS.filter((group) => !group.eventMatch || (eventName ? group.eventMatch.includes(eventName) : false));
