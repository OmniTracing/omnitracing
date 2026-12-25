import { Input, Row, Col, Button, message, Popconfirm } from 'antd';
import { ProTable } from '@ant-design/pro-components';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { getDatasourceApi, getIntegrationApi, updateIntegrationApi, deleteIntegrationApi } from '@/services/imploded';
import PageLayout from '@/components/pageLayout';
import BusinessGroup from '@/components/BusinessGroup';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import { CommonStateContext } from '@/App';
import styles from './index.module.less';

const Index: FC = () => {
  const { t } = useTranslation('');
  let history = useHistory();
  const [dataSource, setDataSource] = useState([]);
  const [inputVal, setInputVal] = useState('');
  const actionRef = useRef<any>();
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;

  const initData = () => {
    getDatasourceApi().then((res) => {
      setDataSource(res);
    });
  };

  const filterData = useMemo(() => {
    return dataSource.filter((item: any) => {
      return item.name.toLowerCase().includes(inputVal.toLowerCase());
    });
  }, [dataSource, inputVal]);

  const toDetail = (item) => {
    console.log('item', item);
    history.push(`/implodedCenter/${item.datasourceType}?id=${item.id}`);
  };

  const updateStatus = (item) => {
    let status = 'enabled';
    if (item.status === 'enabled') {
      status = 'disabled';
    } else {
      status = 'enabled';
    }
    updateIntegrationApi({
      id: item.id,
      status,
    }).then(() => {
      message.success('状态更新成功');
      actionRef.current?.reloadAndRest();
    });
  };

  const deleteData = (item) => {
    deleteIntegrationApi(item.id).then(() => {
      message.success('删除成功');
      actionRef.current?.reloadAndRest();
    });
  };

  useEffect(() => {
    initData();
  }, []);

  useEffect(() => {
    actionRef.current?.reloadAndRest();
  }, [groupId]);

  const columns = [
    {
      dataIndex: 'integrationName',
      title: '集成',
      render: (_, record) => (
        <Button type='link' onClick={() => toDetail(record)}>
          {record.integrationName}
        </Button>
      ),
    },
    {
      title: '状态',
      dataIndex: 'status',
      valueEnum: {
        enabled: '启用',
        disabled: '停用',
      },
      // render: (_, record) => <div className={styles.content}>{record.status}</div>,
    },
    {
      title: '操作',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => (
        <div>
          <Button type='link' onClick={() => updateStatus(record)}>
            {record.status === 'enabled' ? '停用' : '启用'}
          </Button>
          {record.status === 'disabled' ? (
            <Popconfirm title='确定删除该数据?' onConfirm={() => deleteData(record)} okText='确定' cancelText='取消'>
              <Button type='link'>删除</Button>
            </Popconfirm>
          ) : (
            <></>
          )}
        </div>
      ),
    },
  ];

  return (
    <PageLayout title={t('集成中心')}>
      <div className={styles.container}>
        {/* <BusinessGroup /> */}
        <div className={styles.content}>
          <div className={styles.left}>
            <Input placeholder='搜索集成类型' value={inputVal} onChange={(e) => setInputVal(e.target.value)} />
            <div className={styles.sourceWrapper}>
              <Row gutter={[16, 24]}>
                {filterData.map((item: any, index) => (
                  <Col className='gutter-row' span={12} key={index} onClick={() => history.push(`/implodedCenter/${item.type}`)}>
                    <div className={styles.item}>
                      <img className={styles.icon} src={item.icon} alt='' />
                      <div className={styles.name}>{item.name}</div>
                    </div>
                  </Col>
                ))}
              </Row>
            </div>
          </div>
          <div className={styles.right}>
            <ProTable
              rowKey='id'
              columns={columns}
              options={false}
              scroll={{ x: '100%' }}
              actionRef={actionRef}
              request={(tablePram) => {
                console.log('tablePram', tablePram);
                return getIntegrationApi({
                  integrationName: tablePram.integrationName || '',
                  status: tablePram.status || '',
                  pageNo: tablePram.current || 1,
                  pageSize: tablePram.pageSize || 10,
                  groupId,
                }).then((data) => {
                  return {
                    data: data?.items || [],
                    success: true,
                    total: data?.total || 0,
                  };
                });
              }}
              pagination={{
                defaultPageSize: 10,
              }}
              onRow={(record) => {
                return {
                  onClick: () => {
                    console.log('record', record);
                  },
                };
              }}
            />
          </div>
        </div>
      </div>
    </PageLayout>
  );
};

export default Index;
