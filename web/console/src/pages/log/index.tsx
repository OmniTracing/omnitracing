import { Radio } from 'antd';
import React, { useState } from 'react';
import LogSearch from './LogSearch';
import LoginDebug from './LoginDebug';
import LiveTail from './LiveTail';
import LogCluster from './LogCluster';

interface IProps {
  filter: any;
  /** 区分前端 / 后端日志：frontend 为前端监控（Aegis 上报），会展示 type/level 等快捷筛选 */
  feType?: 'frontend' | 'backend';
}

function index(props: IProps) {
  const { filter, feType = 'backend' } = props;
  const [logType, setLogType] = useState(1);

  const onChange = (e) => {
    setLogType(e.target.value);
  };

  return (
    <div style={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
        <Radio.Group onChange={onChange} value={logType}>
          <Radio.Button value={1}>日志查询</Radio.Button>
          <Radio.Button value={2}>实时日志</Radio.Button>
          <Radio.Button value={3}>正文聚类</Radio.Button>
          {feType === 'backend' && <Radio.Button value={4}>登录调试</Radio.Button>}
        </Radio.Group>
      </div>
      <div className='pt-[10px]' style={{ flex: 1, overflow: 'hidden' }}>
        <div style={{ display: logType === 1 ? 'block' : 'none', height: '100%' }}>
          <LogSearch filter={filter} active={logType === 1} feType={feType} />
        </div>
        <div style={{ display: logType === 2 ? 'block' : 'none', height: '100%' }}>
          <LiveTail filter={filter} active={logType === 2} feType={feType} />
        </div>
        <div style={{ display: logType === 3 ? 'block' : 'none', height: '100%' }}>
          <LogCluster filter={filter} active={logType === 3} feType={feType} />
        </div>
        <div style={{ display: logType === 4 ? 'block' : 'none', height: '100%' }}>
          <LoginDebug filter={filter} />
        </div>
      </div>
    </div>
  );
}

export default index;
