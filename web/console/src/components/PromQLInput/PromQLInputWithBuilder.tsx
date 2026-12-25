import React, { useState, useEffect, useRef } from 'react';
import { Row, Col, Button } from 'antd';
import _ from 'lodash';
import { useTranslation } from 'react-i18next';
import PromQueryBuilderModal from '@/components/PromQueryBuilder/PromQueryBuilderModal';
import PromQLInput, { CMExpressionInputProps } from './index';
import Graph from '@/components/PromGraphCpt/Graph';
import './locale';

export function PromQLInputWithBuilder(props: CMExpressionInputProps & { datasourceValue: number }) {
  const { t } = useTranslation('promQLInput');
  const inputProps: any = { ...props };
  const [promql, setPromql] = useState<any>('');
  const [refreshFlag, setRefreshFlag] = useState(1);
  const [range, setRange] = useState({ start: 'now-1h', end: 'now' });
  const first = useRef(null);

  if (inputProps.id) {
    inputProps.key = inputProps.id;
  }

  useEffect(() => {
    console.log('promql', props.value);
  }, [promql]);

  return (
    <>
      <Row gutter={8}>
        <Col flex='1'>
          <PromQLInput {...inputProps} ref={first} />
        </Col>
        <Col flex='0 0 154px' style={{ display: 'flex' }}>
          <Button
            onClick={() => {
              PromQueryBuilderModal({
                // TODO: PromQL 默认是最近12小时，这块应该从使用组件的环境获取实际的时间范围
                range: {
                  start: 'now-12h',
                  end: 'now',
                },
                datasourceValue: props.datasourceValue,
                value: props.value,
                onChange: (val) => {
                  props.onChange && props.onChange(val);
                  setPromql(val);
                },
              });
            }}
            disabled={props.readonly}
          >
            {t('builder_btn')}
          </Button>
          <Button
            type='primary'
            style={{ marginLeft: '10px' }}
            onClick={() => {
              setPromql(props.value);
              setRefreshFlag((val) => val + 1);
            }}
            disabled={props.readonly}
          >
            查询
          </Button>
        </Col>
      </Row>
      {refreshFlag > 1 ? (
        <div style={{ marginTop: '10px' }}>
          <Graph
            url={'/api/n9e/proxy'}
            contentMaxHeight={300}
            datasourceValue={1}
            promql={promql}
            setQueryStats={() => {}}
            setErrorContent={() => {}}
            range={range}
            setRange={(newRange: any) => {
              setRange(newRange);
            }}
            setStep={() => {}}
            graphOperates={{ enabled: true }}
            refreshFlag={refreshFlag + ''}
          />
        </div>
      ) : (
        <></>
      )}
    </>
  );
}
