import React from 'react';
import CopyableCode from './CopyableCode';
import styles from '../index.module.less';

interface Props {
  info: {
    target_id: string;
    git_url: string;
  };
}

const MiniProgram: React.FC<Props> = ({ info }) => {
  const installCmd = `# 在小程序项目根目录执行
  npm install @opentelemetry/sdk-trace-web --save
  # 微信开发者工具中执行"构建 npm"`;

  const initCode = `
  import Aegis from '@opentelemetry/sdk-trace-web';

  const id = '${info.target_id}'; // 使用前面注册写的英文名
  const AegisV2 = new Aegis({
    id, // 应用名，即上报可观测的唯一标识
    env: 'production', // 不传默认production
    plugin: {
      blankScreen: true, // 默认关闭白屏插件，如需开启，设置为 true
      api: {
        injectTraceHeader: 'traceparent', // 只有配置该项，才可实现前后端日志串联
        injectTraceUrls: [/localhost:17000/], //注意这里是正则哦，根据实际情况，填写请求需要注入 trace 请求头的API对应URL
        apiDetail: true, // 是否需要上报接口的详细信息
      },
    },
  });`;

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
