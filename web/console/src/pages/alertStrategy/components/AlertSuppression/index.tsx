import React from 'react';
import GroupConfig from './GroupConfig';
import Convergence from './Convergence';
import { Space, Tooltip } from 'antd';
import MuteRule from './MuteRule';
import SuppressionRule from './SuppressionRule';
import { QuestionCircleOutlined } from '@ant-design/icons';

const AlertSuppression = () => {
  return (
    <div
      style={{
        maxHeight: 'calc(100vh - 180px)',
        overflowY: 'auto',
      }}
    >
      <Space direction='vertical' size='middle' style={{ width: '100%' }}>
        <h4>
          告警聚合
          <Tooltip placement='topLeft' title='将相似告警聚合为故障，减少通知频次，提升处理效率'>
            <QuestionCircleOutlined />
          </Tooltip>
        </h4>
        <GroupConfig></GroupConfig>

        <h4 className='mt-5'>故障收敛</h4>
        <Convergence></Convergence>

        <h4 className='mt-5'>静默规则</h4>
        <MuteRule></MuteRule>

        <h4 className='mt-5'>抑制规则</h4>
        <SuppressionRule></SuppressionRule>
      </Space>
    </div>
  );
};

export default AlertSuppression;
