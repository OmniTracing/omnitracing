import React from 'react';
import { Space, Table, Tag, Typography, Spin, Tooltip, Button } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import moment from 'moment';
import styles from './index.module.less';
import { formateMs } from '@/utils';
import RightSquareOutlined from './logs.svg';
import Icon from '@ant-design/icons';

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
    let query = `trace_id:${item.traceId.trim()}`;
    let url = `apm?type=log&logQuery=${query}`;
    window.open(url);
  };

  const TagList = ({ tags }) => {
    // 最多显示2个Tag
    const visibleTags = tags.slice(0, 2);
    // 超出的Tag
    const hiddenTags = tags.slice(2);

    // 不需要省略的情况
    if (hiddenTags.length === 0) {
      return (
        <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
          {visibleTags.map((tag, index) => (
            <Tag key={index}>
              <span>{tag.label}</span>
              <span>（{tag.value}）</span>
            </Tag>
          ))}
        </div>
      );
    }

    // 需要省略的情况（hover显示全部）
    return (
      <Tooltip
        placement='top'
        color='white'
        title={
          <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
            {tags.map((tag, index) => (
              <Tag key={index}>
                <span>{tag.label}</span>
                <span>（{tag.value}）</span>
              </Tag>
            ))}
          </div>
        }
      >
        <div style={{ display: 'flex', gap: 4, alignItems: 'center', flexWrap: 'wrap' }}>
          {visibleTags.map((tag, index) => (
            <Tag key={index}>
              <span>{tag.label}</span>
              <span>（{tag.value}）</span>
            </Tag>
          ))}
          {/* 显示省略标记 */}
          <Tag color='gray'>+{hiddenTags.length}</Tag>
        </div>
      </Tooltip>
    );
  };

  const columns: ColumnsType<any> = [
    {
      title: 'trace ID',
      dataIndex: 'traceId',
      key: 'traceId',
      width: 350,
      render: (_, record) => (
        <div className={`${styles.column1} ${record.success !== undefined ? (record.success ? styles.success : styles.error) : ''}`}>
          <div>
            <Link onClick={() => onRowClick(record.traceId)} copyable>
              {record.traceId}
            </Link>
          </div>
          <div className={styles.time}>{moment(record.startTime).format('YYYY-MM-DD HH:mm:ss')}</div>
        </div>
      ),
    },
    {
      title: '耗时',
      dataIndex: 'duration',
      key: 'duration',
      width: 100,
      render: (text) => {
        return text === undefined ? <Spin /> : formateMs(text);
      },
    },
    {
      title: '服务名（调用数）',
      dataIndex: 'serviceCount',
      key: 'serviceCount',
      render: (value) => {
        let keys = value ? Object.keys(value) : [];
        let tags: any = [];
        keys.forEach((e) => {
          tags.push({
            label: e,
            value: value[e],
          });
        });
        return (
          <>
            {/* {keys.map((e, i) => {
              return (
                <Tag key={i} style={{ marginBottom: i === keys.length - 1 ? 0 : 2 }}>
                  <span>{e}</span>
                  <span>（{value[e]}）</span>
                </Tag>
              );
            })} */}
            <TagList tags={tags} />
          </>
        );
      },
    },
    {
      title: '当前服务接口',
      dataIndex: 'api',
      key: 'api',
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
      rowKey='traceId'
      loading={loading}
      columns={columns}
      dataSource={data}
    />
  );
}

export default index;
