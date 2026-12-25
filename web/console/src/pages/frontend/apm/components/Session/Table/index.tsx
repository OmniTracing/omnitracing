import React from 'react';
import { Space, Table, Tag, Typography, Spin, Tooltip, Button } from 'antd';
import { UserOutlined } from '@ant-design/icons';
import type { ColumnsType } from 'antd/es/table';
import moment from 'moment';
import styles from './index.module.less';
import { formateMs } from '@/utils';

const { Link } = Typography;

interface Props {
  data: any;
  onRowClick: (id: string) => void;
  loading: boolean;
  // loadMore?: any;
  service?: any;
}

function index({ data, onRowClick, loading = false, service }: Props) {
  const toLog = (item: any) => {
    let query = `tags.session.id:${item.id.trim()}`;
    let url = `/frontend-monitor/apm?type=log&logQuery=${query}`;
    window.open(url);
  };

  const columns: ColumnsType<any> = [
    {
      title: 'Session ID',
      dataIndex: 'SessionId',
      key: 'SessionId',
      width: 350,
      render: (_, record) => (
        <div className={`${styles.column1} ${record.success !== undefined ? (record.success ? styles.success : styles.error) : ''}`}>
          <div>
            <Link onClick={() => onRowClick(record.id)} copyable>
              {record.id}
            </Link>
          </div>
          <div className={styles.time}>
            <span>{record.start_time && moment(Number(record.start_time)).format('YYYY-MM-DD HH:mm:ss')}</span>
            {record.uid && (
              <span className={styles.uid}>
                <UserOutlined /> @{record.uid}
              </span>
            )}
          </div>
        </div>
      ),
    },
    {
      title: '耗时',
      dataIndex: 'duration',
      key: 'duration',
      width: 100,
      render: (text) => {
        return text === undefined ? <Spin /> : formateMs(Number(text));
      },
    },
    {
      title: 'View数',
      dataIndex: 'count_view',
      key: 'count_view',
    },
    {
      title: 'Error数',
      dataIndex: 'count_error',
      key: 'count_error',
    },
    {
      title: 'Action数',
      dataIndex: 'count_action',
      key: 'count_action',
    },
    {
      title: 'Resource数',
      dataIndex: 'count_resource',
      key: 'count_resource',
    },
    {
      title: '开始View',
      dataIndex: 'start_view',
      key: 'start_view',
    },
    {
      title: '结束View',
      dataIndex: 'end_view',
      key: 'end_view',
    },
    {
      title: '操作',
      dataIndex: 'operation',
      key: 'operation',
      width: 100,
      fixed: 'right',
      render: (_, record) => (
        <div>
          <Button type='link' onClick={() => toLog(record)}>
            查询日志
          </Button>
        </div>
      ),
    },
  ];

  return (
    <Table
      className='trace-table'
      pagination={false}
      scroll={{ y: 'calc(100vh - 274px)' }}
      rowKey='id'
      loading={loading}
      columns={columns}
      dataSource={data}
    />
  );
}

export default index;
