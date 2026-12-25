import React, { useState, useEffect, useContext } from 'react';
import { Tabs } from 'antd';
import PageLayout from '@/components/pageLayout';
import TraceSearch from '../List';
import TraceConfig from '../TraceConfig';
import Chart from '../Chart';
import Header from '../../grafana/components/Header';
import styles from './index.module.less';
import moment from 'moment';
import { MINSTEP_AUTO } from '../../grafana/config';
import { CommonStateContext } from '@/App';

import { useQuery, getParamsFromUrl } from '@/utils';

function index() {
  const urlQuery = useQuery();
  const [filter, setFilter] = useState<any>({});
  const [initJson, setInitJson] = useState(null);
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);

  const filterChange = (val) => {
    console.log('filterChange', val);
    setFilter(val);
    setCommonHeader(val);
  };

  useEffect(() => {
    if (Object.keys(commonHeader).length) {
      setFilter({ ...filter, ...commonHeader });
    }
  }, [commonHeader]);

  useEffect(() => {
    let json: any = getParamsFromUrl();
    if (Object.keys(json)?.length) {
      setInitJson(json);
    }
  }, []);

  return (
    <PageLayout title='链路追踪'>
      <div>
        <div style={{ padding: '20px 20px 0' }}>
          <div className={styles.header}>
            <Header filter={filter} onChange={(val) => filterChange(val)} needMinStep needRefresh={false} needIp={false} />
          </div>
          <Tabs
            defaultActiveKey='1'
            items={[
              {
                label: `链路查询`,
                key: '1',
                children: <TraceSearch filter={filter} initJson={initJson} />,
              },
              {
                label: `采样监控`,
                key: '2',
                children: <Chart filter={filter} />,
              },
              {
                label: `采样配置`,
                key: '3',
                children: <TraceConfig filter={filter} />,
              },
            ]}
          />
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
