import { Button, Card, Form, Input, message, Select } from 'antd';
import React, { useEffect } from 'react';
import { editIndicatorGroup } from '@/services/indicator';

interface BaseProps {
  data: any;
  config: any;
}

function Base(props: BaseProps) {
  const [form] = Form.useForm();
  const { data, config } = props;

  useEffect(() => {
    console.log('data', data);
    form.setFieldsValue({
      target_id: data?.target_id,
      metric_group_key: data?.metric_group_key,
      metric_group_alias: data?.metric_group_alias,
      metric_group_category: data?.metric_group_category,
    });
  }, [data]);

  const onFinish = (values: any) => {
    let params: any = {
      ...values,
      source: config.source,
      metric_group_id: data?.metric_group_id,
    };
    editIndicatorGroup(params).then((res) => {
      console.log('res', res);
      message.success('保存成功');
    });
  };

  return (
    <Card title='基础信息'>
      <Form form={form} labelCol={{ span: 2 }} wrapperCol={{ span: 8 }} onFinish={onFinish}>
        {config.source === 'CUSTOM' && (
          <Form.Item label='应用' name='target_id' rules={[{ required: true }]}>
            <Input placeholder='请输入' disabled />
          </Form.Item>
        )}
        {config.source === 'SYSTEM' && (
          <Form.Item label='类别' name='metric_group_category' rules={[{ required: true }]}>
            <Select disabled placeholder='请选择' options={config?.option?.metricGroupCategoryOptions} fieldNames={{ label: 'name', value: 'code' }} showSearch></Select>
          </Form.Item>
        )}
        <Form.Item label='指标组英文名' name='metric_group_key' rules={[{ required: true }]}>
          <Input placeholder='请输入' disabled />
        </Form.Item>
        <Form.Item label='指标组中文名' name='metric_group_alias' rules={[{ required: true }]}>
          <Input placeholder='请输入' />
        </Form.Item>
        <Form.Item wrapperCol={{ offset: 2, span: 16 }}>
          <Button type='primary' htmlType='submit'>
            保存
          </Button>
        </Form.Item>
      </Form>
    </Card>
  );
}

export default Base;
