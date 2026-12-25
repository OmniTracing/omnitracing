import React, { useEffect } from 'react';
import { Form, Input, Select, FormInstance } from 'antd';

interface Props {
  form: FormInstance;
  initialValues?: Record<string, any>;
}

const StepInfo: React.FC<Props> = ({ form, initialValues }) => {
  useEffect(() => {
    if (initialValues) {
      form.setFieldsValue(initialValues);
    }
  }, [initialValues]);

  return (
    <Form form={form} layout='vertical' preserve>
      <Form.Item
        label='应用名'
        name='target_id'
        rules={[
          { required: true, message: '请输入应用名' },
          { pattern: /^[a-zA-Z][a-zA-Z0-9_-]{1,63}$/, message: '仅支持字母、数字、下划线、连字符，且以字母开头，长度2-64' },
        ]}
      >
        <Input placeholder='例如：user-service' />
      </Form.Item>
      <Form.Item label='应用别名' name='alias'>
        <Input placeholder='应用别名可输入中文' />
      </Form.Item>
      <Form.Item
        label='Git 仓库地址'
        name='git_url'
        rules={[
          {
            pattern: /^(https?:\/\/|git@)[\w.\-@:/]+(\.git)?$/i,
            message: '请输入合法的 Git 仓库地址（支持 http(s):// 或 git@ 开头）',
          },
        ]}
      >
        <Input placeholder='例如：https://github.com/your-org/your-service.git' />
      </Form.Item>
    </Form>
  );
};

export default StepInfo;
