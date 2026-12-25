import React, { useState, useEffect } from 'react';
import Search, { SearchTraceType } from '../Search';
import Detail from './Content';
import _ from 'lodash';
import { Trace, SearchTraceIDType } from '../type';
import { transformTraceData } from '../utils';
import { getTraceData } from '@/services/trace';
import { Result } from 'antd';
import './index.less';

interface IProps {
  traceId: string;
}

export default function TraceCpt(props: IProps) {
  const { traceId } = props;
  const [search, setSearch] = useState<SearchTraceType | SearchTraceIDType>();
  const [curTrace, setCurTrace] = useState<any>();
  const [resultLoading, setResultLoading] = useState(false);
  const [loading, setLoading] = useState(false);
  const [hasData, setHasData] = useState(true);
  const hasTraceId = (search) => {
    return search.hasOwnProperty('traceID');
  };

  useEffect(() => {
    getData();
  }, [traceId]);

  const getData = () => {
    setLoading(true);
    getTraceData({
      traceId,
    }).then((res: any) => {
      setCurTrace(transformTraceData(res.data));
      setLoading(false);
      if (res.data) {
        setHasData(true);
      } else {
        setHasData(false);
      }
    });
  };

  return (
    <div className='tracing'>
      {/* <Search
        init={init}
        initPluginId={initPluginId}
        onSearch={async (v) => {
          if (hasTraceId(v)) {
            try {
              setResultLoading(true);
              setCurTrace(undefined);
              if (v['traceID']) {
                const item = await getTraceByID(v as SearchTraceIDType);
                setCurTrace(transformTraceData(item[0]));
              }
              setResultLoading(false);
            } catch (e) {
              setResultLoading(false);
            }
          } else {
            setSearch(v);
            setCurTrace(undefined);
          }
        }}
        resultLoading={resultLoading}
      /> */}
      {hasData ? (
        <Detail trace={curTrace} loading={loading} refresh={getData} />
      ) : (
        <Result style={{ marginTop: 100 }} status='404' title='404' subTitle='暂无数据，请确认traceId输入正确' />
      )}
    </div>
  );
}
