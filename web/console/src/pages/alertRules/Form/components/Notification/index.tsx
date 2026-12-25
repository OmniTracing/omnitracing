import React, { useEffect, useContext, useState } from 'react';
import { Space, Tabs, Select, Divider, Form, Input, Button, message } from 'antd';
import { getBaseConfig, genMockJson } from '@/services/strategy';
import { mockNotify } from '@/services/alert';
import { CommonStateContext } from '@/App';
import ReactMarkdown from '@/components/Markdown';
import styles from './index.module.less';

interface Iprops {
  config: any;
  form?: any;
  initialValues: any;
  tab: string;
  notifyChange: (tab: string) => void;
}

const { TextArea } = Input;

function index(props: Iprops) {
  const { config, form, initialValues, tab, notifyChange } = props;
  const [baseConfig, setBaseConfig] = useState<any>({
    templateList: [],
  });
  const { businessGroup } = useContext(CommonStateContext);
  const [originData, setOriginData] = useState('');

  useEffect(() => {
    console.log('businessGroup?.ids', businessGroup?.ids);
    if (businessGroup?.ids) {
      getBaseConfig(businessGroup?.ids).then((data) => {
        setBaseConfig(data || {});
      });
    }
  }, [businessGroup?.ids]);

  useEffect(() => {
    const value = form.getFieldValue('notify_transform_rule');
    if (!value) {
      form.setFieldValue(['notify_transform_rule'], config.notifyExampleTemplate);
    }
  }, [config]);

  useEffect(() => {
    if (initialValues?.notify_template_id) {
      notifyChange('1');
    }
    if (initialValues?.notify_transform_rule) {
      notifyChange('2');
    }
  }, [initialValues]);

  const mockClick = () => {
    if (originData === '') {
      message.error('请先生成模拟数据');
      return;
    }
    mockNotify({
      transformRule: form.getFieldValue('notify_transform_rule'),
      transformVal: originData,
    }).then(() => {
      message.success('通知成功');
    });
  };

  const getMockData = () => {
    const { prom_ql_builder } = form.getFieldsValue();
    genMockJson(prom_ql_builder).then((data) => {
      setOriginData(data?.mockIncidentJson);
    });
  };

  const Item1 = () => {
    return (
      <div className={styles.templateRow}>
        按照模版
        <Form.Item name='notify_template_id' rules={[{ required: tab === '1' ? true : false, message: '请选择通知模板' }]}>
          <Select className={styles.select} placeholder='请选择通知模板'>
            {baseConfig?.templateList?.map((item) => (
              <Select.Option key={item.value} value={item.value}>
                {item.label}
              </Select.Option>
            ))}
          </Select>
        </Form.Item>
        进行通知
      </div>
    );
  };

  const Item2 = () => {
    return (
      <div>
        <div className={styles.content}>
          <div className={styles.left}>
            <Divider>模板配置</Divider>
            <Form.Item label='模板脚本' name='notify_transform_rule' rules={[{ required: true, message: '请输入模板脚本' }]}>
              <TextArea rows={8} placeholder='请输入模板脚本' />
            </Form.Item>
            <Divider>测试模板</Divider>
            <Form.Item label='原始数据内容'>
              <TextArea rows={8} value={originData} onChange={(e) => setOriginData(e.target.value)} placeholder='原始数据内容' />
            </Form.Item>
            <Form.Item>
              <Space>
                <Button onClick={mockClick}>模拟通知</Button>
                <Button onClick={getMockData}>生成模拟数据</Button>
              </Space>
            </Form.Item>
          </div>
          <div className={styles.right}>
            <div className={styles.title}>文档说明</div>
            <ReactMarkdown content={config?.templateDosContent}></ReactMarkdown>
          </div>
        </div>
      </div>
    );
  };

  return (
    <div>
      <Tabs
        activeKey={tab}
        className={styles.tabs}
        onChange={(val) => notifyChange(val)}
        items={[
          {
            label: `选择通知模版`,
            key: '1',
            children: <Item1 />,
          },
          {
            label: `自定义模版内容`,
            key: '2',
            children: <Item2 />,
          },
        ]}
      />
    </div>
  );
}

export default index;
