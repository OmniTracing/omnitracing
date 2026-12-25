import { Form, Input, Select } from 'antd';
import React, { forwardRef, useContext, useEffect, useImperativeHandle, useState } from 'react';
import { CommonStateContext } from '@/App';
import { getServicesByProject } from '@/services/trace';

interface Step1Props {
  current: number;
  config: any;
}

const Step1 = forwardRef((props: Step1Props, ref) => {
  const [form] = Form.useForm();
  const { current, config } = props;
  const { businessGroup } = useContext(CommonStateContext);
  const [serviceList, setServiceList] = useState([]);

  useImperativeHandle(ref, () => ({
    next: () => {
      return form.validateFields();
    },
  }));

  useEffect(() => {
    if (businessGroup?.id) {
      getServicesByProject({
        project_id: businessGroup?.id,
      }).then((res) => {
        console.log('getServicesByProject', res);
        let arr = res?.data?.list;
        if (arr) {
          arr = arr.map((e) => {
            return {
              label: e.target_id,
              value: e.target_id,
            };
          });
          console.log('arr', arr);
          setServiceList(arr);
        }
      });
    }
    if (current === 0) {
      form.setFieldValue('target_id', null);
    }
  }, [businessGroup]);

  return (
    <div className='pb-[10px]' style={{ display: current === 0 ? 'block' : 'none' }}>
      <Form form={form} labelCol={{ span: 2 }} wrapperCol={{ span: 8 }}>
        {config.source === 'CUSTOM' && (
          <Form.Item label='应用' name='target_id' rules={[{ required: true }]}>
            <Select placeholder='请选择' options={serviceList} showSearch></Select>
          </Form.Item>
        )}
        {config.source === 'SYSTEM' && (
          <Form.Item label='类别' name='metric_group_category' rules={[{ required: true }]}>
            <Select
              placeholder='请选择'
              options={config?.option?.metricGroupCategoryOptions}
              fieldNames={{ label: 'name', value: 'code' }}
              showSearch
            ></Select>
          </Form.Item>
        )}
        <Form.Item
          label='指标组英文名'
          name='metric_group_key'
          rules={[
            { required: true },
            {
              validator: (_, value) => {
                if (value) {
                  const regex = /^[A-Za-z][A-Za-z0-9_]*$/;
                  const flag = regex.test(value);
                  if (flag) {
                    return Promise.resolve();
                  } else {
                    return Promise.reject(new Error('请输入正确格式'));
                  }
                } else {
                  return Promise.resolve();
                }
              },
            },
          ]}
        >
          <Input placeholder='指标名只能包含字母、数字、或者_, 不能以_或数字开头' />
        </Form.Item>
        <Form.Item label='指标组中文名' name='metric_group_alias' rules={[{ required: true }]}>
          <Input placeholder='请输入' />
        </Form.Item>
      </Form>
    </div>
  );
});

export default Step1;
