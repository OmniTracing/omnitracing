import React from 'react';
import CopyableCode from './CopyableCode';
import styles from '../index.module.less';

interface Props {
  info: {
    target_id: string;
    git_url: string;
  };
}

const Web: React.FC<Props> = ({ info }) => {
  const scriptTag = `<script src="https://unpkg.com/@opentelemetry/sdk-trace-web/build/esm/index.js"></script>
  <script>
      const id = '${info.target_id}'; // 使用前面注册写的英文名
      window.AegisV2 = new Aegis({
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
      });
  </script>`;

  return (
    <div className={styles.guideBox}>
      <div className={styles.guideSection}>
        <div className={styles.guideTitle}>CDN 引入</div>
        <div className={styles.guideDesc}>
          在页面 <code>&lt;head&gt;</code> 中添加以下脚本：
        </div>
        <CopyableCode code={scriptTag} />
      </div>
    </div>
  );
};

export default Web;
