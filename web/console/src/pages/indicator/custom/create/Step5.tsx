import React, { useMemo } from 'react';
import { TableList as MetricList } from './Step2';
import { TableList as LabelList } from './Step3';

interface Step2Props {
  current: number;
  config: any;
  formData: any;
}

function Step5(props: Step2Props) {
  const { current, config, formData } = props;

  const metrics = useMemo(() => {
    let arr: any = formData?.simpleMetrics;
    if (formData?.complexMetrics) {
      arr = formData?.simpleMetrics?.concat(formData?.complexMetrics);
    }
    return arr;
  }, [formData]);

  const labels = useMemo(() => {
    return formData?.labels || [];
  }, [formData]);

  return (
    <div style={{ display: current === 4 ? 'block' : 'none' }}>
      <div className='pl-[30px] mb-[10px]'>
        <h2 className=''>指标组信息</h2>
        <div className='mb-[10px]'>
          <span className='mr-[10px]'>指标组中文名：</span>
          {formData.metric_group_alias}
        </div>
        <div>
          <span className='mr-[10px]'>指标组英文名：</span>
          {formData.metric_group_key}
        </div>
      </div>
      <div className='pl-[30px]'>
        <h2 className='pt-[12px] pb-[0px]'>上报指标</h2>
        <MetricList data={metrics} canEdit={false} config={config} />
      </div>
      <div className='pl-[30px]'>
        <h2 className='py-[12px] pb-[0px]'>上报维度</h2>
        <LabelList data={labels} canEdit={false} />
      </div>
    </div>
  );
}

export default Step5;
