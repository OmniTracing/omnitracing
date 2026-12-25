import React, { forwardRef, useImperativeHandle, useRef } from 'react';
import { Button, Checkbox, Form, Input, Typography, Space } from 'antd';

const { Text, Link, Paragraph } = Typography;

const Step1 = forwardRef((props, ref) => {
  const [form] = Form.useForm();

  useImperativeHandle(ref, () => ({
    next: () => {
      return form.validateFields();
    },
  }));

  const layout = {
    labelCol: { span: 2 },
    wrapperCol: { span: 22 },
  };

  return (
    <div className='p-[40px]'>
      <Form {...layout} form={form}>
        <Form.Item label='APPID'>
          <Space>
            <Form.Item name='secretId' noStyle rules={[{ required: true, message: '请输入APPID' }]}>
              <Input style={{ width: 500 }} placeholder='请输入APPID' />
            </Form.Item>
            <Text type='secondary'>请在云平台访问管理控制台获取秘钥</Text>
          </Space>
        </Form.Item>
        <Form.Item name='secretKey' label='秘钥'>
          <Input style={{ width: 500 }} placeholder='请输入秘钥' />
        </Form.Item>
      </Form>
      <Paragraph>
        <pre>
          说明：1、请到腾讯云秘钥管理获取秘钥信息，获取方式如下图所示
          <br />
          <span className='pl-[42px]'>2、上述账号信息用于拉取腾讯PAAS实例，确保该秘钥有权限拉取PAAS实例</span>
        </pre>
        <img className='w-full' src='/image/cloud.png' alt='' />
      </Paragraph>
    </div>
  );
});

export default Step1;
