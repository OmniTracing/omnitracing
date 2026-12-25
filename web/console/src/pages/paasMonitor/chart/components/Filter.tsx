import React, { useState, useEffect, useContext, Children } from 'react';
import { Select, Space, Divider, Button, message } from 'antd';
import TimeRangePicker, { parseRange } from '@/components/TimeRangePicker';
import { getListServiceMap, getPaasByIpAndPort } from '@/services/paasMonitor';
import { CommonStateContext } from '@/App';
import AutoRefresh from '@/components/AutoReFresh';
import { ExportOutlined } from '@ant-design/icons';
import NameSpace from '@/components/NameSpace';
import { useQuery } from '@/utils';
interface Iprops {
  filter: any;
  onChange: (value: any) => void;
  refresh: () => void;
}

const granularity = [
  {
    value: 5,
    label: '5秒',
  },
  {
    value: 60,
    label: '1分钟',
  },
];

function Index(props: Iprops) {
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [serviceMap, setServiceMap] = useState([]);
  const [serviceList, setServiceList] = useState([]);
  const [passList, setPassList] = useState([]);
  const [instanceList, setInstanceList] = useState([]);
  const [service, setService] = useState('');
  const [pass, setPass] = useState('');
  const [instance, setInstance] = useState('');
  const { onChange, filter, refresh } = props;
  const urlQuery = useQuery();
  const [tencentUrl, setTencentUrl] = useState('');

  useEffect(() => {
    if (!filter.namespace) {
      return;
    }
    getListServiceMap({ projectId: groupId, env: filter.namespace }).then((res) => {
      if (res?.length) {
        setServiceMap(res);
        const list = res.map((item) => ({
          label: item.service,
          value: item.service,
          children: item.paasMap,
        }));
        setServiceList(list);
        const queryInstanceId = urlQuery.get('instanceId');
        const ip = urlQuery.get('ip');
        if (queryInstanceId) {
          setValue(list, { instanceId: queryInstanceId });
        } else if (ip) {
          const port = urlQuery.get('port');
          const nodeType = urlQuery.get('nodeType');
          const serviceName = urlQuery.get('serviceName') as string;
          getPaasByIpAndPort({
            ip,
            port,
            type: nodeType,
            env: filter.namespace,
          }).then((res) => {
            console.log('res', res);
            if (res.instanceId) {
              setValue(list, { serviceName, type: res.type, instanceId: res.instanceId });
            } else {
              message.error('关联失败， 请手动选择');
            }
          });
        } else if (filter?.service_name) {
          setValue(list, { serviceName: filter.service_name });
        } else {
          setValue(list);
        }
      } else {
        setService('');
        setPass('');
        setInstance('');
        onChange({
          service: '',
          pass: '',
          instance: '',
        });
      }
    });
  }, [filter.namespace, groupId]);

  const setValue = (list, option?: any) => {
    const { serviceName, type, instanceId } = option || {};
    const setFun = (e1, e2, e3) => {
      setService(e1.value);
      const passList = getPassList(e1.children);
      setPassList(passList);
      setPass(e2.type);
      const instanceList = getInstanceList(e2.instanceIdList);
      setInstanceList(instanceList);
      setInstance(e3.instanceId);
      setTencentUrl(e3?.tencentCloudUrl);
      onChange({
        service: e1.value,
        pass: e2.type,
        instance: e3.instanceId,
      });
    };
    const exists = list.some((item) => item.value === filter?.service_name);
    if (serviceName && exists) {
      for (let i = 0; i < list.length; i++) {
        const e1 = list[i];
        if (e1.value === serviceName) {
          const passType = type || e1?.children[0]?.type;
          for (let i2 = 0; i2 < e1?.children.length; i2++) {
            const e2 = e1?.children[i2];
            if (e2.type === passType) {
              if (!e2?.instanceIdList.length) {
                setFun(e1, e2, { instanceId: '' });
                return;
              }
              for (let i3 = 0; i3 < e2?.instanceIdList.length; i3++) {
                const e3 = e2?.instanceIdList[i3];
                const instanceIdCopy = instanceId || e2?.instanceIdList[0].instanceId;
                if (e3.instanceId === instanceIdCopy) {
                  setFun(e1, e2, e3);
                  return;
                }
              }
            }
          }
        }
      }
    } else {
      for (let i = 0; i < list.length; i++) {
        const e1 = list[i];
        for (let i2 = 0; i2 < e1?.children.length; i2++) {
          const e2 = e1?.children[i2];
          for (let i3 = 0; i3 < e2?.instanceIdList.length; i3++) {
            const e3 = e2?.instanceIdList[i3];
            if (instanceId) {
              if (e3.instanceId === instanceId) {
                setFun(e1, e2, e3);
                return;
              }
            } else {
              if (e3.instanceId) {
                setFun(e1, e2, e3);
                return;
              }
            }
          }
        }
      }
    }
  };

  const getPassList = (value) => {
    return value.map((item) => ({
      label: item.type,
      value: item.type,
      children: item.instanceIdList,
    }));
  };

  const getInstanceList = (value) => {
    return value.map((item) => ({
      label: item.name,
      value: item.instanceId,
    }));
  };

  const serviceChange = (value, option) => {
    setService(value);
    const passArr = getPassList(option.children);
    setPassList(passArr);
    setPass(passArr[0].value);
    const instanceList = getInstanceList(passArr[0].children);
    setInstanceList(instanceList);
    const instance = instanceList[0]?.value || '';
    setInstance(instance);
    onChange({
      service: value,
      pass: passArr[0].value,
      instance: instance,
    });
  };

  const passChange = (value, option) => {
    setPass(value);
    const instanceList = getInstanceList(option.children);
    setInstanceList(instanceList);
    const instance = instanceList[0]?.value || '';
    setInstance(instance);
    onChange({
      service: service,
      pass: value,
      instance: instance,
    });
  };

  const instanceChange = (value, option) => {
    setInstance(value);
    onChange({
      service: service,
      pass: pass,
      instance: value,
    });
  };

  const refreshItemClick = ({ key }) => {
    onChange({
      ...filter,
      autoRefresh: key === '1' ? true : false,
    });
  };

  const itemClick = ({ key }) => {
    onChange({
      ...filter,
      namespace: key,
    });
  };

  const toTencentCloud = () => {
    window.open(tencentUrl, '_blank');
  };

  const toHelp = () => {
    window.open('https://github.com/omnitracing/omnitracing', '_blank');
  };

  return (
    <div>
      <div className='flex justify-between'>
        <Space split={<Divider type='vertical' />}>
          <div>
            <span>应用名称：</span>
            <Select
              style={{ width: '200px' }}
              showSearch
              placeholder='应用名称'
              filterOption={(input, option) => (option?.label ?? '').includes(input)}
              options={serviceList}
              value={service}
              onChange={serviceChange}
            ></Select>
          </div>
          <div>
            <span>PAAS类型：</span>
            <Select placeholder='PAAS类型' style={{ width: '100px' }} options={passList} value={pass} onChange={passChange}></Select>
          </div>
          <div>
            <span>实例名称：</span>
            <Select placeholder='实例名称' style={{ width: '200px' }} options={instanceList} value={instance} onChange={instanceChange}></Select>
          </div>
        </Space>
        <div className='flex items-center'>
          {/* <NameSpace itemClick={itemClick} defaultSelectedKey={filter.namespace} /> */}
          <Button type='link' onClick={toHelp}>
            帮助文档
          </Button>
          <Button type='link' disabled={!tencentUrl} onClick={toTencentCloud}>
            云平台控制台
            <ExportOutlined />
          </Button>
        </div>
      </div>
      {/* <div className='flex bg-[#f1f2f5] px-3 py-2 mt-3'>
        <TimeRangePicker
          value={filter?.range}
          onChange={(val) => {
            onChange({
              range: val,
            });
          }}
          style={{ width: '200px' }}
          dateFormat='YYYY-MM-DD HH:mm:ss'
        />
        <div className='flex items-center ml-4'>
          <span>粒度：</span>
          <Select
            value={filter?.granularity}
            onChange={(val) => {
              onChange({
                granularity: val,
              });
            }}
            style={{ width: '80px' }}
            options={granularity}
          ></Select>
        </div>
        <div className='ml-4'>
          <AutoRefresh autoRefresh={filter?.autoRefresh} refreshItemClick={refreshItemClick} refresh={refresh} />
        </div>
      </div> */}
    </div>
  );
}

export default Index;
