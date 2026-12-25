/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import React, { useEffect, useState, createContext, useRef } from 'react';
import { BrowserRouter as Router, Switch, Route } from 'react-router-dom';
// Modal 会被注入的代码所使用，请不要删除
import { ConfigProvider, Modal, Spin } from 'antd';
import zhCN from 'antd/lib/locale/zh_CN';
import enUS from 'antd/lib/locale/en_US';
import 'antd/dist/antd.less';
import '@formily/antd/dist/antd.css';
import { useTranslation } from 'react-i18next';
import _ from 'lodash';
import TaskOutput from '@/pages/taskOutput';
import TaskHostOutput from '@/pages/taskOutput/host';
import { getAuthorizedDatasourceCates, Cate } from '@/components/AdvancedWrap';
import { GetProfile } from '@/services/account';
import { getBusiGroups, getDatasourceBriefList, getLabelKeys, getUserProjects } from '@/services/common';
import { getLicense } from '@/components/AdvancedWrap';
import { getVersions } from '@/components/pageLayout/Version/services';
import { getCleanBusinessGroupIds, getDefaultBusinessGroupKey } from '@/components/BusinessGroup';
import { getN9eConfig } from '@/pages/siteSettings/services';
import { getUserList } from '@/services/common';
import HeaderMenu from './components/menu/SideMenu';
import PageWrapper from '@/components/PageWrapper';
import Content from './routers';
import 'highcharts/modules/no-data-to-display';
import 'highcharts/modules/annotations';
import Highcharts from 'highcharts';
import 'highcharts/modules/boost';
import { MINSTEP_AUTO } from './components/FilterHeader/config';

// @ts-ignore
import useIsPlus from 'plus:/components/useIsPlus';
// @ts-ignore
import CustomerServiceFloatButton from 'plus:/components/CustomerServiceFloatButton';

import './App.less';
import './global.variable.less';

// Telemetry SDKs removed for open-source distribution.
const isLocal = import.meta.env.DEV;
interface IProfile {
  admin?: boolean;
  nickname: string;
  role: string;
  roles: string[];
  username: string;
  email: string;
  phone: string;
  id: number;
  portrait: string;
  contacts: { string?: string };
}

interface Datasource {
  id: number;
  name: string;
  plugin_type: string;
}

export interface ICommonState {
  datasourceCateOptions: Cate[];
  groupedDatasourceList: {
    [index: string]: Datasource[];
  };
  datasourceList: Datasource[];
  setDatasourceList: (list: Datasource[]) => void;
  busiGroups: {
    name: string;
    id: number;
  }[];
  setBusiGroups: (groups: { name: string; id: number }[]) => void;
  curBusiId: number;
  setCurBusiId: (id: number) => void;
  businessGroup: {
    key?: string; // 业务组组件本身的key
    ids?: string; // 逗号分割 'id1,id2,id3'
    id?: number; // 叶子节点的id 用于兼容旧的代码
    isLeaf?: boolean;
  };
  businessGroupOnChange: (key: string) => void;
  profile: IProfile;
  setProfile: (profile: IProfile) => void;
  licenseRulesRemaining?: number;
  licenseExpireDays?: number;
  licenseExpired: boolean;
  versions: {
    version: string;
    github_verison: string;
    newVersion: boolean;
  };
  feats?: {
    fcBrain: boolean;
    plugins: any[];
  };
  isPlus: boolean;
  siteInfo?: { [index: string]: string };
  sideMenuBgMode: string;
  setSideMenuBgMode: (color: string) => void;
  labelKeys?: {
    labels: {
      label: string;
      value: string;
    }[];
    props: {
      label: string;
      value: string;
    }[];
  };
  labelKeyMap?: object;
  userList?: any[];
  commonHeader?: any;
  setCommonHeader?: any;
}

Highcharts.setOptions({
  lang: {
    contextButtonTitle: '图表导出菜单',
    downloadCSV: '下载CSV',
    downloadXLS: '下载Excel',
    viewData: '查看数据表格',
    printChart: '打印图表',
    downloadPNG: '下载PNG图片',
    downloadJPEG: '下载JPEG图片',
    downloadPDF: '下载PDF文档',
    downloadSVG: '下载SVG矢量图',
    exitFullscreen: '退出全屏',
    hideData: '隐藏数据表',
    loading: '数据加载中...',
    months: ['一月', '二月', '三月', '四月', '五月', '六月', '七月', '八月', '九月', '十月', '十一月', '十二月'],
    noData: '暂无可用数据',
    // numericSymbols: ['万', '亿'],
    resetZoom: '重置缩放',
    resetZoomTitle: '重置缩放比例',
    shortMonths: ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'],
    thousandsSep: ',',
    weekdays: ['周日', '周一', '周二', '周三', '周四', '周五', '周六'],
  },
  credits: { enabled: true, text: '数据来源' },
  xAxis: {
    type: 'datetime',
    // 时间轴标签格式
    dateTimeLabelFormats: {
      millisecond: '%H:%M:%S.%L', // 23:59:59.999
      second: '%H:%M:%S', // 23:59:59
      minute: '%H:%M', // 23:59
      hour: '%H:%M', // 23:00
      day: '%Y-%m-%d', // 2024-03-15
      week: '%Y-%m-%d', // 2024-03-15
      month: '%Y-%m', // 2024-03
      year: '%Y', // 2024
    },
  },
  tooltip: {
    dateTimeLabelFormats: {
      millisecond: '%H:%M:%S.%L',
      second: '%Y-%m-%d %H:%M:%S',
      minute: '%Y-%m-%d %H:%M',
      hour: '%Y-%m-%d %H:%M',
      day: '%Y-%m-%d',
      week: '%Y-%m-%d',
      month: '%Y-%m',
      year: '%Y',
    },
  },
  plotOptions: {
    series: {
      boostThreshold: 10000,
    },
  },
});

// 可以匿名访问的路由 TODO: job-task output 应该也可以匿名访问
const anonymousRoutes = ['/login', '/callback', '/chart', '/dashboards/share/'];
// 判断是否是匿名访问的路由
const anonymous = _.some(anonymousRoutes, (route) => location.pathname.startsWith(route));
// 初始化数据 context
export const CommonStateContext = createContext({} as ICommonState);

const splitLabelKeys = (labelKeys: { label: string; value: string }[]) =>
  (labelKeys || []).reduce(
    (pre, current) => {
      if (current.value.startsWith('labels.')) pre.labels.push(current);
      else pre.props.push(current);
      return pre;
    },
    { props: [] as { label: string; value: string }[], labels: [] as { label: string; value: string }[] },
  );

function App() {
  const { t, i18n } = useTranslation();
  const isPlus = useIsPlus();
  const initialized = useRef(false);
  const defaultBusinessGroupKey = getDefaultBusinessGroupKey();
  // 白屏自动检测测试：通过 sessionStorage 标记触发，渲染空白内容让 Aegis 白屏插件在页面加载后自动检测并上报
  const [isBlankScreenTest, setIsBlankScreenTest] = useState(() => sessionStorage.getItem('__test_blank_screen__') === '1');
  const [commonState, setCommonState] = useState<ICommonState>({
    datasourceCateOptions: [],
    groupedDatasourceList: {},
    datasourceList: [],
    setDatasourceList: (datasourceList) => {
      setCommonState((state) => ({ ...state, datasourceList, groupedDatasourceList: _.groupBy(datasourceList, 'plugin_type') }));
    },
    busiGroups: [],
    setBusiGroups: (busiGroups) => {
      setCommonState((state) => ({ ...state, busiGroups }));
    },
    curBusiId: window.localStorage.getItem('curBusiId') ? Number(window.localStorage.getItem('curBusiId')) : 0,
    setCurBusiId: (id: number) => {
      window.localStorage.setItem('curBusiId', String(id));
      setCommonState((state) => ({ ...state, curBusiId: id }));
    },
    businessGroup: {
      key: '',
      ids: '',
      id: 0,
      isLeaf: true,
    },
    businessGroupOnChange: (key: string) => {
      window.localStorage.setItem('curBusiId', key);
      window.localStorage.setItem('businessGroupKey', key);
      const ids = getCleanBusinessGroupIds(key);
      setCommonState((state) => ({
        ...state,
        businessGroup: {
          key,
          ids,
          id: _.map(_.split(ids, ','), _.toNumber)?.[0],
          isLeaf: !_.startsWith(key, 'group,'),
        },
      }));
    },
    profile: {} as IProfile,
    setProfile: (profile: IProfile) => {
      setCommonState((state) => ({ ...state, profile }));
    },
    licenseExpired: false,
    versions: {
      version: '',
      github_verison: '',
      newVersion: false,
    },
    isPlus,
    sideMenuBgMode: 'dark',
    setSideMenuBgMode: (mode: string) => {
      window.localStorage.setItem('sideMenuBgMode', mode);
      setCommonState((state) => ({ ...state, sideMenuBgMode: mode }));
    },
    commonHeader: {},
    setCommonHeader: (data) => {
      localStorage.setItem('traceHeader', JSON.stringify(data));
      setCommonState((state) => ({ ...state, commonHeader: data }));
    },
  });

  useEffect(() => {
    (async () => {
      try {
        const iconLink = document.querySelector("link[rel~='icon']") as any;
        let siteInfo;
        const siteInfoStr = await getN9eConfig('site_info');
        if (siteInfoStr) {
          try {
            siteInfo = JSON.parse(siteInfoStr);
          } catch (e) {
            console.error(e);
          }
        }
        document.title = siteInfo?.page_title || 'OmniTracing';
        if (iconLink) {
          iconLink.href = siteInfo?.menu_small_logo_url || '/image/favicon.ico';
        }
        // 非匿名访问，需要初始化一些公共数据
        if (!anonymous) {
          const profileRes = await GetProfile();
          const profile = profileRes?.dat;
          if (!profile) return;
          const projectRes = await getUserProjects();
          const projectList = Array.isArray(projectRes?.data)
            ? projectRes.data
            : Array.isArray(projectRes?.dat)
            ? projectRes.dat
            : [];
          // const { dat: busiGroups } = await getBusiGroups();
          const datasourceList = await getDatasourceBriefList();
          const { licenseRulesRemaining, licenseExpireDays, feats } = await getLicense(t);
          let versions = { version: '', github_verison: '', newVersion: false };
          if (!isPlus) {
            versions = await getVersions();
          }
          let defaultBusiId = commonState.curBusiId || projectList[0]?.id;
          if (!projectList.some((item) => item && item.id === defaultBusiId)) {
            window.localStorage.removeItem('curBusiId');
            defaultBusiId = projectList[0]?.id;
          }
          window.localStorage.setItem('curBusiId', String(defaultBusiId));
          initialized.current = true;
          setCommonState((state) => {
            return {
              ...state,
              profile,
              busiGroups: projectList,
              datasourceCateOptions: getAuthorizedDatasourceCates(feats, isPlus),
              groupedDatasourceList: _.groupBy(datasourceList, 'plugin_type'),
              datasourceList: datasourceList,
              curBusiId: defaultBusiId,
              licenseRulesRemaining,
              licenseExpireDays,
              licenseExpired: licenseExpireDays !== undefined && licenseExpireDays <= 0,
              versions,
              feats,
              siteInfo,
              businessGroup: {
                key: defaultBusiId,
                ids: defaultBusiId,
                id: Number(defaultBusiId),
                isLeaf: true,
              },
            };
          });
        } else {
          const datasourceList = !location.pathname.startsWith('/login') ? await getDatasourceBriefList() : [];
          initialized.current = true;
          setCommonState((state) => {
            return {
              ...state,
              groupedDatasourceList: _.groupBy(datasourceList, 'plugin_type'),
              datasourceList: datasourceList,
              siteInfo,
            };
          });
        }
        getUserList('').then((res) => {
          const arr = res.map((e) => {
            return {
              key: e.username,
              ...e,
            };
          });
          setCommonState((state) => {
            return {
              ...state,
              userList: arr,
            };
          });
        });
        const labelKeys = await getLabelKeys();
        const labelKeyMap = {};
        labelKeys.forEach((e) => {
          labelKeyMap[e.value] = e.label;
        });
        setCommonState((state) => {
          return {
            ...state,
            labelKeyMap,
            labelKeys: splitLabelKeys(labelKeys),
          };
        });
      } catch (error) {
        console.error(error);
      }
    })();
  }, []);

  // 初始化中：渲染铺满视口的加载占位，而非返回 null。
  if (!initialized.current) {
    return (
      <div
        style={{
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          height: '100vh',
          width: '100%',
          background: '#f5f5f5',
        }}
      >
        <Spin size='large' />
        <div style={{ marginTop: 16, color: '#999' }}>页面加载中...</div>
      </div>
    );
  }

  return (
    <div className='App'>
      <CommonStateContext.Provider value={commonState}>
        <ConfigProvider locale={i18n.language == 'en_US' ? enUS : zhCN}>
          <Router>
            <Switch>
              <Route exact path='/job-task/:busiId/output/:taskId/:outputType' component={TaskOutput} />
              <Route exact path='/job-task/:busiId/output/:taskId/:host/:outputType' component={TaskHostOutput} />
              <>
                <PageWrapper>
                  <Content />
                </PageWrapper>
              </>
            </Switch>
          </Router>
        </ConfigProvider>
      </CommonStateContext.Provider>
      {import.meta.env.VITE_IS_ENT !== 'true' && import.meta.env.VITE_IS_PRO === 'true' && <CustomerServiceFloatButton />}
    </div>
  );
}

export default App;
