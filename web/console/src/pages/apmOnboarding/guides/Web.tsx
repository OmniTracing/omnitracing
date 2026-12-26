import React from 'react';
import CopyableCode from './CopyableCode';
import styles from '../index.module.less';

interface Props {
  info: {
    target_id: string;
    git_url: string;
  };
}

const INSTALL_CMD = `pnpm add @opentelemetry/api @opentelemetry/sdk-trace-web @opentelemetry/exporter-trace-otlp-http \\
  @opentelemetry/context-zone @opentelemetry/resources @opentelemetry/instrumentation \\
  @opentelemetry/instrumentation-fetch @opentelemetry/instrumentation-xml-http-request \\
  @opentelemetry/instrumentation-document-load`;

const buildInitSnippet = (targetId: string): string => `import { W3CTraceContextPropagator } from '@opentelemetry/core';
import { ZoneContextManager } from '@opentelemetry/context-zone';
import { OTLPTraceExporter } from '@opentelemetry/exporter-trace-otlp-http';
import { registerInstrumentations } from '@opentelemetry/instrumentation';
import { DocumentLoadInstrumentation } from '@opentelemetry/instrumentation-document-load';
import { FetchInstrumentation } from '@opentelemetry/instrumentation-fetch';
import { XMLHttpRequestInstrumentation } from '@opentelemetry/instrumentation-xml-http-request';
import { Resource } from '@opentelemetry/resources';
import { BatchSpanProcessor, WebTracerProvider } from '@opentelemetry/sdk-trace-web';

const provider = new WebTracerProvider({
  resource: new Resource({
    'service.name': '${targetId}',
    'service.namespace': 'prod',
    'service.type': 'frontend',
  }),
});

provider.addSpanProcessor(
  new BatchSpanProcessor(
    new OTLPTraceExporter({ url: \`\${window.location.origin}/otlp/v1/traces\` }),
  ),
);

provider.register({
  contextManager: new ZoneContextManager(),
  propagator: new W3CTraceContextPropagator(),
});

registerInstrumentations({
  instrumentations: [
    new DocumentLoadInstrumentation(),
    new FetchInstrumentation({
      ignoreUrls: [/\\/otlp\\//],
      propagateTraceHeaderCorsUrls: [/.*/], // 自动注入 W3C traceparent 打通前后端全链路
    }),
    new XMLHttpRequestInstrumentation({
      ignoreUrls: [/\\/otlp\\//],
      propagateTraceHeaderCorsUrls: [/.*/],
    }),
  ],
});

// 离散 RUM 事件（session.start / browser.page_view / browser.navigation / browser.web_vital /
// browser.http / browser.resource / exception）通过标准 OTLP /otlp/v1/logs 上报，
// 由 otelcol-omni-gateway 的 rummetrics connector 在服务端聚合生成指标，无需端上直报 Metrics。`;

const Web: React.FC<Props> = ({ info }) => (
  <div className={styles.guideBox}>
    <div className={styles.guideSection}>
      <div className={styles.guideTitle}>1. 安装 OpenTelemetry Web SDK</div>
      <div className={styles.guideDesc}>使用标准社区 OpenTelemetry SDK（纯 OTLP/HTTP + W3C Trace Context）：</div>
      <CopyableCode code={INSTALL_CMD} />
    </div>
    <div className={styles.guideSection}>
      <div className={styles.guideTitle}>2. 初始化埋点与前后端全链路透传</div>
      <div className={styles.guideDesc}>
        在应用入口文件（如 <code>main.tsx</code>）顶部执行初始化：
      </div>
      <CopyableCode code={buildInitSnippet(info.target_id)} />
    </div>
  </div>
);

export default Web;
