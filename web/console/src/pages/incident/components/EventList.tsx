import React, { useEffect, useContext, useState } from 'react';
import { Timeline, DatePicker, Empty, Spin } from 'antd';
import { getEventCenterEventsApi } from '@/services/alert';
import moment from 'moment';
import { CommonStateContext } from '@/App';
import styles from './EventList.module.less';

interface IProps {
  data: any;
  range: any;
  initialList?: any[];
}

function EventList(props: IProps) {
  const { data, range, initialList } = props;
  const { commonHeader } = useContext(CommonStateContext);
  const [list, setList] = useState<any[]>(initialList || []);
  const [loading, setLoading] = useState(false);
  const [timeRange, setTimeRange] = useState<[moment.Moment, moment.Moment] | null>(null);
  // 标记是否已由用户主动改动过 RangePicker
  const userChangedRef = React.useRef(false);

  // 根据 data 初始化时间范围（不触发请求）
  useEffect(() => {
    if (data?.startTime) {
      const start = moment(data.startTime * 1000).subtract(1, 'hours');
      const end = data.closeTime ? moment(data.closeTime * 1000).add(0.5, 'hours') : moment();
      setTimeRange([start, end]);
    }
  }, [data]);

  // 外部 initialList 更新时同步（仅在用户未手动改动时）
  useEffect(() => {
    if (!userChangedRef.current && initialList) {
      setList(initialList);
    }
  }, [initialList]);

  const fetchData = (start: moment.Moment, end: moment.Moment) => {
    const params = {
      startTime: start.unix(),
      endTime: end.unix(),
      serviceName: data?.labels?.['service.name'] || data?.labels?.service_name,
      env: commonHeader?.namespace,
    };
    setLoading(true);
    getEventCenterEventsApi(params)
      .then((res) => {
        setList(res?.dat?.data?.list || []);
      })
      .finally(() => {
        setLoading(false);
      });
  };

  // 仅在用户手动改动 RangePicker 后才触发请求
  const onTimeRangeChange = (values) => {
    if (values) {
      userChangedRef.current = true;
      setTimeRange([values[0], values[1]]);
      fetchData(values[0], values[1]);
    }
  };

  return (
    <div className={styles.wrapper}>
      <div className={styles.toolbar}>
        <DatePicker.RangePicker showTime value={timeRange} onChange={onTimeRangeChange} format='YYYY-MM-DD HH:mm:ss' />
      </div>
      <Spin spinning={loading}>
        {list.length === 0 ? (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description='暂无数据' />
        ) : (
          <Timeline>
            {list.map((item: any, index: number) => (
              <Timeline.Item key={index}>
                <div className={styles.item}>
                  <div className={styles.header}>
                    <span className={styles.title}>{item.title}</span>
                    <span className={styles.time}>{item.startTime ? moment(item.startTime).format('YYYY-MM-DD HH:mm:ss') : '-'}</span>
                  </div>
                  <div className={styles.meta}>
                    <span className={styles.label}>来源：</span>
                    <span className={styles.value}>{item.source || '-'}</span>
                    <span className={styles.label} style={{ marginLeft: 16 }}>
                      操作人：
                    </span>
                    <span className={styles.value}>{item.operator || '-'}</span>
                  </div>
                  {item.detail && <div className={styles.detail}>{item.detail}</div>}
                </div>
              </Timeline.Item>
            ))}
          </Timeline>
        )}
      </Spin>
    </div>
  );
}

export default EventList;
