import React, { useState, useEffect } from 'react';
import { Divider, List, Typography } from 'antd';
import moment from 'moment';
import TextMore from '@/components/TextMore';
import styles from './index.module.less';

interface Props {
  trace: any;
}

function index(props: Props) {
  const { trace } = props;
  const [data, setData] = useState([]);

  const transformTraceData = () => {
    const formData: any = {
      logs: [],
    };
    const spans = trace?.spans;
    const hasLog = (fields) => {
      return fields.filter((e) => e.event === 'error_log');
    };
    console.log('spans', spans);
    spans.forEach((span) => {
      span.logs.forEach((log) => {
        log?.fields?.forEach((field) => {
          if (field.key === 'event' && field.value === 'error_log') {
            formData.processID = span.processID;
            const logValue = log?.fields.find((e) => e.key === 'message.detail');
            console.log('logValue', log?.timestamp);
            formData.logs.push({
              timestamp: log?.timestamp ? moment(log?.timestamp / 1000).format('YYYY-MM-DD HH:mm:ss') : '',
              value: logValue?.value,
              processID: span.processID,
            });
          }
          if (field.key === 'exception.message') {
            formData.processID = span.processID;
            const stacktrace: any = log?.fields.find((e) => e.key === 'exception.stacktrace');
            formData.logs.push({
              timestamp: log?.timestamp ? moment(log?.timestamp / 1000).format('YYYY-MM-DD HH:mm:ss') : '',
              value: field?.value,
              stacktrace: stacktrace?.value,
              processID: span.processID,
            });
          }
        });
      });
    });
    // const serviceName = trace?.processes?.[formData.processID]?.serviceName;
    formData.logs.forEach((e) => (e.serviceName = trace?.processes?.[e.processID]?.serviceName));
    console.log('formData', formData);
    setData(formData.logs);
  };

  useEffect(() => {
    transformTraceData();
  }, [trace]);

  return (
    <div className={styles.wrapper}>
      <List
        size='large'
        bordered
        dataSource={data}
        renderItem={(item: any) => (
          <List.Item>
            <div>
              <span>{item.timestamp}</span>
              <span className={styles.tag}>服务名：{item.serviceName}</span>
              <span className={styles.text}>{item.value}</span>
              <TextMore rows={5} text={item.stacktrace} />
            </div>
          </List.Item>
        )}
      />
    </div>
  );
}

export default index;
