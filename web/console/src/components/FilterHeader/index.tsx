import React, { useState, useEffect, useMemo, useContext } from 'react';
import { AutoComplete, Select, Space, Checkbox, Dropdown, Tooltip } from 'antd';
import TimeRangePicker from '@/components/TimeRangePicker';
import { getServices } from '@/services/trace';
import { SyncOutlined, DownOutlined } from '@ant-design/icons';
import type { MenuProps } from 'antd';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import { GetMetricLabel } from '@/services/metric';
import { CommonStateContext } from '@/App';
import { useQuery, updateCurrentUrlWithParams, getParamsFromUrl, isPlainObject, convertToSeconds } from '@/utils';
import { eventBus } from '@/utils/eventBus';
import styles from './index.module.less';
import { InitTime, InitTime2, initFilter, MINSTEP_AUTO } from './config';

const CACHE_KEY = 'dashboard_apm';

const items: MenuProps['items'] = [
  {
    key: 'prod',
    label: (
      <div>
        <span className={`${styles.prefix} ${styles.prod}`}>正</span>正式环境
      </div>
    ),
  },
  {
    key: 'grey',
    label: (
      <div>
        <span className={`${styles.prefix} ${styles.grey}`}>灰</span>灰度环境
      </div>
    ),
  },
  {
    key: 'pre',
    label: (
      <div>
        <span className={`${styles.prefix} ${styles.pre}`}>预</span>预发环境
      </div>
    ),
  },
  {
    key: 'uat',
    label: (
      <div>
        <span className={`${styles.prefix} ${styles.uat}`}>测</span>测试环境
      </div>
    ),
  },
  {
    key: 'demo',
    label: (
      <div>
        <span className={`${styles.prefix} ${styles.demo}`}>演</span>演示环境
      </div>
    ),
  },
];

const refreshItems: MenuProps['items'] = [
  {
    label: '开启',
    key: '1',
  },
  {
    label: '关闭',
    key: '2',
  },
];

const spaceMap = {
  demo: '演示',
  uat: '测试',
  pre: '预发',
  grey: '灰度',
  prod: '正式',
};

interface Props {
  filter?: any;
  onChange?: (val) => void;
  needRefresh?: boolean;
  needIp?: boolean;
  needMinStep?: boolean;
}

function index(props: Props) {
  const [serviceList, setServiceList] = useState([]);
  const { onChange, needRefresh = true, needIp = true, needMinStep = true } = props;
  const [space, setSpace] = useState('');
  const [ipList, setIpList] = useState([]);
  const [timeList, setTimeList] = useState(InitTime);
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);
  const urlQuery = useQuery();

  const setUrl = () => {
    let params = {
      ...commonHeader,
    };
    updateCurrentUrlWithParams(params);
  };

  useEffect(() => {
    const params: any = getParamsFromUrl();
    let service_name = params.service_name;
    let fe_service_name = params.fe_service_name;
    let range = params.range;
    let namespace = params.namespace;
    let minstep = params.minstep;
    let autoRefresh = params.autoRefresh;
    console.log(service_name, range, namespace, minstep, autoRefresh);

    let traceHeader: any = {};

    if (localStorage.getItem('traceHeader')) {
      try {
        traceHeader = JSON.parse(localStorage.getItem('traceHeader') || '{}');
      } catch (error) {
        traceHeader = {};
      }
    }

    let obj = {
      service_name: service_name || traceHeader?.service_name || initFilter?.service_name,
      fe_service_name: fe_service_name || traceHeader?.fe_service_name || '',
      range: range || traceHeader?.range || initFilter?.range,
      namespace: namespace || traceHeader?.namespace || initFilter?.namespace,
      minstep: minstep || traceHeader?.minstep || initFilter?.minstep,
      autoRefresh: autoRefresh,
      realStep: 0,
    };

    console.log('obj', obj);

    if (!isPlainObject(obj?.range)) {
      obj.range = initFilter?.range;
    }

    if (obj.autoRefresh === undefined) {
      obj.autoRefresh = traceHeader?.autoRefresh === undefined ? initFilter?.autoRefresh : traceHeader?.autoRefresh;
    }

    if (parseInt(obj?.range?.start) == obj?.range?.start) {
      obj.range.start = moment(parseInt(obj?.range?.start)).format('YYYY-MM-DD HH:mm:ss');
    }

    if (parseInt(obj?.range?.end) == obj?.range?.end) {
      obj.range.end = moment(parseInt(obj?.range?.end)).format('YYYY-MM-DD HH:mm:ss');
    }

    // 兼容 URL 中的 ISO 时间字符串（如 2026-09-06T19:00:00.000Z），统一转为 YYYY-MM-DD HH:mm:ss
    const normalizeTime = (t) => (t && typeof t === 'string' && /^\d{4}-\d{2}-\d{2}T/.test(t) ? moment(t).format('YYYY-MM-DD HH:mm:ss') : t);
    obj.range.start = normalizeTime(obj.range.start);
    obj.range.end = normalizeTime(obj.range.end);

    let parseTime = parseRange(obj.range);
    const start = moment(parseTime.start).unix();
    const end = moment(parseTime.end).unix();
    const time = end - start;
    let realStep = Math.floor(time / 720) >= 60 ? Math.floor(time / 720) : 60;
    if (obj.minstep === MINSTEP_AUTO) {
      realStep = realStep;
    } else {
      const second = convertToSeconds(obj.minstep);
      const step = time / second;
      if (step <= 720) {
        realStep = second;
      }
    }

    obj.realStep = realStep;

    setCommonHeader(obj);
  }, []);

  // useEffect(() => {
  //   getServices().then((res) => {
  //     let arr = res?.data?.map((e) => {
  //       return {
  //         label: e,
  //         value: e,
  //       };
  //     });
  //     setServiceList(arr);
  //   });
  // }, []);

  useEffect(() => {
    console.log('commonHeader', commonHeader);
    setSpace(commonHeader?.namespace);
    if (commonHeader?.range) {
      let parseTime = parseRange(commonHeader?.range);
      const start = moment(parseTime.start);
      const end = moment(parseTime.end);
      const diff = end.diff(start, 'minutes');
      if (diff <= 60) {
        setTimeList(InitTime2);
      } else {
        setTimeList(InitTime);
      }
    }
    if (Object.keys(commonHeader).length > 0) {
      setUrl();
    }
  }, [commonHeader]);

  const getIpList = () => {
    if (!commonHeader?.range) {
      return;
    }
    let parseTime = parseRange(commonHeader?.range);
    const start = moment(parseTime.start).unix();
    const end = moment(parseTime.end).unix();
    GetMetricLabel({
      query: `count by (service_instance_id) ({service_name="${commonHeader.service_name}", service_namespace="${commonHeader.namespace}", service_instance_id!=""})`,
      start,
      end,
    }).then((res) => {
      let list: any = [];
      res?.data?.result?.forEach((item) => {
        if (item?.metric?.service_instance_id) {
          list.push({
            label: item.metric?.service_instance_id,
            value: item.metric?.service_instance_id,
          });
        }
      });
      setIpList(list);
    });
  };

  const spaceText = useMemo(() => {
    return spaceMap?.[space];
  }, [space]);

  const itemClick = ({ key }) => {
    setSpace(key);
    setCommonHeader({ ...commonHeader, namespace: key });
  };

  const refreshItemClick = ({ key }) => {
    setCommonHeader({ ...commonHeader, autoRefresh: key === '1' ? true : false });
  };

  const refresh = () => {
    eventBus.emit('refresh');
  };

  const onTimeChange = (val) => {
    let parseTime = parseRange(val);
    const start = moment(parseTime.start);
    const end = moment(parseTime.end);
    const diff = end.diff(start, 'seconds');
    let realStep = Math.floor(diff / 720) >= 60 ? Math.floor(diff / 720) : 60;
    // 将 start/end 格式化为字符串，避免 moment 对象序列化到 URL 时变成 ISO 格式（如 2026-09-06T19:00:00.000Z）
    const formatTime = (t) => (moment.isMoment(t) ? t.format('YYYY-MM-DD HH:mm:ss') : t);
    const range = {
      start: formatTime(val.start),
      end: formatTime(val.end),
    };
    if (commonHeader?.minstep !== MINSTEP_AUTO) {
      const minstep = convertToSeconds(commonHeader?.minstep);
      const num = Math.floor(diff / minstep);
      console.log('diff', diff, minstep, num);
      if (num > 720) {
        setCommonHeader({ ...commonHeader, range, minstep: MINSTEP_AUTO, realStep });
      } else {
        setCommonHeader({ ...commonHeader, range, realStep: minstep });
      }
    } else {
      setCommonHeader({ ...commonHeader, range, realStep });
    }
  };

  const onStepChange = (val) => {
    let parseTime = parseRange(commonHeader.range);
    const start = moment(parseTime.start);
    const end = moment(parseTime.end);
    const diff = end.diff(start, 'seconds');
    let realStep = Math.floor(diff / 720) >= 60 ? Math.floor(diff / 720) : 60;
    if (val !== MINSTEP_AUTO) {
      const minstep = convertToSeconds(val);
      const num = Math.floor(diff / minstep);
      console.log('diff', diff, minstep, num);
      if (num > 720) {
        setCommonHeader({ ...commonHeader, minstep: MINSTEP_AUTO, realStep });
      } else {
        setCommonHeader({ ...commonHeader, minstep: val, realStep: minstep });
      }
    } else {
      setCommonHeader({ ...commonHeader, minstep: val, realStep });
    }
  };

  return (
    <div className={styles.header}>
      <Space className={styles.right}>
        <Dropdown
          menu={{
            items,
            selectable: true,
            defaultSelectedKeys: [commonHeader?.namespace],
            onClick: itemClick,
          }}
          className={styles.mr10}
        >
          <span>
            <span className={`${styles[space]} ${styles.out} ${styles.prefix}`}>{spaceText}</span> <DownOutlined />
          </span>
        </Dropdown>
        <TimeRangePicker
          localKey={CACHE_KEY}
          value={commonHeader?.range}
          onChange={(val) => {
            console.log('val', val);
            onTimeChange(val);
          }}
          dateFormat='YYYY-MM-DD HH:mm:ss'
          style={{
            border: 'none',
            background: '#3d414c',
            color: '#fff',
          }}
        />
        {needRefresh ? (
          <div className={styles.borderItem}>
            <Space>
              <Tooltip title='刷新'>
                <SyncOutlined className={styles.refresh} onClick={() => refresh && refresh()} />
              </Tooltip>
              {commonHeader?.autoRefresh && <span>自动刷新</span>}
              <Dropdown
                menu={{
                  items: refreshItems,
                  onClick: refreshItemClick,
                }}
                trigger={['click']}
              >
                <Tooltip title='自动刷新' overlayStyle={{ zIndex: 900 }}>
                  <DownOutlined style={{ fontSize: '12px' }} />
                </Tooltip>
              </Dropdown>
            </Space>
          </div>
        ) : (
          <></>
        )}
        {needMinStep && (
          <Tooltip title='数据打点间隔' overlayStyle={{ zIndex: 900 }}>
            <Select
              style={{ width: 70 }}
              value={commonHeader?.minstep}
              options={timeList}
              onChange={(val) => {
                console.log('val', val);
                onStepChange(val);
              }}
              className={styles.stepSelect}
            />
          </Tooltip>
        )}
      </Space>
    </div>
  );
}

export default index;
