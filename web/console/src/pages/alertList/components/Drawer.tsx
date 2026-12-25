import { useState, useEffect, useMemo } from 'react';
import { Button, Drawer, Radio, Card, Col, Row, Tabs, Space, Typography } from 'antd';
import { FieldTimeOutlined, UserOutlined, UserAddOutlined, FileProtectOutlined, RightOutlined } from '@ant-design/icons';
import { getAlertDetail, operateList } from '@/services/alert';
import { useHistory } from 'react-router-dom';
import { statusEnum, statusImg } from '../enum';
import React from 'react';
import styles from './Drawer.module.less';
import LabelList from '@/pages/incident/components/LabelList';
import TextMore from '@/components/TextMore';
import EventList from './EventList';
import Graph from '@/components/PromGraphCpt/Graph';
import moment from 'moment';
import { sortByKeyValue } from '@/utils';

const { Title } = Typography;

interface Iprops {
  open?: any;
  incidentId: string;
  onClose: () => void;
}

const Index = (props: Iprops) => {
  const { open, onClose, incidentId } = props;
  const [data, setData] = useState<any>({});
  const history = useHistory();
  const [currentMetric, setCurrentMetric] = useState<any>({});
  const [range, setRange] = useState<any>({ start: 'now-1h', end: 'now' });
  const [marker, setMarker] = useState('');
  const [plotBands, setPlotBands] = useState({});
  const [metricArr, setMetricArr] = useState([]);

  const formatTime = (msTime) => {
    let time: any = msTime;

    let hour: any = Math.floor(time / 60 / 60);

    hour = hour.toString().padStart(2, '0');

    let minute: any = Math.floor(time / 60) % 60;

    minute = minute.toString().padStart(2, '0');

    return `${hour}小时${minute}分钟`;
  };

  const toIncident = () => {
    history.push(`/incident/detail?incidentid=${data?.incident?.incidentId}`);
  };

  const metricTabs = useMemo(() => {
    if (data?.eventMetricInfoJson?.length) {
      return data.eventMetricInfoJson.map((item, index) => {
        return {
          label: item.metric_name,
          key: index,
          children: (
            <div>
              <div>描述：{currentMetric?.describe}</div>
              <Graph
                url={'/api/n9e/proxy'}
                contentMaxHeight={300}
                datasourceValue={1}
                promql={currentMetric.metric_ql}
                setQueryStats={() => {}}
                setErrorContent={() => {}}
                range={range}
                setRange={(newRange: any) => {
                  console.log('newRange', newRange);
                }}
                plotLines={currentMetric?.metric_threshold_value}
                step={5}
                setStep={() => {}}
                graphOperates={{ enabled: true }}
                refreshFlag={1 + ''}
                showControl={false}
                unit={currentMetric?.unit}
                marker={marker}
                eventBeginTime={data?.eventBeginTime}
                plotBands={plotBands}
              />
            </div>
          ),
        };
      });
    }
  }, [data, currentMetric, plotBands, marker]);

  const metricChange = (key) => {
    setCurrentMetric(metricArr[key]);
  };

  useEffect(() => {
    if (incidentId) {
      getAlertDetail(incidentId).then((res) => {
        setData(res);
        setRange({
          start: moment(res.startTime * 1000).subtract(1, 'hours'),
          end: moment(res.startTime * 1000).add(1, 'hours'),
        });
        console.log('eventMetricInfoJson', res);
        if (res.eventMetricInfoJson?.length) {
          const arr = sortByKeyValue(res.eventMetricInfoJson, 'main_metric', 1);
          setMetricArr(arr);
          setCurrentMetric(arr[0]);
        }
        if (res?.startTime) {
          setMarker(res?.startTime);
        }
        setPlotBands({
          from: res.startTime,
          to: res.closeTime || res.recoverTime,
        });
      });
    }
  }, [incidentId]);

  const Header = () => {
    return (
      <div className={styles.header}>
        <div>{data.title}</div>
        <div className={styles.bottom}>
          <div className={styles.groupName}>
            <UserAddOutlined />
            <span className={styles.name}>{data.groupName}</span>
          </div>
          <div className={styles.status}>
            <img className={styles.statusImg} src={statusImg[data.progress]} alt='' />
            <span className={styles.mr_20}>{statusEnum[data.progress]}</span>
          </div>
        </div>
      </div>
    );
  };

  return (
    <Drawer title={<Header />} placement='right' width={1000} onClose={onClose} open={open} extra={<Space></Space>}>
      <Row gutter={16} className={styles.cardWrapper}>
        <Col span={12}>
          <Card>
            <div>
              <FieldTimeOutlined className={styles.mr5} />
              发生时间
            </div>
            <div style={{ lineHeight: '24px' }}>{formatTime(new Date().getTime() / 1000 - data.startTime)}前</div>
          </Card>
        </Col>
        <Col span={12}>
          <Card hoverable onClick={toIncident}>
            <div className={styles.top}>
              <div className={styles.l}>
                <FileProtectOutlined className={styles.mr5} />
                所属故障
              </div>
              <div className={styles.r}>
                <RightOutlined />
              </div>
            </div>
            <div className={styles.responders}>
              <Title level={5} ellipsis>
                {data?.incident?.title}
              </Title>
            </div>
          </Card>
        </Col>
      </Row>
      <Card className={styles.content}>
        {data?.eventMetricInfoJson?.length ? (
          <div>
            <Tabs items={metricTabs} onChange={metricChange}></Tabs>
          </div>
        ) : (
          <div>
            <div className={styles.title}>描述</div>
            <div className={styles.inner}>
              <TextMore rows={10} text={data.description} />
            </div>
          </div>
        )}
      </Card>
      <div>
        <Tabs
          defaultActiveKey='1'
          onChange={() => {}}
          items={[
            {
              label: `告警标签`,
              key: '1',
              children: <LabelList data={data?.labels || []} />,
            },
            {
              label: `关联事件`,
              key: '2',
              children: <EventList data={data?.events || []} />,
            },
          ]}
        />
      </div>
    </Drawer>
  );
};

export default Index;
