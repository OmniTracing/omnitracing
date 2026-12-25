import { Input, Row, Col, Button, message, Popconfirm, Switch, Select, Tabs, Form } from 'antd';
import { ProTable, QueryFilter, ProFormSelect, ProFormText } from '@ant-design/pro-components';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { getResourceList, getResourceType, getResourceName, subscribeApi, unSubscribeApi, getMySubscribe } from '@/services/resouceManage';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import styles from './index.module.less';

const ReuestSelect = ({ name, setValue }) => {
  const [labelArr, setLabelArr] = useState([]);

  useEffect(() => {
    if (name && name != undefined) {
      getResourceName(name).then((res) => {
        let obj = {};
        res.forEach((e) => {
          obj[e] = e;
        });
        setLabelArr(res);
        setValue(res[0]);
      });
    }
  }, [name]);

  return (
    <Select placeholder='请选择资源类型'>
      {labelArr.map((item: any) => (
        <Select.Option key={item} value={item}>
          {item}
        </Select.Option>
      ))}
    </Select>
  );
};

const TabTable = ({ tableType = 1 }) => {
  const [typeArr, setTypeArr] = useState([]);
  const [labelArr, setLabelArr] = useState([]);
  const [params, setParams] = useState<any>({});
  const [tableData1, setTableData1] = useState([]);
  const [loading, setLoading] = useState(true);
  const actionRef = useRef<any>();
  const formRef = useRef<any>();
  const [tableParams, setTableParams] = useState<any>({
    pagination: {
      current: 1,
      pageSize: 10,
    },
  });

  const getTable = (tablePram?: any) => {
    console.log('tablePram', tablePram);
    setLoading(true);
    let req: any;
    let reqParam: any = {};
    reqParam = {
      resourceType: params.resourceType,
      resourceNameLabel: params.resourceNameLabel,
      resourceName: params.resourceName,
      pageNo: tablePram?.current || 1,
      pageSize: tablePram?.pageSize || 10,
    };
    if (tableType === 1) {
      req = getResourceList;
    } else {
      req = getMySubscribe;
      delete reqParam.resourceNameLabel;
    }
    req(reqParam).then((data) => {
      setTableData1(data?.items || []);
      setTableParams({
        pagination: {
          ...tablePram,
          total: data?.total || 0,
        },
      });
      setLoading(false);
    });
  };

  const handleTableChange = (pagination) => {
    setTableParams({
      pagination,
    });
    getTable(pagination);
  };

  const InitSelect = () => {
    getResourceType().then((res) => {
      const obj = {};
      res.forEach((e) => {
        obj[e.key] = e.value;
      });
      setTypeArr(res);
      if (tableType === 1) {
        formRef.current.setFieldValue('resourceType', res[0].key);
        setParams({
          resourceType: res[0].key,
        });
        getName(res[0].key);
      }
    });
  };

  const getName = (name) => {
    getResourceName(name).then((res) => {
      let obj = {};
      res.forEach((e) => {
        obj[e] = e;
      });
      setLabelArr(res);
      formRef.current.setFieldValue('resourceNameLabel', res[0]);
      setParams((val) => {
        return {
          ...val,
          resourceNameLabel: res[0],
        };
      });
    });
  };

  const handleTypeChange = (value) => {
    getName(value);
  };

  const subscrip = (item) => {
    console.log('item', item);
    subscribeApi({
      resourceName: item.resourceName,
      resourceType: item.resourceType,
    }).then((res) => {
      message.success('订阅成功');
      getTable(tableParams.pagination);
    });
  };

  const unSubscrip = (item) => {
    unSubscribeApi({
      resourceName: item.resourceName,
      resourceType: item.resourceType,
    }).then((res) => {
      message.success('取消订阅成功');
      getTable(tableParams.pagination);
    });
  };

  useEffect(() => {
    InitSelect();
  }, []);

  useEffect(() => {
    if (tableType === 1) {
      if (params?.resourceNameLabel) {
        getTable();
      }
    } else {
      getTable();
    }
  }, [params]);

  const columns = [
    {
      dataIndex: 'resourceName',
      title: '资源名称',
    },
    {
      title: '资源类型',
      dataIndex: 'resourceType',
    },
    {
      title: '操作',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => (
        <div>
          {tableType === 1 ? (
            record.hasSubscribe ? (
              <Button type='link' onClick={() => unSubscrip(record)}>
                取消订阅
              </Button>
            ) : (
              <Button type='link' onClick={() => subscrip(record)}>
                订阅
              </Button>
            )
          ) : (
            <Button type='link' onClick={() => unSubscrip(record)}>
              取消订阅
            </Button>
          )}
        </div>
      ),
    },
  ];

  return (
    <div>
      {tableType === 1 ? (
        <QueryFilter
          labelWidth='auto'
          onReset={() => {
            setParams({});
          }}
          formRef={formRef}
          defaultCollapsed={false}
          onFinish={async (values) => {
            console.log('values', values);
            setParams(values);
          }}
          span={6}
        >
          <Form.Item label='资源类型' name='resourceType' rules={[{ required: true, message: '请选择资源类型' }]}>
            <Select placeholder='请选择资源类型' onChange={handleTypeChange}>
              {typeArr.map((item: any) => (
                <Select.Option key={item.key} value={item.key}>
                  {item.value}
                </Select.Option>
              ))}
            </Select>
          </Form.Item>
          <Form.Item label='类别枚举' name='resourceNameLabel' shouldUpdate rules={[{ required: true, message: '请选择资源类型' }]}>
            <Select
              placeholder='请选择资源类型'
              showSearch
              filterOption={(input, option) => {
                console.log('option', option);
                return (option?.value + '').toLowerCase().includes(input.toLowerCase());
              }}
            >
              {labelArr.map((item: any) => (
                <Select.Option key={item} value={item}>
                  {item}
                </Select.Option>
              ))}
            </Select>
          </Form.Item>
          <ProFormText name='resourceName' label='资源名称' placeholder='请输入资源名称' />
        </QueryFilter>
      ) : (
        <QueryFilter
          labelWidth='auto'
          onReset={() => {
            setParams({});
          }}
          formRef={formRef}
          defaultCollapsed={false}
          onFinish={async (values) => {
            console.log('values', values);
            setParams(values);
          }}
          span={6}
        >
          <Form.Item label='资源类型' name='resourceType'>
            <Select placeholder='请选择资源类型'>
              {typeArr.map((item: any) => (
                <Select.Option key={item.key} value={item.key}>
                  {item.value}
                </Select.Option>
              ))}
            </Select>
          </Form.Item>
          <ProFormText name='resourceName' label='资源名称' placeholder='请输入资源名称' />
        </QueryFilter>
      )}
      <ProTable
        loading={loading}
        rowKey='resourceName'
        columns={columns}
        options={false}
        search={false}
        scroll={{ x: '100%' }}
        actionRef={actionRef}
        dataSource={tableData1}
        pagination={tableParams.pagination}
        onChange={handleTableChange}
      />
    </div>
  );
};

const Index: FC = () => {
  const { t } = useTranslation('');
  const [key, setKey] = useState(0);

  return (
    <PageLayout title={t('资源订阅')}>
      <div className={styles.container}>
        <Tabs
          className={styles.tab}
          onChange={(val) => {
            if (val === '2') {
              setKey((val) => val + 1);
            }
          }}
          items={[
            {
              label: `所有资源`,
              key: '1',
              children: <TabTable />,
            },
            {
              label: `我订阅的`,
              key: '2',
              children: <TabTable tableType={2} key={key} />,
            },
          ]}
        ></Tabs>
      </div>
    </PageLayout>
  );
};

export default Index;
