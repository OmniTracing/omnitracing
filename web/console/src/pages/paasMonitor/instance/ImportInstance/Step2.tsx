import { Button, Form, message, Table, Select, Input } from 'antd';
import React, { useEffect, useState, forwardRef, useImperativeHandle } from 'react';
import { getTencentInstanceApi, getlistRegionApi, addPaasInstanceApi } from '@/services/paasMonitor';

interface IProps {
  open: boolean;
  groupId: number;
  typeArr: any;
  appInfo: any;
  namespace: string;
}

export default forwardRef((props: IProps, ref) => {
  const { open, groupId, typeArr, appInfo, namespace } = props;
  const [dataSource, setDataSource] = useState<any>([]);
  const [selectedRowKeys, setSelectedRowKeys] = useState<React.Key[]>([]);
  const [region, setRegion] = useState([]);
  const [loading, setLoading] = useState(false);
  const [form] = Form.useForm();
  const typeOptions = typeArr.map((item) => {
    return { label: item.name, value: item.type };
  });
  const [page, setPage] = useState({
    current: 1,
    pageSize: 10,
    total: 0,
  });
  const [query, setQuery] = useState({
    type: 'CDB',
  });

  const [selectedRows, setSelectedRows] = useState([]);

  useImperativeHandle(ref, () => ({
    next: () => {
      return {
        selectedRows,
        query,
      };
    },
  }));

  useEffect(() => {
    if (appInfo?.secretId) {
      if (groupId && typeArr.length > 0) {
        getTableData({
          type: typeArr[0].type,
          env: namespace,
          ...appInfo,
        });
      }
      getlistRegionApi({}).then((data) => {
        setRegion(data?.map((item) => ({ label: item.name, value: item.region })));
      });
    }
  }, [groupId, typeArr, appInfo]);

  useEffect(() => {
    if (!open) {
      form.setFieldsValue({
        type: 'CDB',
      });
    }
  }, [open]);

  const columns = [
    {
      dataIndex: 'instanceId',
      title: '实例ID/名称 ',
      hideInSearch: true,
      render: (_, record) => (
        <div>
          <div>{record.instanceId}</div>
        </div>
      ),
    },
    {
      dataIndex: 'instanceName',
      title: '实例名称 ',
      hideInSearch: true,
    },
    {
      dataIndex: 'secretKey',
      title: 'IP 端口',
      hideInSearch: true,
      render: (_, record) => (
        <div>
          {record.ip}:{record.port}
        </div>
      ),
    },
    // {
    //   dataIndex: 'type',
    //   title: '类型',
    //   hideInSearch: true,
    // },
    {
      dataIndex: 'statusDesc',
      title: '状态',
      hideInSearch: true,
    },
    {
      dataIndex: 'regionCname',
      title: '可用区',
      hideInSearch: true,
    },
  ];

  const onSelectChange = (newSelectedRowKeys: React.Key[], selectedRows) => {
    console.log('selectedRowKeys changed: ', newSelectedRowKeys);
    setSelectedRowKeys(newSelectedRowKeys);
    setSelectedRows(selectedRows);
  };

  const getTableData = (params) => {
    setLoading(true);
    getTencentInstanceApi({
      groupId: groupId,
      pageNo: page.current,
      pageSize: page.pageSize,
      ...query,
      ...params,
    }).then((data) => {
      setLoading(false);
      setDataSource(data.items || []);
      setPage({ current: data?.pageNo, pageSize: data?.pageSize, total: data?.total || 0 });
    });
  };

  const onFinish = (value) => {
    setQuery(value);
    getTableData({ ...value, pageNo: 1, ...appInfo, env: namespace });
  };

  return (
    <div className='p-[40px] pb-[0]'>
      <Form layout='inline' form={form} style={{ marginBottom: 20 }} initialValues={query} onFinish={onFinish}>
        <Form.Item label='Paas类型' name='type'>
          <Select style={{ width: 200 }} options={typeOptions}></Select>
        </Form.Item>
        <Form.Item label='可用区' name='region'>
          <Select style={{ width: 200 }} options={region}></Select>
        </Form.Item>
        <Form.Item label='ip' name='ip'>
          <Input></Input>
        </Form.Item>
        <Form.Item>
          <Button type='primary' htmlType='submit'>
            查询
          </Button>
        </Form.Item>
      </Form>
      <Table
        columns={columns}
        dataSource={dataSource}
        loading={loading}
        rowKey='instanceId'
        rowSelection={{
          selectedRowKeys,
          onChange: onSelectChange,
          getCheckboxProps: (record) => ({ disabled: record.selected === true }),
        }}
        scroll={{ y: 400 }}
        pagination={{ pageSize: page.pageSize, total: page.total }}
        onChange={(pagination) => {
          getTableData({ pageNo: pagination.current ?? 0, pageSize: pagination.pageSize ?? 10, ...appInfo, env: namespace });
        }}
      ></Table>
    </div>
  );
});
