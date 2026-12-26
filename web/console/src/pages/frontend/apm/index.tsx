import { Tabs, Badge, Button, Dropdown } from 'antd';
import React, { useState, useEffect, useRef, useMemo, useContext } from 'react';
import { PlusOutlined, ExperimentOutlined } from '@ant-design/icons';
import { useHistory, useLocation } from 'react-router-dom';
import PageLayout from '@/components/pageLayout';
import { parseRange } from '@/components/TimeRangePicker';
import Header from './components/Header';
import styles from './index.module.less';
import moment from 'moment';
import { useQuery, updateCurrentUrlWithParams, getParamsFromUrl } from '@/utils';
import { CommonStateContext } from '@/App';
import { data, keyMap, initFilter, MINSTEP_AUTO } from './config';
import CustomMonitoring from './components/CustomMonitoring';
import LogModule from '@/pages/log';
import LogCluster from '@/pages/log/LogCluster';
import AlertRulesList from './components/AlertRulesList';
import Session from './components/Session';
import Overview from './components/Overview';
import PagePerformance from './components/PagePerformance';
import AnomalyAnalysis from './components/AnomalyAnalysis';
import ApiMonitoring from './components/ApiMonitoring';
import PageVisitMonitoring from './components/PageVisitMonitoring';

const FRONTEND_ERROR_CLUSTER_QUERY = 'event.name:exception OR (tags.type:normal AND severity:(ERROR OR SCRIPT_ERROR OR IMAGE_ERROR OR CSS_ERROR OR MEDIA_ERROR))';

const initFilterFc = () => {
  let json: any = getParamsFromUrl();
  return {
    instance: json?.instance || '',
  };
};

function index() {
  const history = useHistory();
  const location = useLocation();
  const [filter, setFilter] = useState<any>(initFilterFc);
  const [urlData, setUrlData] = useState<any>(data);
  const [refreshKey, setRefreshKey] = useState(1);
  const [activeKey, setActiveKey] = useState('overview');
  const timer = useRef<any>(null);
  const urlQuery = useQuery();
  const [initJson, setInitJson] = useState(null);
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);

  const componentMap = {
    overview: <Overview filter={filter} onJumpLog={() => setActiveKey('log')} />,
    pagePerformance: <PagePerformance filter={filter} active={activeKey === 'pagePerformance'} />,
    log: <LogModule filter={filter} feType='frontend' />,
    errorCluster: (
      <LogCluster
        filter={filter}
        active={activeKey === 'errorCluster'}
        feType='frontend'
        fixedQuery={FRONTEND_ERROR_CLUSTER_QUERY}
        showSearchBar={false}
      />
    ),
    alertRules: <AlertRulesList from='apm' filter={filter} />,
    session: <Session filter={filter} initJson={initJson} active={activeKey === 'session'} />,
    apiMonitoring: <ApiMonitoring filter={filter} active={activeKey === 'apiMonitoring'} />,
    pageVisitMonitoring: <PageVisitMonitoring filter={filter} active={activeKey === 'pageVisitMonitoring'} />,
    customMonitoring: <CustomMonitoring filter={filter} active={activeKey === 'customMonitoring'} />,
    anomalyAnalysis: <AnomalyAnalysis filter={filter} active={activeKey === 'anomalyAnalysis'} />,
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
    if (Object.keys(json)?.length) {
      setInitJson(json);
    }
  }, []);

  // 监听路由变化（如总览卡片点击跳转日志查询），在 URL 参数变化时切换对应 Tab
  useEffect(() => {
    const json: any = getParamsFromUrl();
    if (json?.type) {
      setActiveKey(json.type);
    }
  }, [location.search]);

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
      } else {
        filter[key] && (url += '&' + keyMap[key] + '=' + filter[key]);
      }
    }

    console.log('url', url);

    setUrlData(() =>
      data.map((e: any) => {
        return {
          label: e.label,
          url: (e.url || '') + url,
          key: e.key,
          new: e.new,
        };
      }),
    );
  };

  const onChange = (val) => {
    console.log('val', val);
    setFilter(val);
    setCommonHeader?.(val);
  };

  const onTabChange = (key) => {
    setActiveKey(key);
    const params: any = {
      ...filter,
      type: key,
    };
    // 切换到非 Session Tab 时清除 traceId，避免残留参数触发其他页面的 Drawer
    if (key !== 'session') {
      params.traceId = null;
    }
    updateCurrentUrlWithParams(params);
  };

  const content = useMemo(() => {
    const arr = urlData.map((e) => {
      let label = <div>{e.label}</div>;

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
        children: componentMap[e.key] ? componentMap[e.key] : <div />,
      };
    });
    return arr;
  }, [urlData, refreshKey, activeKey]);

  return (
    <PageLayout title={'APM看板'}>
      <div className={`${styles.container} grafana`} key={refreshKey}>
        <div className={styles.wrapper}>
          <div className={styles.topBar}>
            <Header filter={filter} onChange={(val) => onChange(val)} refresh={() => setRefreshKey((key) => key + 1)} />
            {/* <Dropdown
              menu={{
                items: [
                  {
                    key: 'js',
                    label: '测试JS报错',
                    onClick: () => {
                      setTimeout(() => {
                        throw new Error('测试JS错误上报');
                      }, 0);
                    },
                  },
                  {
                    key: 'ajax',
                    label: '测试Ajax报错',
                    onClick: () => {
                      // 请求一个不存在的地址，触发 404，Aegis api 插件会将其采集为 AJAX_ERROR 上报
                      fetch(`/api/alerthub/incident/list123`, { method: 'GET' });
                    },
                  },
                  {
                    key: 'jsLoad',
                    label: '测试JS加载失败',
                    onClick: () => {
                      // 动态加载一个不存在的 JS 文件，触发 script onerror，Aegis 采集为 js 加载失败错误
                      const script = document.createElement('script');
                      script.src = `/__test_js_load_fail__.js?t=${Date.now()}`;
                      script.onerror = () => {
                        script.remove();
                      };
                      document.body.appendChild(script);
                    },
                  },
                  {
                    key: 'css',
                    label: '测试CSS加载失败',
                    onClick: () => {
                      // 动态加载一个不存在的 CSS 文件，触发 link onerror，Aegis 采集为 css 加载失败错误
                      const link = document.createElement('link');
                      link.rel = 'stylesheet';
                      link.href = `/__test_css_load_fail__.css?t=${Date.now()}`;
                      link.onerror = () => {
                        link.remove();
                      };
                      document.head.appendChild(link);
                    },
                  },
                  {
                    key: 'blankScreen',
                    label: '测试白屏（自动检测）',
                    onClick: () => {
                      // 白屏插件只在页面加载后自动采样检测，运行时清空 DOM 无法触发；
                      // 这里设置标记后刷新，让 App 渲染空白内容，Aegis 白屏插件在加载后自动检测并上报
                      sessionStorage.setItem('__test_blank_screen__', '1');
                      window.location.reload();
                    },
                  },
                ],
              }}
            >
              <Button icon={<ExperimentOutlined />}>测试</Button>
            </Dropdown> */}
            <Button type='primary' icon={<PlusOutlined />} onClick={() => history.push('/access?returnTo=/frontend-monitor/apm')}>
              新应用接入
            </Button>
          </div>
          <Tabs onChange={(val) => onTabChange(val)} activeKey={activeKey} items={content} />
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
