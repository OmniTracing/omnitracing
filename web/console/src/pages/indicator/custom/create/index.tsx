import React, { useRef, useState, useEffect } from 'react';
import { Button, Divider, message, Steps } from 'antd';
import Step1 from './Step1';
import Step2 from './Step2';
import Step3 from './Step3';
import Step4 from './Step4';
import Step5 from './Step5';
import Step6 from './Step6';
import PageLayout from '@/components/pageLayout';
import { getIndicatorConfig, createMetricGroupApi } from '@/services/indicator';

import styles from './index.module.less';

interface Props {
  source: 'CUSTOM' | 'SYSTEM';
}

function index({ source = 'CUSTOM' }: Props) {
  const [current, setCurrent] = useState(0);
  const [formData, setFormData] = useState({});
  const [config, setConfig] = useState({
    option: [],
    map: {},
    source,
  });
  const step1Ref = useRef<any>(null);
  const step2Ref = useRef<any>(null);
  const step3Ref = useRef<any>(null);
  const step4Ref = useRef<any>(null);

  const steps = [
    {
      title: '新增指标组',
      key: 'first',
    },
    {
      title: '绑定简单指标',
      key: 'second',
    },
    {
      title: '绑定维度',
      key: 'third',
    },
    {
      title: '创建复合指标',
      key: 'fourth',
    },
    {
      title: '预览',
      key: 'fifth',
    },
    {
      title: '完成',
      key: 'sixth',
    },
  ];

  const next = () => {
    if (current === 0) {
      step1Ref.current?.next().then((val) => {
        setCurrent(current + 1);
        setFormData({
          ...formData,
          ...val,
        });
      });
    }
    if (current === 1) {
      const val = step2Ref.current?.next();
      if (val?.length) {
        setCurrent(current + 1);
        setFormData({
          ...formData,
          simpleMetrics: val,
        });
      } else {
        message.error('请添加简单指标');
      }
    }
    if (current === 2) {
      const val = step3Ref.current?.next();
      if (val?.length) {
        setCurrent(current + 1);
        setFormData({
          ...formData,
          labels: val,
        });
      }
    }
    if (current === 3) {
      const val = step4Ref.current?.next();
      if (val?.length) {
        setFormData({
          ...formData,
          complexMetrics: val,
        });
      } else {
        setFormData({
          ...formData,
          complexMetrics: [],
        });
      }
      setCurrent(current + 1);
    }
    if (current === 4) {
      let params: any = {
        ...formData,
        source,
      };
      params.metrics = [...params.simpleMetrics, ...params.complexMetrics];
      params?.metrics?.sub_query_metrics?.forEach((item) => {
        item?.label_filters?.forEach((filterItem) => {
          if (!Array.isArray(filterItem.values)) {
            filterItem.values = [filterItem.values];
          }
        });
      });
      createMetricGroupApi(params).then((res) => {
        setCurrent(current + 1);
      });
    }
  };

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
      setConfig({
        ...config,
        option: res.dat,
        map,
      });
    });
  }, []);

  return (
    <PageLayout showBack backPath={source === 'CUSTOM' ? '/indicator/custom' : '/indicator/system'}>
      <div className={styles.container}>
        <div className={styles.content}>
          <div className={styles.step}>
            <Steps current={current} items={steps} />
          </div>
          <Divider className='mb-[30px]' />
          <div>
            <Step1 current={current} ref={step1Ref} config={config} />
            <Step2 current={current} ref={step2Ref} config={config} formData={formData} />
            <Step3 current={current} ref={step3Ref} config={config} formData={formData} />
            <Step4 current={current} ref={step4Ref} config={config} formData={formData} />
            <Step5 current={current} config={config} formData={formData} />
            <Step6 current={current} config={config} />
          </div>
          {current < 5 && (
            <>
              <Divider />
              <div className='flex'>
                {current !== 0 && (
                  <Button className='ml-4' onClick={() => setCurrent(current - 1)}>
                    上一步
                  </Button>
                )}
                <Button className='ml-4' type='primary' onClick={next}>
                  {current === 4 ? '完成' : '下一步'}
                </Button>
              </div>
            </>
          )}
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
