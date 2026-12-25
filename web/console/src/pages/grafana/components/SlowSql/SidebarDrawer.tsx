import React, { useEffect, useState } from 'react';
import { Drawer, Tabs, Table, Typography, Button, Spin } from 'antd';
import moment from 'moment';
import { getTimeRange } from '@/utils';
import { getSlowSqlApi, getSqlAdviceApi } from '@/services/sql';
import styles from './index.module.less';

const { Text } = Typography;
interface SidebarDrawerProps {
  visible: boolean;
  onClose: () => void;
  selectedRecord: any;
  filter: any;
  minDuration: number | undefined;
  maxDuration: number | undefined;
}

const SidebarDrawer: React.FC<SidebarDrawerProps> = ({ visible, onClose, selectedRecord, filter, minDuration, maxDuration }) => {
  const [detailLoading, setDetailLoading] = useState(false);
  const [activeTab, setActiveTab] = useState('optimization');
  const [detailList, setDetailList] = useState<any>([]);
  const [total, setTotal] = useState(0);
  const [adviceDlList, setAdviceDlList] = useState([]);
  const [loading, setLoading] = useState(false);

  const onTabChange = (key: string) => {
    setActiveTab(key);
  };

  const handleDetailSearch = (params) => {
    setDetailLoading(true);
    const [start, end] = getTimeRange(filter.range);
    const query = {
      startTime: start,
      endTime: end,
      namespace: filter.namespace,
      serviceName: filter.service_name,
      sqlTemplate: selectedRecord.sqlTemplate,
      minDuration,
      maxDuration,
      ...params,
    };
    getSlowSqlApi(query).then((res) => {
      console.log('getSlowSqlApi', res);
      setDetailList(res.dat.slowSqlDetails);
      setTotal(res.dat.total);
      setDetailLoading(false);
    });
  };

  const handleViewDetail = (record: any) => {
    // 这里可以打开模态框显示SQL详情
    window.open(record.traceIdUrl);
  };

  const columns = [
    {
      title: 'SQL执行时间',
      dataIndex: 'startTimeMillis',
      key: 'startTimeMillis',
      width: 150,
      render: (value) => moment(value).format('YYYY-MM-DD HH:mm:ss'),
    },
    {
      title: 'SQL语句',
      dataIndex: 'sqlTemplate',
      key: 'sqlTemplate',
      width: 150,
      render: (text) => (
        <Text style={{ width: 150 }} ellipsis={{ tooltip: text }}>
          {text}
        </Text>
        // <span>{text}</span>
      ),
    },
    { title: '数据库', dataIndex: 'dbName', key: 'dbName', width: 100 },
    { title: '账号', dataIndex: 'username', key: 'username', width: 120 },
    { title: '线程', dataIndex: 'executeThread', key: 'executeThread', width: 100 },
    { title: '耗时', dataIndex: 'duration', key: 'duration', width: 70 },
    { title: 'ip', dataIndex: 'refererHost', key: 'refererHost', width: 100 },
    {
      title: '操作',
      key: 'action',
      width: 100,
      render: (record: any) => (
        <div>
          {record.traceIdUrl && (
            <Button type='link' onClick={() => handleViewDetail(record)}>
              查看trace
            </Button>
          )}
        </div>
      ),
    },
  ];

  useEffect(() => {
    if (visible) {
      handleDetailSearch({ page: 1 });
      if (selectedRecord.dbRegion) {
        setLoading(true);
        getSqlAdviceApi({
          sql: selectedRecord.sqlTemplate,
          dbInstanceId: selectedRecord.dbInstance,
          region: selectedRecord.dbRegion,
          schema: selectedRecord.dbName,
        }).then((res) => {
          setAdviceDlList(res?.userSqlAdviceDetailList || []);
          setLoading(false);
        });
      }
    } else {
      setAdviceDlList([]);
    }
    setActiveTab('optimization');
  }, [visible]);

  return (
    <Drawer className={styles.drawer} title='明细' placement='right' width={1000} onClose={onClose} open={visible}>
      <Tabs
        activeKey={activeTab}
        onChange={onTabChange}
        items={[
          {
            key: 'optimization',
            label: '优化建议',
            children: (
              <div>
                <h4>SQL语句模板</h4>
                <div style={{ backgroundColor: '#f5f5f5', padding: '12px', borderRadius: '4px', marginBottom: '16px' }}>
                  <pre style={{ margin: 0, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>{selectedRecord?.sqlTemplate}</pre>
                </div>

                <h4>SQL优化建议</h4>
                <Spin spinning={loading}>
                  <div>
                    {adviceDlList.length > 0 ? (
                      <ul style={{ paddingLeft: '20px' }}>
                        {adviceDlList.map((item: any, index) => (
                          <li key={index}>
                            {item.name}：{item.advice}
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <div className='pl-[10px] text-[#999]'>暂无优化建议</div>
                    )}
                  </div>
                </Spin>
              </div>
            ),
          },
          {
            key: 'details',
            label: '详情',
            children: (
              <div>
                <div>
                  <Table
                    columns={columns}
                    dataSource={detailList}
                    rowKey='id'
                    loading={detailLoading}
                    pagination={{
                      pageSize: 10,
                      total,
                      onChange(page, pageSize) {
                        handleDetailSearch({ page });
                      },
                    }}
                    size='small'
                  />
                </div>
              </div>
            ),
          },
        ]}
      />
    </Drawer>
  );
};

export default SidebarDrawer;
