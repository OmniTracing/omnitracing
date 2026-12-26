const resolveOtlpUrl = (path: string): string =>
  typeof window !== 'undefined' && window.location?.origin ? `${window.location.origin}${path}` : `http://localhost${path}`;

export const OTEL_SERVICE_NAME = 'omnitracing-web';
export const OTEL_DEFAULT_NAMESPACE = 'demo';
export const OTLP_TRACES_URL = resolveOtlpUrl('/otlp/v1/traces');
export const OTLP_LOGS_URL = resolveOtlpUrl('/otlp/v1/logs');

const CLIENT_ID_STORAGE_KEY = 'omnitracing_otel_client_id';
const SESSION_STORAGE_KEY = 'omnitracing_otel_session_id';

declare global {
  interface Window {
    __nativeFetch?: typeof fetch;
  }
}

export interface DeviceInfo {
  browser: string;
  os: string;
  platform: string;
  brand: string;
  device: string;
}

export interface ViewState {
  id: string;
  name: string;
  path: string;
}

export interface ActionState {
  id: string;
  name: string;
  type: string;
  target: string;
  timestamp: number;
}

export const getOtelNamespace = (): string => {
  try {
    const raw = localStorage.getItem('commonHeader');
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed.namespace === 'string' && parsed.namespace) {
        return parsed.namespace;
      }
    }
  } catch (err) {
    console.debug('[otel] namespace fallback:', err);
  }
  return OTEL_DEFAULT_NAMESPACE;
};

export const randomHex = (bytes: number): string => {
  const buf = new Uint8Array(bytes);
  if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
    crypto.getRandomValues(buf);
  } else {
    for (let i = 0; i < bytes; i++) {
      buf[i] = Math.floor(Math.random() * 256);
    }
  }
  return Array.from(buf, (b) => b.toString(16).padStart(2, '0')).join('');
};

export const getOrCreateClientId = (): string => {
  try {
    let cid = localStorage.getItem(CLIENT_ID_STORAGE_KEY);
    if (!cid) {
      cid = `cid-${randomHex(8)}`;
      localStorage.setItem(CLIENT_ID_STORAGE_KEY, cid);
    }
    return cid;
  } catch {
    return `cid-${randomHex(8)}`;
  }
};

export const getOrCreateSessionId = (): string => {
  try {
    let sid = sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!sid) {
      sid = randomHex(16);
      sessionStorage.setItem(SESSION_STORAGE_KEY, sid);
    }
    return sid;
  } catch {
    return randomHex(16);
  }
};

export const getCurrentUid = (): string => {
  try {
    return localStorage.getItem('username') || 'root';
  } catch {
    return 'root';
  }
};

const matchFirst = (ua: string, rules: ReadonlyArray<[RegExp, string]>, fallback: string): string => {
  const hit = rules.find(([pattern]) => pattern.test(ua));
  return hit ? hit[1] : fallback;
};

const BROWSER_RULES: ReadonlyArray<[RegExp, string]> = [
  [/Edg\//, 'Edge'],
  [/Chrome\//, 'Chrome'],
  [/Firefox\//, 'Firefox'],
  [/Safari\//, 'Safari'],
];

const OS_RULES: ReadonlyArray<[RegExp, string]> = [
  [/Mac OS X/, 'macOS'],
  [/Windows/, 'Windows'],
  [/Linux/, 'Linux'],
  [/Android/, 'Android'],
  [/iPhone|iPad/, 'iOS'],
];

export const detectDeviceInfo = (): DeviceInfo => {
  const ua = typeof navigator !== 'undefined' ? navigator.userAgent : '';
  const browser = matchFirst(ua, BROWSER_RULES, 'Other');
  const os = matchFirst(ua, OS_RULES, 'Other');
  const isMobile = /Mobile|Android|iPhone|iPad/.test(ua);
  const brand = os === 'macOS' || os === 'iOS' ? 'Apple' : isMobile ? 'Mobile' : 'Desktop';
  return {
    browser,
    os,
    platform: os,
    brand,
    device: isMobile ? 'Mobile' : 'PC',
  };
};

export const nowUnixNano = (): string => `${Date.now()}000000`;

export interface OtlpKeyValue {
  key: string;
  value: { stringValue?: string; doubleValue?: number; intValue?: string; boolValue?: boolean };
}

export const kvAttr = (key: string, val: string | number | boolean): OtlpKeyValue => {
  if (typeof val === 'number') {
    return { key, value: { doubleValue: val } };
  }
  if (typeof val === 'boolean') {
    return { key, value: { boolValue: val } };
  }
  return { key, value: { stringValue: String(val) } };
};

export const buildResourceAttrs = (): OtlpKeyValue[] => {
  const ns = getOtelNamespace();
  return [
    kvAttr('service.name', OTEL_SERVICE_NAME),
    kvAttr('service.namespace', ns),
    kvAttr('deployment.environment', ns),
    kvAttr('service.type', 'frontend'),
    kvAttr('telemetry.sdk.name', 'opentelemetry'),
    kvAttr('telemetry.sdk.language', 'webjs'),
  ];
};

export const postOtlpJson = (url: string, body: Record<string, unknown>, useBeacon = false): void => {
  const payload = JSON.stringify(body);
  if (useBeacon && typeof navigator !== 'undefined' && navigator.sendBeacon) {
    const blob = new Blob([payload], { type: 'application/json' });
    navigator.sendBeacon(url, blob);
    return;
  }
  const nativeFetch = window.__nativeFetch || window.fetch.bind(window);
  nativeFetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: payload,
    keepalive: true,
  }).catch(() => undefined);
};
