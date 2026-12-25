import React, { useState, useEffect, forwardRef, useImperativeHandle } from 'react';
import { Button, Form, message, Table } from 'antd';
import AddApplication from '../AddApplication';

interface Iprops {
  dataSource: any[];
  groupId: number;
  namespace: string;
}

const Step3 = forwardRef((props: Iprops, ref) => {
  const { dataSource, namespace, groupId } = props;
  const [loading, setLoading] = useState(false);
  const [relatedOpen, setRelatedAppOpen] = useState(false);
  const [current, setCurrent] = useState({});
  const [serviceArray, setServiceArray] = useState<any>([]);
  const [tableData, setTableData] = useState<any>([]);

  useEffect(() => {
    if (dataSource.length > 0) {
      setTableData([...dataSource]);
    }
  }, [dataSource]);

  useImperativeHandle(ref, () => ({
    next: () => {
      return tableData;
    },
  }));

  const columns = [
    {
      dataIndex: 'instanceId',
      title: '实例ID',
      hideInSearch: true,
      render: (_, record) => (
        <div>
          <div>{record.instanceId}</div>
        </div>
      ),
    },
    {
      dataIndex: 'instanceName',
      title: '实例名称',
      hideInSearch: true,
    },
    {
      dataIndex: 'regionCname',
      title: '可用区',
      hideInSearch: true,
    },
    {
      dataIndex: 'serviceList',
      title: '关联应用',
      hideInSearch: true,
      render: (_, record) => <div>{record?.serviceList?.join('，')}</div>,
    },
    {
      title: '操作',
      key: 'action',
      render: (_, record) => (
        <Button type='primary' onClick={() => relatedApp(record)}>
          关联应用
        </Button>
      ),
    },
  ];

  const relatedApp = (record) => {
    setCurrent(record);
    setRelatedAppOpen(true);
  };

  const addAppOk = (params) => {
    const { instanceId, services } = params;
    const newData = [...tableData];
    newData.forEach((item) => {
      if (item.instanceId === instanceId) {
        item.serviceList = services;
      }
    });
    setTableData(newData);
    setRelatedAppOpen(false);
  };

  return (
    <div className='p-[40px] pb-[0]'>
      <Table columns={columns} dataSource={tableData} loading={loading} rowKey='instanceId' scroll={{ y: 500 }} pagination={false}></Table>
      <AddApplication namespace={namespace} groupId={groupId} open={relatedOpen} instance={current} onOk={addAppOk} onCancel={() => setRelatedAppOpen(false)} />
    </div>
  );
});

export default Step3;
