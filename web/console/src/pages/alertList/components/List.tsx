import React from 'react';
import { ProColumns, ProTable, QueryFilter, ProFormSelect } from '@ant-design/pro-components';
import { useState, useRef, useEffect } from 'react';
import { statusEnum, statusImg, recoverEnum } from '../enum';
import { formatTime, formateDate } from '@/utils';
import { UserAddOutlined } from '@ant-design/icons';
import Drawer from './Drawer';
import styles from './List.module.less';

interface Iprops {
  request?: any;
  showSelect?: boolean;
}

export default function List({ request, showSelect = true }: Iprops) {
  const [params, setParams] = useState<any>({});
  const [open, setOpen] = useState(false);
  const [currentId, setCurrentId] = useState('');
  const formRef = useRef<any>();
  const actionRef = useRef<any>();

  const columns = [
    {
      dataIndex: 'severity',
      title: '',
      hideInSearch: true,
      width: 8,
      render: () => <div className={styles.sider}></div>,
    },
    {
      title: '',
      dataIndex: 'eventCnt',
      hideInSearch: true,
      render: (_, record) => (
        <div className={styles.content}>
          <div>{record.title}</div>
          <div className={styles.bottom}>
            <img className={styles.statusImg} src={statusImg[record.progress]} alt='' />
            <span className={styles.mr_16}>{statusEnum[record.progress]}</span>
            {record.progress === 'closed' ? (
              <>
                <img className={styles.statusImg} src={record.isRecovered ? recoverEnum.success : recoverEnum.fail} alt='' />
                <span className={styles.mr_16}>{record.isRecovered ? '已恢复' : '未恢复'}</span>
              </>
            ) : (
              <></>
            )}
            <span className={styles.mr_16}>告警已持续{formatTime(record)}</span>
            <span>{record.eventCnt}个关联事件</span>
          </div>
        </div>
      ),
    },
    {
      title: '',
      dataIndex: 'responders',
      width: 110,
      hideInSearch: true,
      render: (_, record) => <div className={styles.responders}>{record.dataSourceName}</div>,
    },
    {
      title: '',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => <div>{formateDate(record.startTime)}</div>,
    },
  ];

  useEffect(() => {
    actionRef.current?.reloadAndRest?.();
  }, [params]);

  return (
    <>
      {showSelect ? (
        <QueryFilter
          labelWidth='auto'
          onReset={() => {
            setParams({});
          }}
          formRef={formRef}
          defaultCollapsed={false}
          onValuesChange={async (values) => {
            setParams(values);
          }}
        >
          <ProFormSelect
            name='progress'
            label='告警状态'
            valueEnum={{
              '': '全部',
              triggered: '未关闭',
              closed: '已关闭',
            }}
          />
        </QueryFilter>
      ) : null}
      <ProTable
        rowKey='alertId'
        className={!showSelect ? styles.noTitle : ''}
        actionRef={actionRef}
        formRef={formRef}
        columns={columns}
        options={false}
        search={false}
        scroll={{ x: '100%' }}
        request={(tablePram) => request({ ...{ progress: [params.progress] }, ...tablePram })}
        pagination={{
          defaultPageSize: 10,
        }}
        onRow={(record) => {
          return {
            onClick: () => {
              console.log('record', record);
              setCurrentId(record.alertId);
              setOpen(true);
            },
          };
        }}
      />
      <Drawer open={open} onClose={() => setOpen(false)} incidentId={currentId} />
    </>
  );
}
