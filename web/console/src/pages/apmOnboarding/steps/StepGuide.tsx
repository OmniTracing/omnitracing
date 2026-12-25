import React from 'react';
import { Alert } from 'antd';
import Web from '../guides/Web';
import MiniProgram from '../guides/MiniProgram';
import styles from '../index.module.less';

interface Props {
  stack: string;
  serviceType?: 'backend' | 'frontend';
  info: {
    target_id: string;
    git_url: string;
  };
}

const StepGuide: React.FC<Props> = ({ stack, serviceType, info }) => {
  const renderInfoRows = () => (
    <div style={{ marginBottom: 16 }}>
      <div className={styles.infoRow}>
        <span className={styles.label}>服务名</span>
        <span className={styles.value}>{info.target_id}</span>
      </div>
      <div className={styles.infoRow}>
        <span className={styles.label}>Git 仓库</span>
        <span className={styles.value}>{info.git_url}</span>
      </div>
      {serviceType === 'frontend' && (
        <div className={styles.infoRow}>
          <span className={styles.label}>上报地址</span>
          <span className={styles.value}>/otlp/v1/traces</span>
        </div>
      )}
    </div>
  );

  const renderGuide = () => {
    switch (stack) {
      case 'java':
        return (
          <a href='https://opentelemetry.io/docs/languages/js/' target='_blank' rel='noopener noreferrer'>
            点击查看 Java 接入指引
          </a>
        );
      case 'web':
        return <Web info={info} />;
      case 'miniProgram':
      case 'mp':
        return <MiniProgram info={info} />;
      default:
        return <Alert type='warning' message='暂无对应技术栈的接入指引' />;
    }
  };

  return (
    <div className={styles.guideBox}>
      <Alert
        type='info'
        showIcon
        message='注册成功，请按以下指引完成 SDK 接入'
        description='下面的接入信息已根据您填写的服务信息生成，可以直接复制使用'
        style={{ marginBottom: 20 }}
      />
      {renderInfoRows()}
      {renderGuide()}
    </div>
  );
};

export default StepGuide;
