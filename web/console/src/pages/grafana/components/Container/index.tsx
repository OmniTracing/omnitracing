import React, { useState, useEffect, useMemo, useRef } from 'react';
import { AutoComplete, Select, Space, Checkbox, Dropdown } from 'antd';
import styles from './index.module.less';
import { GetMetricLabel } from '@/services/metric';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import _ from 'lodash';
import { useQuery, updateCurrentUrlWithParams, getParamsFromUrl } from '@/utils';

interface OverviewProps {
  url: string;
  type: string;
  filter: any;
}

const originData = {
  overview: [
    {
      label: 'api',
      placeholder: '请选择api',
      data: [],
      type: 'http_route',
    },
  ],
  httpCaller: [
    {
      label: '接口',
      placeholder: '请选择接口',
      data: [],
      type: 'http_route',
    },
  ],
  called: [
    {
      label: '接口',
      placeholder: '请选择接口',
      data: [],
      type: 'interface',
      width: 500,
    },
    {
      label: '方法',
      placeholder: '请选择方法',
      data: [],
      type: 'method',
    },
  ],
  caller: [
    {
      label: '接口',
      placeholder: '请选择接口',
      data: [],
      type: 'interface',
      width: 500,
    },
    {
      label: '方法',
      placeholder: '请选择方法',
      data: [],
      type: 'method',
    },
  ],
  kafka: [
    {
      label: '生产Topic',
      placeholder: '请选择生产Topic',
      data: [],
      type: 'produce_topic',
    },
    {
      label: '消费Topic',
      placeholder: '请选择消费Topic',
      data: [],
      type: 'consume_topic',
    },
  ],
  db: [
    {
      label: '线程池',
      placeholder: '请选择线程池',
      data: [],
      type: 'pool_name',
    },
  ],
  jvm: [
    {
      label: 'GC',
      placeholder: '请选择GC',
      data: [],
      type: 'gc_action',
    },
  ],
  threadPool: [
    {
      label: '线程池',
      placeholder: '请选择线程池',
      data: [],
      type: 'pool_name',
    },
  ],
  container: [],
};

const InitialValue = {
  http_route: [],
  interface: [],
  method: [],
  pool_name: [],
  gc_action: [],
};

function Overview(props: OverviewProps) {
  const { url, type, filter } = props;
  const [selectVal, setSelectVal] = useState(InitialValue);
  const [selectData, setSelectData] = useState(originData[type]);
  const urlQuery = useQuery();
  const timer = useRef<any>(null);
  const [refreshKey, setRefreshKey] = useState(1);

  useEffect(() => {
    setSelectVal(InitialValue);
    debounceFetcher();
  }, [type, filter]);

  const debounceFetcher = () => {
    clearTimeout(timer.current);
    timer.current = setTimeout(() => {
      if (type === 'overview') {
        getLabel(
          `sum(http_server_duration_count{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}",  abnormal!~"true"})`,
          'http_route',
        );
      }
      if (type === 'httpCaller') {
        getLabel(
          `count(http_client_duration_count{service_name=~"${filter?.service_name}", service_namespace=~"${filter?.namespace}", abnormal!~"true"})`,
          'http_url_path',
          'http_route',
        );
      }
      if (type === 'called') {
        getLabel(`sum(dubbo_provider_requests_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`, 'interface');
        getLabel(
          `sum(dubbo_provider_requests_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}", interface=~".*"})`,
          'method',
        );
      }
      if (type === 'caller') {
        getLabel(`sum(dubbo_consumer_requests_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`, 'interface');
        getLabel(
          `sum(dubbo_consumer_requests_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}", interface=~".*"})`,
          'method',
        );
      }
      if (type === 'db') {
        getLabel(`sum(db_client_connections_usage{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`, 'pool_name');
      }
      if (type === 'jvm') {
        getLabel(
          `sum(process_runtime_jvm_gc_duration_bucket{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`,
          'action',
          'gc_action',
        );
      }
      if (type === 'kafka') {
        getLabel(
          `sum(kafka_producer_record_send_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`,
          'topic',
          'produce_topic',
        );
        getLabel(
          `sum(kafka_consumer_records_consumed_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`,
          'topic',
          'consume_topic',
        );
      }
      if (type === 'threadPool') {
        getLabel(`sum(executor_pool_core{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}"})`, 'name', 'pool_name');
      }
    }, 800);
  };

  useEffect(() => {
    let interfaceVal = '.*';
    if (selectVal?.interface?.length) {
      interfaceVal = selectVal?.interface.join('|');
    } else {
      interfaceVal = '.*';
    }
    console.log('selectVal', selectVal);
    if (type === 'called') {
      getLabel(
        `sum(dubbo_provider_requests_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}", interface=~"${interfaceVal}"})`,
        'method',
      );
    }
    if (type === 'caller') {
      getLabel(
        `sum(dubbo_consumer_requests_total{service_name="${filter?.service_name}", service_namespace="${filter?.namespace}", interface=~"${interfaceVal}"})`,
        'method',
      );
    }
  }, [selectVal]);

  useEffect(() => {
    let json: any = getParamsFromUrl();
    if (json) {
      console.log('json', json);
      if (json?.http_route) {
        setSelectVal((val) => ({ ...val, http_route: json?.http_route }));
      }
      if (json?.interface) {
        setSelectVal((val) => ({ ...val, interface: json?.interface }));
      }
      if (json?.method) {
        setSelectVal((val) => ({ ...val, method: json?.method }));
      }
      if (json?.pool_name) {
        setSelectVal((val) => ({ ...val, pool_name: json?.pool_name }));
      }
      if (json?.gc_action) {
        setSelectVal((val) => ({ ...val, gc_action: json?.gc_action }));
      }
      if (json?.produce_topic) {
        setSelectVal((val) => ({ ...val, produce_topic: json?.produce_topic }));
      }
      if (json?.consume_topic) {
        setSelectVal((val) => ({ ...val, consume_topic: json?.consume_topic }));
      }
    }
  }, []);

  const urlMemo = useMemo(() => {
    let params = '&';
    for (const key in selectVal) {
      if (selectVal[key].length) {
        selectVal[key].forEach((e) => {
          params += `var-${key}=${e}&`;
        });
      }
    }
    return url + params;
  }, [selectVal, url]);

  const getLabel = (pre, label, labelType?: string) => {
    if (!filter?.range) {
      return;
    }
    let parseTime = parseRange(filter?.range);
    const start = moment(parseTime.start).unix();
    const end = moment(parseTime.end).unix();
    return new Promise((resolve, reject) => {
      GetMetricLabel({
        query: `${pre} by (${label})`,
        start,
        end,
      }).then((res) => {
        let list: any = [];
        res?.data?.result?.forEach((item) => {
          if (item?.metric?.[label]) {
            list.push({
              label: item.metric?.[label],
              value: item.metric?.[label],
            });
          }
        });
        let type = label;
        if (labelType) {
          type = labelType;
        }
        setSelectData((arr) => {
          let copyArr = _.cloneDeep(arr);
          copyArr.forEach((e) => {
            if (e.type === type) {
              e.data = list;
            }
          });
          console.log('copyArr', copyArr);
          return copyArr;
        });
      });
    });
  };

  useEffect(() => {
    const url = window.location;
    const pathName = url.pathname;
    let params = {
      ...filter,
    };
    for (const key in selectVal) {
      if (selectVal[key]) {
        params[key] = selectVal[key];
      }
    }
    console.log('params', params);
    updateCurrentUrlWithParams(params);
  }, [selectVal]);

  const SelectWrapper = () => {
    return selectData.map((item, index) => {
      return (
        <div className={styles.slectItem} key={index}>
          <span className={styles.label}>{item.label}：</span>
          <Select
            className={styles.select}
            style={{ width: 240 }}
            showSearch
            allowClear
            value={selectVal[item.type]}
            options={item?.data}
            mode='multiple'
            placeholder={item.placeholder}
            maxTagCount={1}
            dropdownMatchSelectWidth={item.width || 400}
            filterOption={(inputValue, option: any) => option!.value.toUpperCase().indexOf(inputValue.toUpperCase()) !== -1}
            onChange={(selected) => setSelectVal((val) => ({ ...val, [item.type]: selected }))}
          />
        </div>
      );
    });
  };

  return (
    <div>
      <div className={styles.selectWrapper}>
        <SelectWrapper />
      </div>
      <iframe src={urlMemo} className={styles.iframe} key={refreshKey}></iframe>
    </div>
  );
}

export default Overview;
