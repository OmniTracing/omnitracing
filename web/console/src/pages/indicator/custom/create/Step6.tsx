import { Button, Result } from 'antd';
import React from 'react';
import { useHistory } from 'react-router-dom';

interface Props {
  current: number;
  config: any;
}

const Step6: React.FC<Props> = ({ current, config }) => {
  const history = useHistory();

  const goList = () => {
    if (config?.source === 'CUSTOM') {
      history.replace('/indicator/custom');
    } else {
      history.replace('/indicator/system');
    }
  };

  return (
    <div style={{ display: current === 5 ? 'block' : 'none' }}>
      <Result
        status='success'
        title='创建 指标组成功'
        extra={[
          <Button type='primary' onClick={() => goList()}>
            确定
          </Button>,
        ]}
      />
    </div>
  );
};

export default Step6;
