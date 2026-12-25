import React, { useState, useEffect } from 'react';
import { Modal, Select, Form, message } from 'antd';
import { getServicelistApi, savePassRelationApi } from '@/services/paasMonitor';

interface IProps {
  groupId: number;
  open: boolean;
  onCancel: () => void;
  onOk: (params) => void;
  instance: any;
  namespace: string;
}

function AddApplication(props: IProps) {
  const { open, groupId, onOk, onCancel, instance, namespace } = props;
  const [appList, setAppList] = useState([]);
  const [form] = Form.useForm();

  useEffect(() => {
    if (open) {
      getServicelistApi({ groupId, env: namespace }).then((res) => {
        console.log('res', res);
        setAppList(res);
      });
      form.setFieldsValue({ app: instance?.serviceList || [] });
    }
  }, [open]);

  const submit = () => {
    form.validateFields().then((values) => {
      console.log('values', values);
      const params = {
        groupId,
        instanceId: instance.instanceId,
        services: values.app,
        env: namespace,
      };
      onOk(params);
    });
  };

  return (
    <Modal title='关联应用' open={open} onOk={submit} onCancel={onCancel}>
      <Form form={form}>
        <Form.Item label='应用' name='app'>
          <Select
            fieldNames={{
              label: 'service',
              value: 'service',
            }}
            options={appList}
            mode='multiple'
            allowClear
            placeholder='请选择应用'
          />
        </Form.Item>
      </Form>
    </Modal>
  );
}

export default AddApplication;
