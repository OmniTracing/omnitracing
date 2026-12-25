import React from 'react';
import { CloudServerOutlined, MobileOutlined } from '@ant-design/icons';
import { SERVICE_TYPES, ServiceType } from '../config';
import styles from '../index.module.less';

const IconMap: Record<string, React.ReactNode> = {
  CloudServerOutlined: <CloudServerOutlined />,
  MobileOutlined: <MobileOutlined />,
};

interface Props {
  value?: ServiceType['key'];
  onChange: (key: ServiceType['key']) => void;
}

const StepType: React.FC<Props> = ({ value, onChange }) => {
  return (
    <div className={styles.cardList}>
      {SERVICE_TYPES.map((t) => (
        <div key={t.key} className={`${styles.card} ${value === t.key ? styles.cardActive : ''}`} onClick={() => onChange(t.key)}>
          <div className={styles.cardIcon}>{IconMap[t.icon]}</div>
          <div className={styles.cardTitle}>{t.label}</div>
          <div className={styles.cardDesc}>{t.desc}</div>
        </div>
      ))}
    </div>
  );
};

export default StepType;
