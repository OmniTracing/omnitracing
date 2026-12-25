import React, { useMemo } from 'react';
import { SERVICE_TYPES, ServiceType, StackItem } from '../config';
import styles from '../index.module.less';

interface Props {
  serviceType: ServiceType['key'];
  value?: string;
  onChange: (key: string) => void;
}

const StepStack: React.FC<Props> = ({ serviceType, value, onChange }) => {
  const stacks = useMemo<StackItem[]>(() => {
    return SERVICE_TYPES.find((s) => s.key === serviceType)?.stacks || [];
  }, [serviceType]);

  return (
    <div className={styles.cardList}>
      {stacks.map((stack) => {
        const disabled = !stack.enabled;
        return (
          <div
            key={stack.key}
            className={`${styles.card} ${value === stack.key ? styles.cardActive : ''} ${disabled ? styles.cardDisabled : ''}`}
            onClick={() => !disabled && onChange(stack.key)}
          >
            {disabled && <span className={styles.disabledTag}>敬请期待</span>}
            <div className={styles.cardTitle}>
              {stack.label}
              {stack.tag && <span className={styles.cardTag}>{stack.tag}</span>}
            </div>
            <div className={styles.cardDesc}>{stack.desc}</div>
          </div>
        );
      })}
    </div>
  );
};

export default StepStack;
