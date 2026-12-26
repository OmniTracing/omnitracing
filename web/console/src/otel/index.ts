import { Span } from '@opentelemetry/api';
import { W3CTraceContextPropagator } from '@opentelemetry/core';
import { ZoneContextManager } from '@opentelemetry/context-zone';
import { OTLPTraceExporter } from '@opentelemetry/exporter-trace-otlp-http';
import { registerInstrumentations } from '@opentelemetry/instrumentation';
import { DocumentLoadInstrumentation } from '@opentelemetry/instrumentation-document-load';
import { FetchInstrumentation } from '@opentelemetry/instrumentation-fetch';
import { XMLHttpRequestInstrumentation } from '@opentelemetry/instrumentation-xml-http-request';
import { Resource } from '@opentelemetry/resources';
import { BatchSpanProcessor, WebTracerProvider } from '@opentelemetry/sdk-trace-web';
import { OTEL_SERVICE_NAME, OTLP_TRACES_URL, getOtelNamespace } from './config';
import { initRumCollector, recordApiTelemetry } from './rum';

let initialized = false;

const isOtlpUrl = (url: string): boolean => url.includes('/otlp/');

interface TimedSpan extends Span {
  startTime?: [number, number];
}

const extractSpanTimingMs = (span: TimedSpan): number => {
  if (!span.startTime) return 10;
  const startMs = span.startTime[0] * 1000 + span.startTime[1] / 1e6;
  return Math.max(1, Date.now() - startMs);
};

const onFetchSpan = (span: Span, request: Request | RequestInit, result: Response | { status?: number }): void => {
  const url = 'url' in request && typeof request.url === 'string' ? request.url : '';
  if (!url || isOtlpUrl(url)) return;
  const method = request.method || 'GET';
  const httpCode = result && 'status' in result ? Number(result.status || 0) : 0;
  const ctx = span.spanContext();
  recordApiTelemetry({
    url,
    method,
    httpCode,
    durationMs: extractSpanTimingMs(span),
    traceId: ctx.traceId,
    spanId: ctx.spanId,
    retCode: '',
  });
};

const onXhrSpan = (span: Span, xhr: XMLHttpRequest): void => {
  const url = xhr.responseURL || '';
  if (!url || isOtlpUrl(url)) return;
  const ctx = span.spanContext();
  recordApiTelemetry({
    url,
    method: 'XHR',
    httpCode: xhr.status || 0,
    durationMs: extractSpanTimingMs(span),
    traceId: ctx.traceId,
    spanId: ctx.spanId,
    retCode: '',
  });
};

const setupOtelTracing = (): void => {
  const namespace = getOtelNamespace();
  const provider = new WebTracerProvider({
    resource: new Resource({
      'service.name': OTEL_SERVICE_NAME,
      'service.namespace': namespace,
      'deployment.environment': namespace,
      'service.type': 'frontend',
    }),
  });

  provider.addSpanProcessor(
    new BatchSpanProcessor(new OTLPTraceExporter({ url: OTLP_TRACES_URL }), {
      scheduledDelayMillis: 2000,
      maxExportBatchSize: 64,
    }),
  );

  provider.register({
    contextManager: new ZoneContextManager(),
    propagator: new W3CTraceContextPropagator(),
  });

  registerInstrumentations({
    instrumentations: [
      new DocumentLoadInstrumentation(),
      new FetchInstrumentation({
        ignoreUrls: [/\/otlp\//],
        propagateTraceHeaderCorsUrls: [/.*/],
        applyCustomAttributesOnSpan: onFetchSpan,
      }),
      new XMLHttpRequestInstrumentation({
        ignoreUrls: [/\/otlp\//],
        propagateTraceHeaderCorsUrls: [/.*/],
        applyCustomAttributesOnSpan: onXhrSpan,
      }),
    ],
  });
};

export const initOtelWeb = (): void => {
  if (initialized || typeof window === 'undefined') return;
  initialized = true;
  window.__nativeFetch = window.fetch.bind(window);
  try {
    setupOtelTracing();
    initRumCollector();
  } catch (err) {
    console.warn('[otel] web instrumentation init skipped:', err);
  }
};
