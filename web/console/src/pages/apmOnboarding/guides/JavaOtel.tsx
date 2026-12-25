import React from 'react';
import CopyableCode from './CopyableCode';
import styles from '../index.module.less';

interface Props {
  info: {
    target_id: string;
    git_url: string;
  };
}

const JavaOtel: React.FC<Props> = ({ info }) => {
  const jvmArgs = `-javaagent:/path/to/opentelemetry-javaagent.jar \\
-Dotel.service.name=${info.target_id} \\
-Dotel.resource.attributes=vcs.repository.url=${info.target_id},deployment.environment=${info.target_id} \\
-Dotel.exporter.otlp.endpoint=${info.target_id} \\
-Dotel.exporter.otlp.headers=Authorization=Bearer\\ ${info.target_id} \\
-Dotel.exporter.otlp.protocol=grpc`;

  const dockerCmd = `docker run -d \\
  -e JAVA_TOOL_OPTIONS="-javaagent:/opt/otel/opentelemetry-javaagent.jar" \\
  -e OTEL_SERVICE_NAME=${info.target_id} \\
  -e OTEL_EXPORTER_OTLP_ENDPOINT=${info.target_id} \\
  your-image:tag`;

  return (
    <div className={styles.guideBox}>
      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>1. 下载 OpenTelemetry Java Agent</div>
        <div className={styles.guideDesc}>
          从
          <a
            href='https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases'
            target='_blank'
            rel='noreferrer'
            style={{ margin: '0 4px' }}
          >
            官方仓库
          </a>
          下载最新版 <code>opentelemetry-javaagent.jar</code>（占位说明，接入文档待补充）。
        </div>
      </div>

      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>2. 添加 JVM 启动参数</div>
        <div className={styles.guideDesc}>在应用启动命令中追加以下参数：</div>
        <CopyableCode code={jvmArgs} />
      </div>

      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>3. Docker/K8s 环境（可选）</div>
        <div className={styles.guideDesc}>如果使用容器部署，可通过环境变量注入配置：</div>
        <CopyableCode code={dockerCmd} />
      </div>

      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>4. 验证</div>
        <div className={styles.guideDesc}>启动应用并产生流量后，点击下一步"完成"，我们将自动检测数据上报状态。</div>
      </div>
    </div>
  );
};

export default JavaOtel;
