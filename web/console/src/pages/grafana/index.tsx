import { Tabs, Badge, Button } from 'antd';
import React, { useState, useEffect, useRef, useMemo, useContext } from 'react';
import { PlusOutlined } from '@ant-design/icons';
import { useHistory } from 'react-router-dom';
import PageLayout from '@/components/pageLayout';
import { parseRange } from '@/components/TimeRangePicker';
import Header from './components/Header';
import styles from './index.module.less';
import moment from 'moment';
import { useQuery, updateCurrentUrlWithParams, getParamsFromUrl } from '@/utils';
import { CommonStateContext } from '@/App';
import Container from './components/Container';
import { data, keyMap, initFilter, MINSTEP_AUTO } from './config';
import CallGraph from './components/CallGraph';
import CustomMonitoring from './components/CustomMonitoring';
import SlowSql from './components/SlowSql';
import LogModule from '@/pages/log';
import AlertRulesList from './components/AlertRulesList';

const initFilterFc = () => {
  let json: any = getParamsFromUrl();
  return {
    instance: json?.instance || '',
  };
};

function index() {
  const history = useHistory();
  const [filter, setFilter] = useState<any>(initFilterFc);
  const [urlData, setUrlData] = useState<any>(data);
  const [refreshKey, setRefreshKey] = useState(1);
  const [activeKey, setActiveKey] = useState('overview');
  const timer = useRef<any>(null);
  const urlQuery = useQuery();
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);

  const componentMap = {
    callgraph: <CallGraph filter={filter} />,
    customMonitoring: <CustomMonitoring filter={filter} />,
    SlowSql: <SlowSql filter={filter} />,
    log: <LogModule filter={filter} />,
    alertRules: <AlertRulesList from='apm' filter={filter} />,
  };

  useEffect(() => {
    if (commonHeader && Object.keys(commonHeader)?.length) {
      setFilter({ ...filter, ...commonHeader });
    }
  }, [commonHeader]);

  useEffect(() => {
    filterChange(filter);
  }, [filter]);

  useEffect(() => {
    let json: any = getParamsFromUrl();
    if (json?.type) {
      setActiveKey(json.type);
    }
  }, []);

  const setUrl = (activeKey) => {
    let params = {
      ...filter,
      type: activeKey,
    };
    updateCurrentUrlWithParams(params);
  };

  const filterChange = (filter) => {
    let url = '';

    for (const key in filter) {
      if (key === 'range') {
        let parseTime = parseRange(filter.range);
        let from = moment(parseTime.start).toISOString();
        let to = moment(parseTime.end).toISOString();
        url += `&from=${from}&to=${to}`;
      } else if (key === 'autoRefresh' && filter[key]) {
        url += `&refresh=30s`;
      } else if (keyMap[key] && filter[key]) {
        url += '&' + keyMap[key] + '=' + filter[key];
      }
    }

    console.log('url', url);

    setUrlData(() =>
      data.map((e) => {
        return {
          label: e.label,
          url: e.url + url,
          key: e.key,
          new: e.new,
        };
      }),
    );
  };

  const onChange = (val) => {
    console.log('val', val);
    setFilter(val);
    setCommonHeader(val);
  };

  const onTabChange = (key) => {
    setActiveKey(key);
    setUrl(key);
  };

  const content = useMemo(() => {
    const arr = urlData.map((e) => {
      let label = <div>{e.label}</div>;

      // 为SQL tab添加new标识
      if (e.new) {
        label = (
          <div>
            {e.label}
            <Badge
              count='NEW'
              style={{
                marginLeft: 8,
                backgroundColor: '#52c41a',
                fontSize: '10px',
                padding: '0 4px',
                height: '16px',
                lineHeight: '16px',
              }}
            />
          </div>
        );
      }

      return {
        label: label,
        key: e.key,
        children: componentMap[e.key] ? componentMap[e.key] : <Container url={e.url as string} type={e.key} filter={filter} />,
      };
    });
    return arr;
  }, [urlData, refreshKey]);

  return (
    <PageLayout title={'APM看板'}>
      <div className={`${styles.container} grafana`} key={refreshKey}>
        <div className={styles.wrapper}>
          <div className={styles.topBar}>
            <Header filter={filter} onChange={(val) => onChange(val)} refresh={() => setRefreshKey((key) => key + 1)} />
          </div>
          <Tabs onChange={(val) => onTabChange(val)} activeKey={activeKey} items={content} />
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
