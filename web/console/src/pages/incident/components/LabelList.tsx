import React, { useState, useEffect } from 'react';
import { Typography, Button, Modal } from 'antd';
import styles from './LabelList.module.less';
import TextMore from '@/components/TextMore';
import Graph from '@/components/PromGraphCpt/Graph';
import moment from 'moment';

const { Link } = Typography;

interface Iprops {
  data: any;
  startTime?: any;
}

export default function LabelList({ data, startTime }: Iprops) {
  const [open, setOpen] = useState(false);
  const [promql, setPromql] = useState('');
  const [range, setRange] = useState<any>({ start: 'now-1h', end: 'now' });

  const list = Object.keys(data);

  const searchQl = (ql) => {
    setOpen(true);
    setPromql(ql);
  };

  useEffect(() => {
    setRange({
      start: moment(startTime * 1000).subtract(0.5, 'hours'),
      end: moment(startTime * 1000).add(0.5, 'hours'),
    });
  }, [startTime]);

  const renderItem = (item) => {
    if (item === 'trace_id') {
      return (
        <Link href={`/trace/detail?id=${data[item]}`} target='_blank'>
          {data[item]}
        </Link>
      );
    }
    if (item === 'rule_id') {
      return (
        <Link href={`/alert-rules/edit/${data[item]}`} target='_blank'>
          {data[item]}
        </Link>
      );
    }
    if (item === 'prom_ql' && data.rule_prod === 'metric') {
      return (
        <div>
          <TextMore rows={10} text={data[item]} />
          <Button style={{ marginTop: '4px' }} type='primary' onClick={() => searchQl(data[item])}>
            查询
          </Button>
        </div>
      );
    }
    return <TextMore rows={10} text={data[item]} />;
  };

  return (
    <div className={styles.wrapper}>
      {list.map((item, index) => {
        return (
          <div className={styles.item} key={index}>
            <div className={styles.left}>{item}</div>
            <div className={styles.right}>{renderItem(item)}</div>
          </div>
        );
      })}
      <Modal width={1000} open={open} title='prom_ql查询' onCancel={() => setOpen(false)} footer={null}>
        <Graph
          url={'/api/n9e/proxy'}
          contentMaxHeight={300}
          datasourceValue={1}
          promql={promql}
          setQueryStats={() => {}}
          setErrorContent={() => {}}
          range={range}
          setRange={(newRange: any) => {
            console.log('newRange', newRange);
            setRange(newRange);
          }}
          setStep={() => {}}
          graphOperates={{ enabled: true }}
          refreshFlag={1 + ''}
        />
      </Modal>
    </div>
  );
}
