import React, { useContext, useEffect } from 'react';
import { Button, Form, Input, message } from 'antd';
import { DrawerForm } from '@ant-design/pro-form';
import { dutyAddApi, dutyUpdateApi } from '@/services/duty';
import { CommonStateContext } from '@/App';

interface Iprops {
  visible: boolean;
  data?: any;
  onOk: (name?: string) => void;
  onClose?: () => void;
}

function addModal(props: Iprops) {
  const { visible, data, onOk, onClose } = props;
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [form] = Form.useForm();

  const onFinish = async (values: any) => {
    const api = data ? dutyUpdateApi : dutyAddApi;
    let params = {
      ...values,
      groupId,
    };
    if (data) {
      params.id = data.id;
    }
    console.log(params);
    try {
      const res = await api(params);
      if (res) {
        message.success('操作成功');
        onOk(res?.id ? res : values.name);
      } else {
        throw new Error('操作失败');
      }
    } catch (error) {
      onOk();
    }
  };

  useEffect(() => {
    if (data) {
      form.setFieldsValue(data);
    }
  }, [data]);

  return (
    <DrawerForm
      form={form}
      open={visible}
      drawerProps={{
        destroyOnClose: true,
        onClose: () => {
          onClose?.();
        },
      }}
      onFinish={onFinish}
      title={data ? '编辑值班信息' : '创建值班'}
    >
      <Form.Item label='值班名称' name='name' rules={[{ required: true }]}>
        <Input placeholder='请输入值班名称'></Input>
      </Form.Item>
    </DrawerForm>
  );
}

export default addModal;
