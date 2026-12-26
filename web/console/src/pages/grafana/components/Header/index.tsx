import React, { useState, useEffect, useMemo, useContext } from 'react';
import { AutoComplete, Select, Space, Checkbox, Dropdown, Tooltip } from 'antd';
import TimeRangePicker from '@/components/TimeRangePicker';
import { getServices, getServicesByProject } from '@/services/trace';
import { SyncOutlined, DownOutlined } from '@ant-design/icons';
import type { MenuProps } from 'antd';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import { GetMetricLabel } from '@/services/metric';
import styles from './index.module.less';
import { InitTime, InitTime2 } from '../../config';
import { CommonStateContext } from '@/App';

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
  filter: any;
  onChange: (val) => void;
  refresh?: () => void;
  needRefresh?: boolean;
  needIp?: boolean;
  needMinStep?: boolean;
}

function index(props: Props) {
  const [serviceList, setServiceList] = useState<any[]>([]);
  const { filter, onChange, refresh, needRefresh = true, needIp = true, needMinStep = false } = props;
  const [space, setSpace] = useState('');
  const [ipList, setIpList] = useState([]);
  const [timeList, setTimeList] = useState(InitTime);
  const { businessGroup } = useContext(CommonStateContext);

  useEffect(() => {
    // getServices().then((res) => {
    //   let arr = res?.data?.map((e) => {
    //     return {
    //       label: e,
    //       value: e,
    //     };
    //   });
    //   setServiceList(arr);
    // });
    if (businessGroup?.id) {
      getServicesByProject({
        project_id: businessGroup?.id,
        target_types: 'backend',
      }).then((res) => {
        console.log('getServicesByProject', res);
        let arr = res?.data?.list;
        if (arr) {
          arr = arr.map((e) => {
            return {
              label: e.target_id,
              value: e.target_id,
            };
          });
          console.log('arr', arr);
          setServiceList(arr);
        }
      });
    }
  }, [businessGroup]);

  useEffect(() => {
    if (filter?.service_name && serviceList.length) {
      const exists = serviceList.some((item) => item.value === filter?.service_name);
      if (!exists) {
        onChange({
          ...filter,
          service_name: serviceList[0].value,
          instance: '',
        });
      }
    }
  }, [serviceList, filter?.service_name]);

  useEffect(() => {
    setSpace(filter?.namespace);
    if (filter?.service_name && filter?.namespace) {
      getIpList();
    }
  }, [filter]);

  const getIpList = () => {
    if (!filter?.range) {
      return;
    }
    let parseTime = parseRange(filter?.range);
    const start = moment(parseTime.start).unix();
    const end = moment(parseTime.end).unix();
    GetMetricLabel({
      query: `count by (service_instance_id) ({service_name="${filter.service_name}", service_namespace="${filter.namespace}", service_instance_id!=""})`,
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

  return (
    <div className={styles.header}>
      <div className={styles.left}>
        <div>
          <span className={styles.label}>服务名:</span>
          <Select
            style={{ width: 200 }}
            showSearch
            value={filter?.service_name}
            options={serviceList}
            placeholder='请选择服务名'
            filterOption={(inputValue, option: any) => option!.value.toUpperCase().indexOf(inputValue.toUpperCase()) !== -1}
            onChange={(val) => {
              onChange({
                ...filter,
                service_name: val,
                instance: '',
              });
            }}
          />
        </div>
        {needIp && (
          <div className={styles.ip}>
            <span className={styles.label}>IP:</span>
            <Select
              style={{ width: 200 }}
              showSearch
              allowClear
              value={filter?.instance}
              options={ipList}
              placeholder='请选择ip'
              filterOption={(inputValue, option: any) => option!.value.toUpperCase().indexOf(inputValue.toUpperCase()) !== -1}
              onChange={(val) => {
                onChange({
                  ...filter,
                  instance: val,
                });
              }}
            />
          </div>
        )}
      </div>
      {/* <Space className={styles.right}>
        <Dropdown
          menu={{
            items,
            selectable: true,
            defaultSelectedKeys: [filter?.namespace],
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
          value={filter?.range}
          onChange={(val) => {
            console.log('val', val);
            onChange({
              ...filter,
              range: val,
            });
          }}
          dateFormat='YYYY-MM-DD HH:mm:ss'
        />
        {needRefresh ? (
          <div className={styles.borderItem}>
            <Space>
              <Tooltip title='刷新'>
                <SyncOutlined className={styles.refresh} onClick={() => refresh && refresh()} />
              </Tooltip>
              {filter?.autoRefresh && <span>自动刷新</span>}
              <Dropdown
                menu={{
                  items: refreshItems,
                  onClick: refreshItemClick,
                }}
                trigger={['click']}
              >
                <Tooltip title='自动刷新'>
                  <DownOutlined style={{ fontSize: '12px' }} />
                </Tooltip>
              </Dropdown>
            </Space>
          </div>
        ) : (
          <></>
        )}
        {needMinStep && (
          <Tooltip title='数据打点间隔'>
            <Select
              style={{ width: 70 }}
              value={filter?.minstep}
              options={timeList}
              onChange={(val) => {
                onChange({
                  ...filter,
                  minstep: val,
                });
              }}
            />
          </Tooltip>
        )}
      </Space> */}
    </div>
  );
}

export default index;
