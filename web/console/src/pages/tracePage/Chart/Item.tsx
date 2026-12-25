import React, { useState, useEffect } from 'react';
import Graph from '@/components/PromGraphCpt/Graph';
import styles from './item.module.less';
import { StepMap, MINSTEP_AUTO } from '../../grafana/config';
import moment from 'moment';
import { parseRange } from '@/components/TimeRangePicker';

interface ItemProps {
  ql?: string;
  range?: any;
  title?: string;
  service_name?: string;
  unit?: string;
  minstep: string;
}

function Item(props: ItemProps) {
  const { ql, range, title, service_name, unit, minstep } = props;
  const [step, setStep] = useState(60);
  const [refreshKey, setRefreshKey] = useState(1);

  useEffect(() => {
    let currentStep = StepMap[minstep];
    if (range) {
      let parseTime = parseRange(range);
      const start = moment(parseTime.start);
      const end = moment(parseTime.end);
      const diff = end.diff(start, 'minutes');
      if (diff <= 30) {
        if (minstep === MINSTEP_AUTO) {
          currentStep = 10;
        }
      }
      if (diff >= 2880) {
        if (currentStep <= 300) {
          currentStep = 300;
        }
      }
    }
    if (minstep) {
      setStep(currentStep);
    }
  }, [minstep, range]);

  return (
    <div className={`${styles.card}`} style={{ width: '100%', height: '350px' }}>
      <Graph
        url={'/api/n9e/proxy'}
        contentMaxHeight={300}
        datasourceValue={1}
        promql={ql}
        setQueryStats={() => {}}
        setErrorContent={() => {}}
        range={range}
        setRange={(newRange: any) => {
          console.log('newRange', newRange);
        }}
        step={step}
        setStep={() => {}}
        graphOperates={{ enabled: true }}
        refreshFlag={1 + ''}
        showControl={false}
        showTable={false}
        title={title}
        service_name={service_name}
        unit={unit}
      />
    </div>
  );
}

export default Item;
