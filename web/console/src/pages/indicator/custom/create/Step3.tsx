import { ModalForm, ProFormSelect, ProFormSwitch, ProFormText } from '@ant-design/pro-components';
import { Button, Form, Popconfirm, Table } from 'antd';
import React, { useState, forwardRef, useImperativeHandle, useEffect } from 'react';
import { getSystemLabel, getLabelListApi } from '@/services/indicator';
import { SOURCEMAP } from './config';

interface Step3Props {
  current: number;
  formData: any;
  config: any;
}

interface TableListProps {
  data: any[];
  canEdit?: boolean;
  onEdit?: (record: any) => void;
  onDelete?: (record: any) => void;
  config?: any;
}

export const TableList = ({ data, canEdit = true, onEdit, onDelete, config }: TableListProps) => {
  let columns: any = [
    {
      title: '维度别名',
      dataIndex: 'label_alias',
      key: 'label_alias',
    },
    {
      title: '维度名',
      dataIndex: 'label_key',
      key: 'label_key',
    },
    {
      title: '维度来源',
      dataIndex: 'source',
      key: 'source',
      render: (text) => {
        let map = {
          SYSTEM: '系统',
          CUSTOM: '自定义',
        };
        return map[text];
      },
    },
  ];

  let oper = [
    {
      title: '操作',
      dataIndex: 'oper',
      key: 'oper',
      hidden: !canEdit,
      render: (_, record) => (
        <div>
          <Button type='link' disabled={record.source === 'SYSTEM' && config?.source !== 'SYSTEM'} onClick={() => onEdit?.(record)}>
            编辑
          </Button>
          <Popconfirm title='确定删除该维度？' disabled={record.source === 'SYSTEM' && config?.source !== 'SYSTEM'} onConfirm={() => onDelete?.(record)}>
            <Button type='link' disabled={record.source === 'SYSTEM' && config?.source !== 'SYSTEM'}>
              删除
            </Button>
          </Popconfirm>
        </div>
      ),
    },
  ];

  if (canEdit) {
    columns = [...columns, ...oper];
  }

  return <Table rowKey='label_key' columns={columns} dataSource={data} pagination={false}></Table>;
};

const Step3 = forwardRef((props: Step3Props, ref) => {
  const { current, formData, config } = props;
  const [modalOpen, setModalOpen] = useState(false);
  const [type, setType] = useState<'add' | 'edit'>('add');
  const [labelList, setLabelList] = useState<any>([]);
  const [labelOptions, setLabelOptions] = useState([]);
  const [curLabel, setCurLabel] = useState<any>({});
  const [form] = Form.useForm();

  useImperativeHandle(ref, () => ({
    next: () => {
      return labelList;
    },
  }));

  const editLabel = (record) => {
    setType('edit');
    setModalOpen(true);
    form.setFieldsValue(record);
    setCurLabel(record);
  };

  const deleteLabel = (record) => {
    setLabelList((val) => val.filter((item) => item.label_key !== record.label_key));
  };

  const addLabel = () => {
    setType('add');
    setModalOpen(true);
    form.resetFields();
  };

  const onFinish = async (values) => {
    let params = {
      ...values,
      source: config?.source,
    };
    if (type === 'add') {
      setLabelList((val) => [...val, params]);
    } else {
      setLabelList((val) =>
        // 遍历数组，找到目标对象并返回修改后的副本
        val.map((item) => (item.label_key === curLabel.label_key ? { ...curLabel, ...values } : item)),
      );
    }
    return true;
  };

  useEffect(() => {
    getSystemLabel().then((res) => {
      console.log('res', res);
      setLabelList(res.dat);
    });
  }, []);

  useEffect(() => {
    if (formData.simpleMetrics) {
      let params = {
        target_id: formData.target_id,
        metric_keys: formData.simpleMetrics.map((e) => e.metric_key)?.join(','),
      };
      getLabelListApi(params).then((res) => {
        console.log('res', res);
        setLabelOptions(res?.dat?.map((e) => ({ label: e, value: e })));
      });
    }
  }, [formData]);

  return (
    <div style={{ display: current === 2 ? 'block' : 'none' }}>
      <div className='flex pb-[10px]'>
        <Button type='primary' className='mr-[10px]' onClick={addLabel}>
          新增维度
        </Button>
      </div>
      <TableList data={labelList} onDelete={deleteLabel} onEdit={editLabel} config={config}></TableList>
      <ModalForm form={form} title='新增维度' onFinish={onFinish} onOpenChange={setModalOpen} layout='horizontal' labelCol={{ span: '3' }} open={modalOpen}>
        <ProFormSelect label='维度' name='label_key' rules={[{ required: true }]} options={labelOptions}></ProFormSelect>
        <ProFormText label='维度别名' name='label_alias' rules={[{ required: true }]} />
      </ModalForm>
    </div>
  );
});

export default Step3;
