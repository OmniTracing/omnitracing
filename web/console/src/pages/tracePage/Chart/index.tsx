import React, { useEffect, useState, useMemo } from 'react';
import { getQueryQl } from '@/services/trace';
import { Row, Col } from 'antd';
import Item from './Item';

interface ChartProps {
  filter: any;
}

function index(props: ChartProps) {
  const { filter } = props;
  const [data, setData] = useState([]);

  useEffect(() => {
    getQueryQl({ namespace: filter.namespace }).then((res) => {
      setData(res);
    });
  }, [filter]);

  const chartData = useMemo(() => {
    return data.map((item: any) => {
      return {
        title: item.title,
        ql: item.queryQL.replace(/\$service_name/g, filter?.service_name),
        unit: item.unit,
      };
    });
  }, [data, filter]);

  return (
    <Row gutter={[32, 16]} className='overflow-y-scroll py-4' style={{ position: 'relative' }}>
      {chartData.map((item: any, index) => {
        return (
          <Col span={12} key={index}>
            <div>
              {filter?.range && <Item ql={item.ql} range={filter?.range} minstep={filter?.minstep} unit={item.unit} title={item.title} service_name={filter?.service_name} />}
            </div>
          </Col>
        );
      })}
    </Row>
  );
}

export default index;
