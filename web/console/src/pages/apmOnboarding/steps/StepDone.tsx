import React, { useState } from 'react';
import { Result, Button, Spin, message } from 'antd';
import { CheckCircleFilled, ClockCircleOutlined } from '@ant-design/icons';
import styles from '../index.module.less';

interface Props {
  onFinish: () => void;
  onBackToList: () => void;
}

const StepDone: React.FC<Props> = ({ onFinish, onBackToList }) => {
  const [status, setStatus] = useState<'idle' | 'checking' | 'pending' | 'success'>('idle');
  const [msg, setMsg] = useState<string>('');

  return (
    <div className={styles.doneWrap}>
      <Result
        status='success'
        icon={<CheckCircleFilled style={{ color: '#00b578' }} />}
        title='接入成功'
        subTitle={msg}
        extra={[
          <Button type='primary' key='list' onClick={onBackToList}>
            返回 APM 看板
          </Button>,
          <Button key='again' onClick={onFinish}>
            继续接入其他对象
          </Button>,
        ]}
      />
    </div>
  );
};

export default StepDone;
