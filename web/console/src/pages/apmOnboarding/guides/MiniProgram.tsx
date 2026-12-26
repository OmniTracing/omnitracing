import React from 'react';
import CopyableCode from './CopyableCode';
import styles from '../index.module.less';

interface Props {
  info: {
    target_id: string;
    git_url: string;
  };
}

const buildMiniProgramInitCode = (serviceName: string): string => `
// 遵循社区 OpenTelemetry 协议，直接向 OTLP HTTP 网关上报 Traces 与标准 Events
const SERVICE_NAME = '${serviceName}';
const OTLP_LOGS_URL = 'https://<your-omnitracing-host>/otlp/v1/logs';

export function reportOtelEvent(eventName, body, attributes = {}) {
  wx.request({
    url: OTLP_LOGS_URL,
    method: 'POST',
    header: { 'content-type': 'application/json' },
    data: {
      resourceLogs: [{
        resource: {
          attributes: [
            { key: 'service.name', value: { stringValue: SERVICE_NAME } },
            { key: 'service.namespace', value: { stringValue: 'prod' } },
            { key: 'service.type', value: { stringValue: 'frontend' } },
          ],
        },
        scopeLogs: [{
          scope: { name: 'opentelemetry.miniprogram.events', version: '1.0.0' },
          logRecords: [{
            timeUnixNano: String(Date.now() * 1e6),
            severityText: 'INFO',
            eventName,
            body: { stringValue: body },
            attributes: Object.entries({ 'event.name': eventName, ...attributes })
              .map(([key, v]) => ({ key, value: { stringValue: String(v) } })),
          }],
        }],
      }],
    },
  });
}`;

const MiniProgram: React.FC<Props> = ({ info }) => {
  const installCmd = `# 在小程序项目根目录执行
  npm install @opentelemetry/sdk-trace-web --save
  # 微信开发者工具中执行"构建 npm"`;
  const initCode = buildMiniProgramInitCode(info.target_id);

  return (
    <div className={styles.guideBox}>
      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>1. 安装 SDK</div>
        <div className={styles.guideDesc}>（占位说明，接入文档待补充）</div>
        <CopyableCode code={installCmd} />
      </div>

      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>2. 配置 request 域名白名单</div>
        <div className={styles.guideDesc}>
          在
          <a href='https://mp.weixin.qq.com' target='_blank' rel='noreferrer' style={{ margin: '0 4px' }}>
            微信公众平台
          </a>
          添加 request 合法域名：<code>/otlp/v1/traces</code>
        </div>
      </div>

      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>3. 初始化 SDK</div>
        <div className={styles.guideDesc}>
          在 <code>app.js</code> 的 <code>onLaunch</code> 中初始化：
        </div>
        <CopyableCode code={initCode} />
      </div>

      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>4. 验证</div>
        <div className={styles.guideDesc}>发布或使用体验版访问后，点击下一步"完成"检测上报状态。</div>
      </div>
    </div>
  );
};

export default MiniProgram;
