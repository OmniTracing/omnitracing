import { Tabs } from 'antd';
import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { getGroupDetail, getIndicatorConfig } from '@/services/indicator';
import Base from './Base';
import Metric from './Metric';
import Label from './Label';
import PageLayout from '@/components/pageLayout';

interface Param {
  id: string;
}

interface Props {
  source: 'CUSTOM' | 'SYSTEM';
}

function index({ source = 'CUSTOM' }: Props) {
  const { id } = useParams<Param>();
  const [data, setData] = useState({});
  const [config, setConfig] = useState({
    option: [],
    map: {},
    source,
  });

  const initData = () => {
    getGroupDetail(id).then((res) => {
      console.log(res.dat);
      setData(res?.dat);
    });
  };

  useEffect(() => {
    initData();
  }, [id]);

  useEffect(() => {
    getIndicatorConfig().then((res) => {
      console.log('getIndicatorConfig', res);
      let map = {};
      for (const key in res.dat) {
        map[key] = {};
        if (key === 'unitOptions') {
          console.log('unitOptions', res.dat[key]);
          res.dat[key].forEach((item) => {
            item.units.forEach((e) => {
              map[key][e.code] = e.name;
            });
          });
        } else {
          res.dat[key].forEach((e) => {
            map[key][e.code] = e.name;
          });
        }
      }
      setConfig({ ...config, option: res.dat, map });
    });
  }, []);

  return (
    <PageLayout showBack backPath={source === 'CUSTOM' ? '/indicator/custom' : '/indicator/system'}>
      <div className='p-[12px] pt-0 h-full bg-white'>
        <Tabs
          className='p-0 px-[10px] pb-[10px]'
          items={[
            {
              label: `指标组信息`,
              key: '1',
              children: <Base data={data} config={config} />,
            },
            {
              label: `指标`,
              key: '2',
              children: <Metric data={data} config={config} update={initData} />,
            },
            {
              label: `维度`,
              key: '3',
              children: <Label data={data} config={config} update={initData} />,
            },
          ]}
        ></Tabs>
      </div>
    </PageLayout>
  );
}

export default index;
