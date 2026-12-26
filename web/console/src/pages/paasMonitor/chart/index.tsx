import React, { useState, useEffect, useContext } from 'react';
import PageLayout from '@/components/pageLayout';
import { getMetricsMap } from '@/services/paasMonitor';
import Filter from './components/Filter';
import Sider from './components/Sider';
import Dashboard from './components/Dashboard';
import styles from './index.module.less';
import moment from 'moment';
import { CommonStateContext } from '@/App';
import { parseRange } from '@/components/TimeRangePicker';
import { useQuery, updateMultipleKeys, convertToSeconds } from '@/utils';
import { MINSTEP_AUTO } from '@/components/FilterHeader/config';

function index() {
  const [filter, setFilter] = useState<any>({});
  const [config, setConfig] = useState<unknown[]>([]);
  const [activeChart, setActiveChart] = useState<any>({});
  const [key, setKey] = useState(1);
  const urlQuery = useQuery();
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);

  const onChange = (e: any) => {
    const params = { ...filter, ...e };

    const saveParams = {
      service_name: params.service,
    };

    if (saveParams.service_name === '-') {
      delete saveParams.service_name;
    }

    console.log('saveParams', saveParams, params);

    if (saveParams.service_name) {
      setCommonHeader({ ...commonHeader, service_name: saveParams.service_name });
    }

    setFilter(params);
  };

  const refresh = () => {
    setKey(key + 1);
  };

  useEffect(() => {
    if (!filter.namespace) {
      return;
    }
    getMetricsMap({ env: filter.namespace })
      .then((res) => {
        setConfig(Array.isArray(res) ? res : []);
      })
      .catch(() => setConfig([]));
  }, [filter.namespace]);

  useEffect(() => {
    let headerObj: any = {};
    console.log('commonHeader', commonHeader);
    if (Object.keys(commonHeader).length) {
      headerObj = { ...headerObj, ...commonHeader };
      setFilter((fileter) => ({ ...fileter, ...headerObj }));
    }
  }, [commonHeader]);

  return (
    <PageLayout title='数据查询'>
      <div>
        <div className={styles.container}>
          <Filter onChange={onChange} filter={filter} refresh={refresh} />
          <div className='flex py-3 flex-1 h-full overflow-hidden'>
            <Sider type={filter.pass} config={config} setActiveChart={(val) => setActiveChart(val)} />
            <Dashboard key={key} filter={filter} config={config} activeChart={activeChart} />
          </div>
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
