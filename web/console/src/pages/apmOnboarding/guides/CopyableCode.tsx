import React from 'react';
import { Button, message } from 'antd';
import { CopyOutlined } from '@ant-design/icons';
import styles from '../index.module.less';

interface Props {
  code: string;
  language?: string;
}

const CopyableCode: React.FC<Props> = ({ code }) => {
  const onCopy = () => {
    navigator.clipboard
      .writeText(code)
      .then(() => message.success('已复制到剪贴板'))
      .catch(() => message.error('复制失败，请手动复制'));
  };
  return (
    <div style={{ position: 'relative' }}>
      <pre className={styles.codeBlock}>{code}</pre>
      <Button size='small' icon={<CopyOutlined />} style={{ position: 'absolute', top: 8, right: 8 }} onClick={onCopy}>
        复制
      </Button>
    </div>
  );
};

export default CopyableCode;
