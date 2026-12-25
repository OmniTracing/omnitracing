import React from 'react';
import { CloudServerOutlined, MobileOutlined } from '@ant-design/icons';
import { SERVICE_TYPES, ServiceType } from '../config';
import styles from '../index.module.less';

const IconMap: Record<string, React.ReactNode> = {
  CloudServerOutlined: <CloudServerOutlined />,
  MobileOutlined: <MobileOutlined />,
};

interface Props {
  serviceType?: ServiceType['key'];
  stack?: string;
  onServiceTypeChange: (key: ServiceType['key']) => void;
  onStackChange: (key: string) => void;
  /** 选中技术栈后直接进入下一步 */
  onNext: () => void;
}

const groupTitleStyle: React.CSSProperties = {
  display: 'flex',
  alignItems: 'center',
  gap: 8,
  fontSize: 14,
  fontWeight: 500,
  color: '#1f2329',
  margin: '0 0 12px',
};

const groupDescStyle: React.CSSProperties = {
  fontSize: 12,
  color: '#86909c',
  fontWeight: 400,
  marginLeft: 4,
};

const StepTypeAndStack: React.FC<Props> = ({ stack, onServiceTypeChange, onStackChange, onNext }) => {
  const handlePickStack = (typeKey: ServiceType['key'], stackKey: string, disabled?: boolean) => {
    if (disabled) return;
    onServiceTypeChange(typeKey);
    onStackChange(stackKey);
    onNext();
  };

  return (
    <div>
      {SERVICE_TYPES.map((type, idx) => (
        <div key={type.key} style={{ marginTop: idx === 0 ? 0 : 24 }}>
          <div style={groupTitleStyle}>
            <span style={{ fontSize: 16 }}>{IconMap[type.icon]}</span>
            <span>{type.label}</span>
            <span style={groupDescStyle}>{type.desc}</span>
          </div>
          <div className={styles.cardList}>
            {type.stacks.map((s) => {
              const disabled = !s.enabled;
              const active = stack === s.key;
              return (
                <div
                  key={s.key}
                  className={`${styles.card} ${active ? styles.cardActive : ''} ${disabled ? styles.cardDisabled : ''}`}
                  onClick={() => handlePickStack(type.key, s.key, disabled)}
                >
                  {disabled && <span className={styles.disabledTag}>敬请期待</span>}
                  <div className={styles.cardTitle}>
                    {s.label}
                    {s.tag && <span className={styles.cardTag}>{s.tag}</span>}
                  </div>
                  <div className={styles.cardDesc}>{s.desc}</div>
                </div>
              );
            })}
          </div>
        </div>
      ))}
    </div>
  );
};

export default StepTypeAndStack;
