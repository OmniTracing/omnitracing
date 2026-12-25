import React, { useState, useEffect } from 'react';
import { Form, Input, Select, Card, Button, Col, Tag, Tooltip, Space, Radio, message, Checkbox, Drawer } from 'antd';
import Graph from '@/components/PromGraphCpt/Graph';
import { getQl } from '@/services/warning';
import _ from 'lodash';

interface Iprops {
  open: boolean;
  onClose: () => void;
  source: any;
}

const checkedOptions = [
  { label: '包含当前指标条件', value: 'IncludeMainOperator' },
  { label: '包含其他指标条件', value: 'IncludeOtherSelect' },
];

function Chart(props: Iprops) {
  const { open, onClose, source } = props;
  const [promql, setPromql] = useState<any>('');
  const [range, setRange] = useState({ start: 'now-1h', end: 'now' });
  const [refreshFlag, setRefreshFlag] = useState(1);
  const [checked, setChecked] = useState(['IncludeOtherSelect']);
  const [plotLines, setPlotLines] = useState<any>([]);

  useEffect(() => {
    if (open) {
      getData();
    }
  }, [source, open, checked]);

  const getData = async () => {
    console.log('source.data', source.data);
    const params = _.cloneDeep(source.data);
    setPlotLines([
      {
        value: params.metric_selects[source?.current]?.value,
      },
    ]);
    for (let i = 0; i < params.metric_selects?.length; i++) {
      params.metric_selects[i].main_metric = 0;
    }
    params.metric_selects[source?.current].main_metric = 1;
    params.include_main_condition = false;
    params.include_other_select = false;
    if (checked.includes('IncludeMainOperator')) {
      params.include_main_condition = true;
    }
    if (checked.includes('IncludeOtherSelect')) {
      params.include_other_select = true;
    }
    const ql = await getQl(params);
    setPromql(ql);
    setRefreshFlag((val) => val + 1);
  };

  const checkedChange = (e: any) => {
    setChecked(e);
  };

  return (
    <Drawer title='查询数据' width={1000} placement='right' onClose={onClose} open={open} destroyOnClose>
      <Checkbox.Group className='mb-[10px]' value={checked} options={checkedOptions} onChange={checkedChange}></Checkbox.Group>
      <Graph
        url={'/api/n9e/proxy'}
        contentMaxHeight={300}
        datasourceValue={1}
        promql={promql}
        plotLines={plotLines}
        setQueryStats={() => {}}
        setErrorContent={() => {}}
        range={range}
        setRange={(newRange: any) => {
          setRange(newRange);
        }}
        setStep={() => {}}
        step={15}
        graphOperates={{ enabled: true }}
        refreshFlag={refreshFlag + ''}
      />
    </Drawer>
  );
}

export default Chart;
