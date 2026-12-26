import React, { useMemo, useRef } from 'react';
import { Col, Row } from 'antd';
import Chart from './Chart';

interface DashboardProps {
  filter: any;
  config: any;
  activeChart: any;
}

function Dashboard(props: DashboardProps) {
  const { filter, config, activeChart } = props;
  const dashboardRef = useRef<any>();

  const data = useMemo(() => {
    const list = Array.isArray(config) ? config : [];
    let arr: any = [];
    list.forEach((e) => {
      if (e?.paasType === filter.pass && Array.isArray(e?.metricMapList)) {
        e.metricMapList.forEach((e2) => {
          if (Array.isArray(e2?.metricList)) {
            e2.metricList.forEach((e3) => {
              arr.push(e3);
            });
          }
        });
      }
    });
    return arr;
  }, [config, filter]);

  return (
    <Row gutter={[32, 16]} className='overflow-y-scroll py-4' style={{ position: 'relative' }} ref={dashboardRef}>
      {data.map((e: any) => {
        return (
          <Col span={12}>
            <Chart key={e.metricName} filter={filter} data={e} activeChart={activeChart} />
          </Col>
        );
      })}
    </Row>
  );
}

export default Dashboard;
