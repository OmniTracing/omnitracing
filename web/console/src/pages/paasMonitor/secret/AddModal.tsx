import { ModalForm, ProFormText } from '@ant-design/pro-components';
import { Button, Form, message } from 'antd';
import React, { useEffect } from 'react';
import { addPaasKeyApi, updatePaasKeyApi } from '@/services/paasMonitor';

interface IProps {
  open: boolean;
  onCancel: () => void;
  onOk: () => void;
  groupId: number;
  initialValues: any;
}

export default (props: IProps) => {
  const { open, groupId, onOk, onCancel, initialValues } = props;
  const [form] = Form.useForm();

  useEffect(() => {
    if (open && initialValues) {
      form.setFieldsValue(initialValues);
    }
  }, [open, initialValues]);

  return (
    <ModalForm
      title={initialValues ? '编辑秘钥' : '新增秘钥'}
      form={form}
      autoFocusFirstInput
      open={open}
      modalProps={{
        destroyOnClose: true,
        onCancel,
        afterClose() {
          form.resetFields();
        },
      }}
      preserve={false}
      layout='horizontal'
      labelCol={{ span: 3 }}
      onFinish={async (values) => {
        console.log(values);
        const isEdit = !!initialValues;
        const requst = isEdit ? updatePaasKeyApi : addPaasKeyApi;
        let params = {
          groupId,
          ...values,
        };
        if (isEdit) {
          params.id = initialValues.id;
        }
        await requst(params);
        message.success('提交成功');
        onOk();
      }}
    >
      <ProFormText rules={[{ required: true, message: '请输入SecretId' }]} width='md' name='secretId' label='SecretId' placeholder='请输入SecretId' />

      <ProFormText rules={[{ required: true, message: '请输入SecretKey' }]} width='md' name='secretKey' label='SecretKey' placeholder='请输入SecretKey' />
    </ModalForm>
  );
};
