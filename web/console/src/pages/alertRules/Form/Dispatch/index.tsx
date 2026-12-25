import React, { useEffect, useState, useContext } from 'react';
import { Form, Input, Select, Card, Switch } from 'antd';
import styles from './index.module.less';
import { panelBaseProps } from '../../constants';
import Notification from '../components/Notification';
import { templateConfig } from '@/services/alert';
import { getDispatcherList } from '@/services/strategy';
import { CommonStateContext } from '@/App';

interface Iprops {
  baseConfig: any;
  setNotify?: boolean;
  form?: any;
  initialValues: any;
  notifyTab: string;
  notifyChange: (tab: string) => void;
}
function index({ baseConfig, setNotify, form, initialValues, notifyTab, notifyChange }) {
  const [config, setConfig] = useState({});
  const { businessGroup } = useContext(CommonStateContext);
  const [dispatchStrategyList, setDispatchStrategyList] = useState<any[]>([]);
  const enableDispatchStrategy = Form.useWatch('enable_dispatch_strategy', form);

  const isEmpty = (value) => {
    if (!value || value.length === 0) {
      return true;
    }
    return false;
  };

  useEffect(() => {
    templateConfig({ codeList: [1, 2, 3, 4] }).then((res) => {
      setConfig(res);
      console.log('notifyExampleTemplate', res?.notifyExampleTemplate);
    });
  }, []);

  useEffect(() => {
    if (businessGroup?.ids) {
      getDispatcherList(businessGroup?.ids, 2).then((data) => {
        const list = (data || []).map((item: any) => ({
          label: item.strategyName,
          value: item.strategyId,
        }));
        console.log('dispatchStrategyList', list);
        setDispatchStrategyList(list);
      });
    }
  }, [businessGroup?.ids]);

  return (
    <Card
      {...panelBaseProps}
      title={
        <div>
          <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white inline-block'>3</div>分派配置
        </div>
      }
    >
      <Form.Item label='个人' name='notify_users'>
        <Select
          showSearch
          mode='multiple'
          placeholder='请选择人员'
          filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
          options={baseConfig?.userList}
          className='max-w-[1000px]'
        />
      </Form.Item>
      <Form.Item label='团队' name='notify_groups'>
        <Select
          showSearch
          mode='multiple'
          placeholder='请选择通知团队'
          filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
          options={baseConfig?.userGroupList}
          className='max-w-[1000px]'
        />
      </Form.Item>
      <Form.Item label='是否使用告警治理的分派策略' name='enable_dispatch_strategy' valuePropName='checked' className={styles.horizontal}>
        <Switch />
      </Form.Item>
      {!enableDispatchStrategy && (
        <Form.Item label='通知规则' name='dispatch_strategy_id' tooltip='选择通知规则后，告警通知将按照该规则进行分派，可在告警列表配置通知规则'>
          <Select
            showSearch
            allowClear
            placeholder='请选择通知规则'
            filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
            options={dispatchStrategyList}
            className='max-w-[1000px]'
          />
        </Form.Item>
      )}
      <Form.Item label='通知内容配置' name='setNotify' valuePropName='checked' className={styles.horizontal}>
        <Switch />
      </Form.Item>
      {setNotify && (
        <Form.Item noStyle>
          <Notification config={config} form={form} initialValues={initialValues} tab={notifyTab} notifyChange={notifyChange} />
        </Form.Item>
      )}
    </Card>
  );
}

export default index;
