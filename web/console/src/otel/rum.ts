import {
  ActionState,
  DeviceInfo,
  OTLP_LOGS_URL,
  OtlpKeyValue,
  ViewState,
  buildResourceAttrs,
  detectDeviceInfo,
  getCurrentUid,
  getOrCreateClientId,
  getOrCreateSessionId,
  kvAttr,
  nowUnixNano,
  postOtlpJson,
  randomHex,
} from './config';

type AttrVal = string | number | boolean;

interface OtelEventRecord {
  eventName: string;
  body: string;
  severity: string;
  timeUnixNano: string;
  traceId: string;
  spanId: string;
  attrs: Record<string, AttrVal>;
}

const pendingEvents: OtelEventRecord[] = [];
const deviceInfo: DeviceInfo = detectDeviceInfo();
const clientId = getOrCreateClientId();
const sessionId = getOrCreateSessionId();

let currentView: ViewState = {
  id: randomHex(8),
  name: typeof document !== 'undefined' ? document.title || location.pathname : '/',
  path: typeof location !== 'undefined' ? location.pathname : '/',
};
let lastAction: ActionState | null = null;
let flushTimer: number | null = null;

const normalizePath = (rawUrl: string): string => {
  try {
    const parsed = new URL(rawUrl, location.origin);
    return parsed.pathname || rawUrl;
  } catch {
    return rawUrl.split('?')[0] || rawUrl;
  }
};

const baseEventAttrs = (eventName: string, extra: Record<string, AttrVal>): Record<string, AttrVal> => {
  const attrs: Record<string, AttrVal> = {
    'event.name': eventName,
    'session.id': sessionId,
    'client.id': clientId,
    'user.id': getCurrentUid(),
    'url.path': currentView.path,
    'view.id': currentView.id,
    'view.name': currentView.name,
    'browser.name': deviceInfo.browser,
    'browser.platform': deviceInfo.platform,
    'os.type': deviceInfo.os,
    'device.brand': deviceInfo.brand,
    'device.type': deviceInfo.device,
    ...extra,
  };
  if (lastAction && Date.now() - lastAction.timestamp < 5000) {
    attrs['action.id'] = lastAction.id;
    attrs['action.name'] = lastAction.name;
    attrs['action.type'] = lastAction.type;
    attrs['action.target'] = lastAction.target;
  }
  return attrs;
};

const emitEvent = (
  eventName: string,
  body: string,
  attrs: Record<string, AttrVal>,
  opts?: { severity?: string; traceId?: string; spanId?: string },
): void => {
  pendingEvents.push({
    eventName,
    body,
    severity: opts?.severity || 'INFO',
    timeUnixNano: nowUnixNano(),
    traceId: opts?.traceId || '',
    spanId: opts?.spanId || randomHex(8),
    attrs: baseEventAttrs(eventName, attrs),
  });
};

const toAttrList = (attrs: Record<string, AttrVal>): OtlpKeyValue[] =>
  Object.entries(attrs).map(([k, v]) => kvAttr(k, v));

export const flushRum = (useBeacon = false): void => {
  if (pendingEvents.length === 0) return;
  const batch = pendingEvents.splice(0, pendingEvents.length);
  const logRecords = batch.map((item) => {
    const rec: Record<string, unknown> = {
      timeUnixNano: item.timeUnixNano,
      severityText: item.severity,
      eventName: item.eventName,
      body: { stringValue: item.body },
      attributes: toAttrList(item.attrs),
    };
    if (item.traceId) rec.traceId = item.traceId;
    if (item.spanId) rec.spanId = item.spanId;
    return rec;
  });

  postOtlpJson(
    OTLP_LOGS_URL,
    {
      resourceLogs: [
        {
          resource: { attributes: buildResourceAttrs() },
          scopeLogs: [
            {
              scope: { name: 'opentelemetry.browser.events', version: '1.0.0' },
              logRecords,
            },
          ],
        },
      ],
    },
    useBeacon,
  );
};

export const recordPageView = (path: string, title?: string): void => {
  currentView = {
    id: randomHex(8),
    name: title || document.title || path,
    path,
  };
  emitEvent(
    'browser.page_view',
    `VIEW ${path}`,
    { 'url.path': path, 'view.id': currentView.id, 'view.name': currentView.name },
    { spanId: currentView.id },
  );
};

export interface ApiTelemetryInput {
  url: string;
  method: string;
  httpCode: number;
  durationMs: number;
  traceId: string;
  spanId: string;
  retCode: string;
}

const resolveRetCode = (retCode: string, isHttpErr: boolean, statusStr: string): string => {
  if (retCode) return retCode;
  return isHttpErr ? statusStr : '0';
};

export const recordApiTelemetry = (input: ApiTelemetryInput): void => {
  const path = normalizePath(input.url);
  if (path.startsWith('/otlp/')) return;
  const method = input.method.toUpperCase();
  const isHttpErr = input.httpCode === 0 || input.httpCode >= 400;
  const ret = resolveRetCode(input.retCode, isHttpErr, String(input.httpCode));

  emitEvent(
    'browser.http',
    `${method} ${path} (${input.httpCode})`,
    {
      'url.path': path,
      'http.request.method': method,
      'http.response.status_code': input.httpCode,
      'http.response.retcode': ret,
      duration_ms: Math.round(Math.max(input.durationMs, 1)),
      'trace.sampled': Boolean(input.traceId),
    },
    {
      severity: isHttpErr ? 'ERROR' : 'INFO',
      traceId: input.traceId,
      spanId: input.spanId,
    },
  );
};

const recordNavigationTiming = (): void => {
  const nav = performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming | undefined;
  if (!nav) return;
  const firstScreenMs = Math.max(1, nav.loadEventEnd || nav.domContentLoadedEventEnd || Math.round(performance.now()));
  emitEvent('browser.navigation', `NAV ${currentView.path}`, {
    'browser.navigation.dns_ms': Math.max(0, nav.domainLookupEnd - nav.domainLookupStart),
    'browser.navigation.tcp_ms': Math.max(0, nav.connectEnd - nav.connectStart),
    'browser.navigation.ssl_ms': nav.secureConnectionStart > 0 ? Math.max(0, nav.connectEnd - nav.secureConnectionStart) : 0,
    'browser.navigation.ttfb_ms': Math.max(0, nav.responseStart - nav.requestStart),
    'browser.navigation.content_download_ms': Math.max(0, nav.responseEnd - nav.responseStart),
    'browser.navigation.dom_parse_ms': Math.max(0, nav.domInteractive - nav.responseEnd),
    'browser.navigation.resource_download_ms': Math.max(0, nav.loadEventStart - nav.domContentLoadedEventEnd),
    'browser.navigation.first_screen_ms': firstScreenMs,
  });
  emitEvent('browser.web_vital', 'Web Vital cls', {
    'browser.web_vital.name': 'cls',
    'browser.web_vital.value': 0,
    'browser.web_vital.rating': 'good',
  });
};

const recordStaticResources = (): void => {
  const entries = performance.getEntriesByType('resource') as PerformanceResourceTiming[];
  entries.slice(0, 50).forEach((entry) => {
    if (!['script', 'link', 'img', 'css'].includes(entry.initiatorType)) return;
    const path = normalizePath(entry.name);
    if (path.startsWith('/otlp/')) return;
    emitEvent('browser.resource', `RESOURCE ${path}`, {
      'url.path': path,
      'resource.type': entry.initiatorType,
      'resource.success': true,
      duration_ms: Math.max(entry.duration, 1),
    });
  });
};

const observeEntryType = (type: string, handler: (entries: PerformanceEntryList) => void): void => {
  try {
    const obs = new PerformanceObserver((list) => handler(list.getEntries()));
    obs.observe({ type, buffered: true } as PerformanceObserverInit);
  } catch (err) {
    console.debug(`[otel] observer ${type} unsupported:`, err);
  }
};

const emitWebVital = (name: string, value: number, goodThreshold: number): void => {
  if (!Number.isFinite(value) || value < 0) return;
  emitEvent('browser.web_vital', `Web Vital ${name}`, {
    'browser.web_vital.name': name,
    'browser.web_vital.value': value,
    'browser.web_vital.rating': value <= goodThreshold ? 'good' : 'needs_improvement',
  });
};

const observeWebVitals = (): void => {
  if (typeof PerformanceObserver === 'undefined') return;
  observeEntryType('largest-contentful-paint', (entries) => {
    const last = entries[entries.length - 1];
    if (last) emitWebVital('lcp', last.startTime, 2500);
  });
  observeEntryType('paint', (entries) => {
    entries.forEach((e) => {
      if (e.name === 'first-contentful-paint') emitWebVital('fcp', e.startTime, 1800);
    });
  });
  observeEntryType('layout-shift', (entries) => {
    let cls = 0;
    entries.forEach((e) => {
      const ls = e as PerformanceEntry & { value?: number; hadRecentInput?: boolean };
      if (!ls.hadRecentInput && typeof ls.value === 'number') cls += ls.value;
    });
    if (cls > 0) emitWebVital('cls', cls, 0.1);
  });
  observeEntryType('event', (entries) => {
    entries.forEach((e) => {
      if (e.duration > 0) emitWebVital('inp', e.duration, 200);
    });
  });
};

const bindRouteAndActionListeners = (): void => {
  const wrapHistory = (method: 'pushState' | 'replaceState') => {
    const orig = history[method];
    history[method] = function wrapped(this: History, ...args: Parameters<History['pushState']>) {
      const ret = orig.apply(this, args);
      if (location.pathname !== currentView.path) recordPageView(location.pathname);
      return ret;
    };
  };
  wrapHistory('pushState');
  wrapHistory('replaceState');
  window.addEventListener('popstate', () => {
    if (location.pathname !== currentView.path) recordPageView(location.pathname);
  });

  document.addEventListener(
    'click',
    (ev) => {
      const target = ev.target instanceof HTMLElement ? ev.target : null;
      if (!target) return;
      const label = (target.innerText || target.getAttribute('aria-label') || target.tagName || 'click').trim().slice(0, 60);
      lastAction = {
        id: randomHex(8),
        name: label,
        type: 'click',
        target: target.tagName.toLowerCase(),
        timestamp: Date.now(),
      };
      emitEvent(
        'browser.user_interaction',
        `CLICK ${label}`,
        { 'action.id': lastAction.id, 'action.name': label, 'action.type': 'click', 'action.target': lastAction.target },
        { spanId: lastAction.id },
      );
    },
    { capture: true, passive: true },
  );
};

const RESOURCE_ERR_KIND: Record<string, string> = {
  script: 'js_load',
  link: 'css_load',
  img: 'pic_load',
};

const handleWindowError = (ev: Event): void => {
  const isRes = ev.target instanceof HTMLElement;
  const kind = isRes ? RESOURCE_ERR_KIND[ev.target.tagName.toLowerCase()] || 'pic_load' : 'js';
  const msg = ev instanceof ErrorEvent && ev.message ? ev.message : 'Resource load error';
  emitEvent(
    'exception',
    msg,
    { 'exception.type': isRes ? 'ResourceLoadError' : 'Error', 'exception.message': msg, 'error.kind': kind },
    { severity: 'ERROR' },
  );
};

const handleUnhandledRejection = (ev: PromiseRejectionEvent): void => {
  const reason = ev.reason as { name?: string; message?: string } | undefined;
  const msg = reason?.message || String(reason || 'Unhandled promise rejection');
  if (reason?.name === 'AbortError' || /abort|signal is aborted/i.test(msg)) return;
  emitEvent(
    'exception',
    msg,
    { 'exception.type': reason?.name || 'UnhandledRejection', 'exception.message': msg, 'error.kind': 'promise' },
    { severity: 'ERROR' },
  );
};

export const initRumCollector = (): void => {
  emitEvent('session.start', `SESSION_START ${sessionId}`, {}, { spanId: sessionId.slice(0, 16) });
  recordPageView(location.pathname || '/');
  bindRouteAndActionListeners();
  window.addEventListener('error', handleWindowError, true);
  window.addEventListener('unhandledrejection', handleUnhandledRejection);
  observeWebVitals();

  const onLoad = () => {
    window.setTimeout(() => {
      recordNavigationTiming();
      recordStaticResources();
      flushRum(false);
    }, 800);
  };
  if (document.readyState === 'complete') {
    onLoad();
  } else {
    window.addEventListener('load', onLoad, { once: true });
  }

  flushTimer = window.setInterval(() => flushRum(false), 3000);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') flushRum(true);
  });
  window.addEventListener('pagehide', () => {
    if (flushTimer !== null) window.clearInterval(flushTimer);
    flushRum(true);
  });
};
