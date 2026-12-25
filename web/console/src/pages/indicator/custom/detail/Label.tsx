import React, { useEffect, useState } from 'react';
import { TableList } from '../create/Step3';
import { Button, Form, message } from 'antd';
import { ModalForm, ProFormSelect, ProFormText } from '@ant-design/pro-components';
import { getLabelListApi, editIndicatorLabel, deleteIndicatorLabel, addIndicatorLabel } from '@/services/indicator';

interface LabelProps {
  data: any;
  update: () => void;
  config: any;
}

function Label(props: LabelProps) {
  const { data, update, config } = props;
  const [form] = Form.useForm();
  const [modalOpen, setModalOpen] = useState(false);
  const [type, setType] = useState<'add' | 'edit'>('add');
  const [labelOptions, setLabelOptions] = useState([]);
  const [curLabel, setCurLabel] = useState<any>({});

  const addLabel = () => {
    setType('add');
    setModalOpen(true);
    form.resetFields();
  };

  const editLabel = (record) => {
    setType('edit');
    setModalOpen(true);
    form.setFieldsValue(record);
    setCurLabel(record);
    console.log('record', record);
  };

  const deleteLabel = (record) => {
    deleteIndicatorLabel(record.id).then((res) => {
      message.success('删除成功');
      update();
    });
  };

  const onFinish = async (values) => {
    let params = {
      ...values,
      source: config.source,
      metric_group_id: data.metric_group_id,
    };
    if (type === 'add') {
      addIndicatorLabel(params).then((res) => {
        message.success('添加成功');
        update();
        setModalOpen(false);
      });
    } else {
      params.id = curLabel.id;
      editIndicatorLabel(params).then((res) => {
        message.success('编辑成功');
        update();
        setModalOpen(false);
      });
    }
  };

  useEffect(() => {
    if (data.metrics) {
      let params = {
        target_id: data.target_id,
        metric_keys: data.metrics
          .map((e) => e.metric_key)
          ?.filter((item) => {
            if (item) {
              return true;
            } else {
              return false;
            }
          })
          ?.join(','),
      };
      getLabelListApi(params).then((res) => {
        console.log('res', res);
        setLabelOptions(res?.dat?.map((e) => ({ label: e, value: e })));
      });
    }
  }, [data]);

  return (
    <div>
      <div className='flex pb-[10px]'>
        <Button type='primary' className='mr-[10px]' onClick={addLabel}>
          新增维度
        </Button>
      </div>
      <TableList canEdit={true} config={config} data={data?.labels} onDelete={deleteLabel} onEdit={editLabel} />
      <ModalForm form={form} title='新增维度' open={modalOpen} onFinish={onFinish} onOpenChange={setModalOpen} layout='horizontal' labelCol={{ span: '3' }}>
        <ProFormSelect label='维度' disabled={type === 'edit'} name='label_key' rules={[{ required: true }]} options={labelOptions}></ProFormSelect>
        <ProFormText label='维度别名' name='label_alias' rules={[{ required: true }]} />
      </ModalForm>
    </div>
  );
}

export default Label;
