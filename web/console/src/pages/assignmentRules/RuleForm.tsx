import { CommonStateContext } from '@/App';
import { CloseCircleOutlined, PlusOutlined } from '@ant-design/icons';
import { DrawerForm } from '@ant-design/pro-form';
import { Alert, Form, Input, Select, Space, Switch, message, Radio, Divider } from 'antd';
import React, { FC, useContext, useEffect } from 'react';
import styles from '@/pages/alertStrategy/components/DispatchRule/StrategyForm.module.less';
import GroupForm from '@/pages/alertStrategy/components/DispatchRule/GroupForm';

const isEmpty = (value) => {
  if (!value || value.length === 0) {
    return true;
  }
  return false;
};

const defaultRule = {
  userIdList: [],
  groupIdList: [],
  scheduleIdList: [],
  smart: false,
  handleTimeLimit: 30,
  alertUpgradeType: 2,
  groupChatList: [{ channelType: 11 }],
  groupChannelType: 11,
  viaPersonal: true,
  viaGroup: false,
};

const RuleForm: FC<{
  visible: boolean;
  initValue?: any;
  baseConfig: any;
  type: any;
  onOk?: (values: any) => void;
  onClose?: () => void;
}> = ({ visible, initValue, baseConfig, type, onOk, onClose }) => {
  const { businessGroup } = useContext(CommonStateContext);
  const [form] = Form.useForm();
  const isAdd = type === 'add';

  useEffect(() => {
    if (visible) {
      if (initValue && Object.keys(initValue)?.length > 0) {
        form.setFieldsValue(initValue);
      } else {
        form.setFieldsValue({
          strategyName: '',
          alertDispatcherUpgradeReqList: [{ ...defaultRule }],
        });
      }
    }
  }, [initValue, visible]);

  return (
    <DrawerForm
      title={isAdd ? '新增分派规则' : '编辑分派规则'}
      form={form}
      open={visible}
      width={720}
      drawerProps={{
        destroyOnClose: true,
        onClose: () => {
          onClose?.();
        },
      }}
      onFinish={async (values) => {
        onOk?.(values);
        return true;
      }}
    >
      <Alert message='说明提示' className='mb-8' description={<div>通知规则用于定义故障的升级分派环节，可单独管理后在告警规则中引用。</div>}></Alert>

      <div className='space-y-12'>
        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>1</div>
              <div className='font-bolder text-l1'>基础信息</div>
            </div>
            <div className='ml-8 text-l1 text-hint'></div>
          </div>

          <div className='one-test-ont flex-[2] rounded bg-fc-100 p-6 pb-2 pt-4 shadow-mf'>
            <Form.Item name='strategyName' rules={[{ required: true, message: '请输入规则名称' }]} label='规则名称'>
              <Input placeholder='输入规则名称'></Input>
            </Form.Item>
            <Form.Item name='strategyRemark' label='规则描述'>
              <Input.TextArea placeholder='请输入规则描述'></Input.TextArea>
            </Form.Item>
          </div>
        </div>

        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>2</div>
              <div className='font-bolder text-l1'>分派配置</div>
            </div>
          </div>

          <div className='one-test-ont flex-[2] rounded bg-fc-100 p-6 pb-2 pt-4 shadow-mf'>
            <Form.List name='alertDispatcherUpgradeReqList'>
              {(fields, { add, remove }) => {
                return (
                  <>
                    {fields.map(({ key, name, ...restField }) => (
                      <div className='mb-4 space-y-12' key={key}>
                        <div className={'group relative w-full rounded border border-solid border-fc-400 p-4 ' + (name > 0 ? 'mt-12' : '')}>
                          <Divider>环节{name + 1}</Divider>
                          {name > 0 ? (
                            <div className='absolute top-[-40px] flex w-full'>
                              <div className='relative z-10 mr-2 mt-1 flex h-6 w-10 items-center justify-center rounded border border-dashed border-fc-400 bg-fc-200 text-primary'>
                                升级
                              </div>
                              <div className='absolute left-[11px] top-[-10px] h-12 w-0 border border-r-0 border-dashed border-fc-400'></div>
                            </div>
                          ) : null}
                          <div>
                            <Form.Item
                              label='个人'
                              name={[name, 'userIdList']}
                              rules={[
                                ({ getFieldValue }) => ({
                                  validator(_, value) {
                                    const groupIdList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.groupIdList;
                                    const scheduleIdList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.scheduleIdList;
                                    if (isEmpty(value) && isEmpty(groupIdList) && isEmpty(scheduleIdList)) {
                                      return Promise.reject(new Error('请在个人、团队、值班中选择一个'));
                                    }
                                    return Promise.resolve();
                                  },
                                }),
                              ]}
                            >
                              <Select
                                showSearch
                                mode='multiple'
                                placeholder='请选择人员'
                                filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
                                options={baseConfig?.userList}
                                getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                              />
                            </Form.Item>
                            <Form.Item
                              label='团队'
                              name={[name, 'groupIdList']}
                              rules={[
                                ({ getFieldValue }) => ({
                                  validator(_, value) {
                                    const userIdList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.userIdList;
                                    const scheduleIdList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.scheduleIdList;
                                    if (isEmpty(value) && isEmpty(userIdList) && isEmpty(scheduleIdList)) {
                                      return Promise.reject(new Error('请在个人、团队、值班中选择一个'));
                                    }
                                    return Promise.resolve();
                                  },
                                }),
                              ]}
                            >
                              <Select
                                showSearch
                                mode='multiple'
                                placeholder='请选择通知团队'
                                filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
                                options={baseConfig?.userGroupList}
                                getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                              />
                            </Form.Item>
                            <Form.Item
                              label='值班'
                              name={[name, 'scheduleIdList']}
                              rules={[
                                ({ getFieldValue }) => ({
                                  validator(_, value) {
                                    const groupIdList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.groupIdList;
                                    const userIdList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.userIdList;
                                    if (isEmpty(value) && isEmpty(userIdList) && isEmpty(groupIdList)) {
                                      return Promise.reject(new Error('请在个人、团队、值班中选择一个'));
                                    }
                                    return Promise.resolve();
                                  },
                                }),
                              ]}
                              tooltip='值班配置文档'
                            >
                              <Select
                                showSearch
                                mode='multiple'
                                placeholder='请选择值班'
                                filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
                                options={baseConfig?.dutyScheduleList}
                                getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                              />
                            </Form.Item>
                            <Form.Item
                              label='智能分派'
                              name={[name, 'smart']}
                              valuePropName='checked'
                              tooltip='开启智能分派后，后台可以根据服务名，http接口名，dubbo接口名，ip值相关的配置规则进行转发'
                              className={styles.horizontal}
                            >
                              <Switch />
                            </Form.Item>
                            <Form.Item
                              label='以单聊渠道通知'
                              name={[name, 'viaPersonal']}
                              rules={[
                                ({ getFieldValue }) => ({
                                  validator(_, value) {
                                    const viaGroup = getFieldValue('alertDispatcherUpgradeReqList')[name]?.viaGroup;
                                    if (!value && !viaGroup) {
                                      return Promise.reject(new Error('请至少选择一个通知渠道'));
                                    }
                                    return Promise.resolve();
                                  },
                                }),
                              ]}
                              valuePropName='checked'
                              className={styles.horizontal}
                            >
                              <Switch />
                            </Form.Item>
                            <Form.Item shouldUpdate noStyle>
                              {({ getFieldValue }) => {
                                if (getFieldValue('alertDispatcherUpgradeReqList')[name]?.viaPersonal) {
                                  return (
                                    <>
                                      <Form.Item
                                        label='严重'
                                        className={styles.horizontal}
                                        name={[name, 'criticalChannels']}
                                        rules={[{ required: true, message: '请选择通知方式' }]}
                                      >
                                        <Select
                                          showSearch
                                          placeholder='请选择通知方式'
                                          filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
                                          options={baseConfig?.singleChannelList}
                                          mode='multiple'
                                          getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                                        />
                                      </Form.Item>
                                      <Form.Item
                                        label='警告'
                                        className={styles.horizontal}
                                        name={[name, 'warningChannels']}
                                        rules={[{ required: true, message: '请选择通知方式' }]}
                                      >
                                        <Select
                                          showSearch
                                          placeholder='请选择通知方式'
                                          filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
                                          options={baseConfig?.singleChannelList}
                                          mode='multiple'
                                          getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                                        />
                                      </Form.Item>
                                      <Form.Item
                                        label='提示'
                                        className={styles.horizontal}
                                        name={[name, 'infoChannels']}
                                        rules={[{ required: true, message: '请选择通知方式' }]}
                                      >
                                        <Select
                                          showSearch
                                          placeholder='请选择通知方式'
                                          filterOption={(input, option: any) => (option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
                                          options={baseConfig?.singleChannelList}
                                          mode='multiple'
                                          getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                                        />
                                      </Form.Item>
                                    </>
                                  );
                                }
                              }}
                            </Form.Item>
                            <Form.Item
                              label='以群聊渠道通知'
                              name={[name, 'viaGroup']}
                              rules={[
                                ({ getFieldValue }) => ({
                                  validator(_, value) {
                                    const viaPersonal = getFieldValue('alertDispatcherUpgradeReqList')[name]?.viaPersonal;
                                    if (!value && !viaPersonal) {
                                      return Promise.reject(new Error('请至少选择一个通知渠道'));
                                    }
                                    return Promise.resolve();
                                  },
                                }),
                              ]}
                              valuePropName='checked'
                              className={styles.horizontal}
                            >
                              <Switch />
                            </Form.Item>
                            <Form.Item shouldUpdate noStyle>
                              {({ getFieldValue }) => {
                                if (getFieldValue('alertDispatcherUpgradeReqList')[name]?.viaGroup) {
                                  return (
                                    <Form.Item
                                      name={[name, 'groupChatList']}
                                      label='群聊渠道'
                                      rules={[
                                        ({ getFieldValue }) => ({
                                          validator(_, value) {
                                            let flag = true;
                                            const groupChatList = getFieldValue('alertDispatcherUpgradeReqList')[name]?.groupChatList;
                                            (groupChatList || []).forEach((item: any) => {
                                              if (!item.webhookOrToken) {
                                                flag = false;
                                              }
                                            });
                                            if (!flag) {
                                              return Promise.reject(new Error('Webhook 通知地址或 Token 不能为空'));
                                            }
                                            return Promise.resolve();
                                          },
                                        }),
                                      ]}
                                    >
                                      <GroupForm baseConfig={baseConfig} />
                                    </Form.Item>
                                  );
                                }
                              }}
                            </Form.Item>
                            <Space.Compact style={{ alignItems: 'center' }}>
                              <span className='mr-2'>超过</span>
                              <Form.Item
                                style={{ marginBottom: 0 }}
                                name={[name, 'handleTimeLimit']}
                                rules={[{ required: true, message: '请输入时间' }]}
                              >
                                <Input style={{ width: 100 }} />
                              </Form.Item>
                              <span className='mx-2'>分钟后如果故障</span>
                              <Form.Item style={{ marginBottom: 0 }} initialValue={2} name={[name, 'alertUpgradeType']}>
                                <Radio.Group>
                                  <Radio.Button value={1}>未关闭</Radio.Button>
                                  <Radio.Button value={2}>未关闭且未认领</Radio.Button>
                                </Radio.Group>
                              </Form.Item>
                              ，则升级到下一环节
                            </Space.Compact>
                          </div>
                          {fields.length > 1 ? (
                            <div
                              onClick={() => {
                                remove(name);
                              }}
                              className='absolute right-[-12px] top-[-20px] cursor-pointer p-1 opacity-0 transition group-hover:opacity-100'
                            >
                              <CloseCircleOutlined className='iconpark-icon h-4 w-4 text-primary' />
                            </div>
                          ) : null}
                        </div>
                      </div>
                    ))}
                    <div className='flex justify-end'>
                      <button
                        type='button'
                        className='ant-btn css-kstbbx ant-btn-default'
                        onClick={() => {
                          add({ ...defaultRule });
                        }}
                      >
                        <div className='flex items-center'>
                          <PlusOutlined></PlusOutlined>
                          新增环节
                        </div>
                      </button>
                    </div>
                  </>
                );
              }}
            </Form.List>
          </div>
        </div>
      </div>
    </DrawerForm>
  );
};

export default RuleForm;
