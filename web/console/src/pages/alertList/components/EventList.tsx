import React, { useState } from 'react';
import { Timeline } from 'antd';
import styles from './EventList.module.less';
import { Button, Tag, Typography } from 'antd';
import ReactJson from 'react-json-view';
import { formatTime2, formateDate, secondToDate } from '@/utils';
import TextMore from '@/components/TextMore';
import moment from 'moment';

const { Link } = Typography;

interface Props {
  data: any;
}

const Content = ({ item }) => {
  const [json, setJSON] = useState(false);

  const btnClick = () => {
    setJSON((data) => !data);
  };

  const goLog = () => {
    let title = item.title.trim();
    title = title.replace(/(")/g, '\\$1');
    title = '"' + title + '"';
    let m = moment(item.eventTime * 1000).format('YYYY-MM-DD HH:mm');
    let url = `/log/explorer?index_name=${item.labels.index_name}*&query_string=${title}&data_source_name=elasticsearch&data_source_id=2&time=${m}`;
    window.open(url);
  };

  return (
    <>
      {json ? <ReactJson displayDataTypes={false} src={item.labels} name={false} /> : <TextMore rows={10} text={item.description}></TextMore>}
      <Button type='text' className={styles.btn1} onClick={btnClick}>
        {json ? '查看详情' : '查看标签'}
      </Button>
    </>
  );
};

export default function OperateList({ data }: Props) {
  return (
    <Timeline>
      {data.map((item: any, index: number) => {
        const statusMap = {
          ok: 'success',
          warning: 'warning',
        };
        return (
          <Timeline.Item key={index}>
            {
              <div className={styles.item}>
                <div className={styles.left}>{formatTime2(item.eventTime)}前</div>
                <div className={styles.right}>
                  <div className={styles.top}>
                    <div className={styles.l}>
                      <Tag color={statusMap[item.status]}>{item.status}</Tag>
                      <span>{item.title}</span>
                    </div>
                    <span className={styles.r}>{formateDate(item.eventTime)}</span>
                  </div>
                  <div className={styles.bottom}>
                    <Content item={item}></Content>
                  </div>
                </div>
              </div>
            }
          </Timeline.Item>
        );
      })}
    </Timeline>
  );
}
