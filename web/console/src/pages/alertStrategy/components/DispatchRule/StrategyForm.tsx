import { CommonStateContext } from '@/App';
import { updateDispatcher, addDispatcher } from '@/services/strategy';
import { getLabelValue } from '@/services/common';
import { CloseCircleOutlined, MinusCircleOutlined, PlusOutlined, QuestionCircleOutlined, PlusCircleOutlined } from '@ant-design/icons';
import { DrawerForm } from '@ant-design/pro-form';
import { useRequest } from 'ahooks';
import { Alert, Form, Input, Select, Space, Tooltip, Radio, DatePicker, Button, message, Switch, Divider } from 'antd';
import React, { FC, useContext, useEffect, useMemo } from 'react';
import styles from './StrategyForm.module.less';
import moment from 'moment';
import ValueSelect from '../ValueSelect';
import { week } from '../../config';
import GroupForm from './GroupForm';

const { Option } = Select;
const { RangePicker } = DatePicker;

const isEmpty = (value) => {
  if (!value || value.length === 0) {
    return true;
  }
  return false;
};

const isRuleValueValid = (value) => {
  if (Array.isArray(value)) {
    return value.length > 0;
  }
  return value !== undefined && value !== null && String(value).trim() !== '';
};

const Drawer: FC<{
  visible: boolean;
  initValue?: any;
  baseConfig: any;
  type: any;
  onOk?: () => void;
  onClose?: () => void;
}> = ({ visible, initValue, baseConfig, type, onOk, onClose }) => {
  const { labelKeys } = useContext(CommonStateContext);
  const [form] = Form.useForm();
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;

  const isAdd = type === 'add';

  useEffect(() => {
    if (Object.keys(initValue)?.length > 0 && visible) {
      form.setFieldsValue(initValue);
    } else {
      form.setFieldsValue({
        strategyName: '策略1',
        strategyRemark: '',
        time: 'all',
        type: 1,
        templateId: 3,
        alertDispatcherRuleItemList: [[{ key: undefined, operate: '==', value: [] }]],
        dayOfWeekEditItemList: [{ dayOfWeek: [1], timePicker: [] }],
        alertDispatcherUpgradeReqList: [
          {
            userIdList: [],
            groupIdList: [],
            smart: false,
            handleTimeLimit: 30,
            alertUpgradeType: 2,
            groupChatList: [{ channelType: 11 }],
            groupChannelType: 11,
            viaPersonal: true,
            viaGroup: false,
          },
        ],
      });
    }
  }, [initValue, visible]);

  return (
    <DrawerForm
      title={isAdd ? '新增策略' : '编辑策略'}
      form={form}
      open={visible}
      width={900}
      drawerProps={{
        destroyOnClose: true,
        onClose: () => {
          onClose?.();
        },
      }}
      onValuesChange={(val) => {
        if (val.time === 'segmentation') {
          form.setFieldValue('dayOfWeekEditItemList', [{ dayOfWeek: [1], timePicker: [] }]);
        }
      }}
      onFinish={async (values) => {
        console.log('values', values);
        let params = JSON.parse(JSON.stringify({ ...values, contextMap: { time: values.time, type: values.type } }));
        if (params?.dayOfWeekEditItemList?.length > 0) {
          params.dayOfWeekEditItemList = params.dayOfWeekEditItemList.map((item: any) => {
            item.beginTime = moment(item.timePicker[0]).format('HH:mm');
            item.endTime = moment(item.timePicker[1]).format('HH:mm');
            return item;
          });
        }
        if (params?.dayOfWeekEditItemList > 0) {
          params.alertDispatcherUpgradeReqList = params.alertDispatcherUpgradeReqList.map((item: any) => {
            item.handleTimeLimit = Number(item.handleTimeLimit);
            return item;
          });
        }
        // 故障选择为全部时，不下发条件
        if (params.type === 1) {
          params.alertDispatcherRuleItemList = [];
        }

        if (!params?.viaGroup) {
          delete params?.groupChatList;
        }

        params?.alertDispatcherUpgradeReqList?.forEach((e) => {
          delete e?.alertChannelList;
        });

        console.log('params: ', params);

        let res = false;

        if (isAdd) {
          res = await addDispatcher({
            groupId: Number(groupId),
            ...params,
            type: 1,
          });
        } else {
          res = await updateDispatcher({
            ...initValue,
            ...params,
            type: 1,
          });
        }
        if (res) {
          message.success('提交成功');
          onOk?.();
        }

        return true;
      }}
    >
      <Alert
        message={'说明提示'}
        className='mb-8'
        description={
          <div>
            <div>您可以设定多个分派策略，新故障触发后将依次匹配，匹配到即进行人员分派，并停止匹配</div>
          </div>
        }
      ></Alert>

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
            <Form.Item name='strategyName' rules={[{ required: true, message: '请输入策略名称' }]} label='策略名称'>
              <Input placeholder='输入策略名称'></Input>
            </Form.Item>
            <Form.Item name='strategyRemark' label='策略描述'>
              <Input.TextArea placeholder='请输入策略描述'></Input.TextArea>
            </Form.Item>
          </div>
        </div>

        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>2</div>
              <div className='font-bolder text-l1'>策略配置</div>
            </div>
          </div>

          <div className='one-test-ont flex-[2] rounded bg-fc-100 p-6 pb-2 pt-4 shadow-mf'>
            <div className={styles.row}>
              在
              <Form.Item name='time' noStyle>
                <Radio.Group className={styles.ml20}>
                  <Radio.Button value='all'>全部</Radio.Button>
                  <Radio.Button value='segmentation'>分段</Radio.Button>
                </Radio.Group>
              </Form.Item>
              时间内，
            </div>
            <Form.Item shouldUpdate noStyle>
              {({ getFieldValue }) => {
                const time = getFieldValue('time');
                if (time === 'segmentation') {
                  return (
                    <Form.List name='dayOfWeekEditItemList'>
                      {(fields, { add, remove }) => {
                        return (
                          <>
                            {fields.map((field) => (
                              <Space key={field.key} align='baseline' style={{ margin: '0 0 0px 30px' }}>
                                <span>星期</span>
                                <Form.Item {...field} name={[field.name, 'dayOfWeek']} rules={[{ required: true, message: '请选择日期' }]}>
                                  <Select
                                    getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                                    mode='multiple'
                                    allowClear
                                    style={{ width: 150 }}
                                    placeholder='选择日期'
                                  >
                                    {week.map((item) => (
                                      <Option key={item.value} value={item.value}>
                                        {item.label}
                                      </Option>
                                    ))}
                                  </Select>
                                </Form.Item>
                                <Form.Item {...field} name={[field.name, 'timePicker']} rules={[{ required: true, message: '请选择时间' }]}>
                                  <RangePicker picker='time' format='HH:mm' />
                                </Form.Item>
                                <PlusCircleOutlined onClick={() => add()} />
                                {fields.length > 1 && <MinusCircleOutlined onClick={() => remove(field.name)} />}
                              </Space>
                            ))}
                          </>
                        );
                      }}
                    </Form.List>
                  );
                } else {
                  return <></>;
                }
              }}
            </Form.Item>

            <div className={styles.row}>
              针对
              <Form.Item name='type' noStyle>
                <Radio.Group className={styles.ml8}>
                  <Radio.Button value={1}>全部</Radio.Button>
                  <Radio.Button value={2}>部分</Radio.Button>
                </Radio.Group>
              </Form.Item>
              故障，
            </div>

            <Form.Item shouldUpdate noStyle>
              {({ getFieldValue }) =>
                getFieldValue('type') === 2 && (
                  <Form.List name='alertDispatcherRuleItemList'>
                    {(fields, { add, remove }) => {
                      return (
                        <>
                          {fields.map(({ key, name, ...restField }) => (
                            <div className='mb-4 space-y-12' key={key}>
                              <div className={'group relative w-full rounded border border-solid border-fc-400 p-4 ' + (name > 0 ? 'mt-12' : '')}>
                                {name > 0 ? (
                                  <div className='absolute top-[-40px] flex w-full'>
                                    <div className='relative z-10 mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded border border-dashed border-fc-400 bg-fc-200 text-primary'>
                                      或
                                    </div>
                                    <div className='absolute left-[11px] top-[-10px] h-12 w-0 border border-r-0 border-dashed border-fc-400'></div>
                                  </div>
                                ) : null}
                                <Form.List name={[name]}>
                                  {(fields2, { add: add2, remove: remove2 }) => {
                                    return (
                                      <>
                                        <div className='space-y-2'>
                                          {fields2.map(({ key: key2, name: name2, ...restField }) => {
                                            return (
                                              <div className='flex items-start justify-between' key={key2}>
                                                <div className='flex flex-1'>
                                                  <Space.Compact className='w-full'>
                                                    {name2 > 0 ? (
                                                      <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'>
                                                        且
                                                      </div>
                                                    ) : null}
                                                    <Form.Item
                                                      name={[name2, 'key']}
                                                      rules={[{ required: true, message: '请选择和输入key' }]}
                                                      className='w-fit max-w-[320px] flex-grow-0 min-w-[160px] -mr-1'
                                                    >
                                                      <Select
                                                        showSearch
                                                        key={name2}
                                                        placeholder='请选择和输入key'
                                                        style={{ minWidth: '240px' }}
                                                        getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                                                        options={[
                                                          {
                                                            label: '属性',
                                                            options: Array.isArray(labelKeys?.props) ? labelKeys?.props : [],
                                                          },
                                                          {
                                                            label: '标签',
                                                            options: Array.isArray(labelKeys?.labels) ? labelKeys?.labels : [],
                                                          },
                                                        ]}
                                                        suffixIcon={null}
                                                      ></Select>
                                                    </Form.Item>
                                                    <Form.Item
                                                      name={[name2, 'operate']}
                                                      className='w-[70px] flex-shrink-0'
                                                      rules={[{ required: true, message: '请选择运算符' }]}
                                                    >
                                                      <Select
                                                        getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                                                        suffixIcon={null}
                                                        options={baseConfig.operateList}
                                                      ></Select>
                                                    </Form.Item>
                                                    <Form.Item shouldUpdate noStyle>
                                                      {({ getFieldValue }) => {
                                                        const labelKey = getFieldValue(['alertDispatcherRuleItemList', name, name2, 'key']);
                                                        return (
                                                          <Form.Item
                                                            name={[name2, 'value']}
                                                            className='flex-1 w-full  -ml-1'
                                                            rules={[
                                                              {
                                                                validator: async (_, value) => {
                                                                  if (isRuleValueValid(value)) {
                                                                    return Promise.resolve();
                                                                  }
                                                                  return Promise.reject(new Error('请输入值'));
                                                                },
                                                              },
                                                            ]}
                                                          >
                                                            <ValueSelect labelKey={labelKey}></ValueSelect>
                                                          </Form.Item>
                                                        );
                                                      }}
                                                    </Form.Item>
                                                    {fields2.length > 1 ? (
                                                      <div
                                                        className='ml-2 flex-shrink-0'
                                                        onClick={() => {
                                                          remove2(name2);
                                                        }}
                                                      >
                                                        <div className='flex h-8 w-8 cursor-pointer items-center justify-center rounded transition hover:text-primary'>
                                                          <MinusCircleOutlined className='h-4 w-4' />
                                                        </div>
                                                      </div>
                                                    ) : null}
                                                  </Space.Compact>
                                                </div>
                                              </div>
                                            );
                                          })}

                                          <button
                                            type='button'
                                            className='ant-btn css-kstbbx ant-btn-default'
                                            onClick={() => {
                                              add2({
                                                key: '',
                                                operate: '==',
                                                value: [],
                                              });
                                            }}
                                          >
                                            <div className='flex items-center'>
                                              <PlusOutlined></PlusOutlined>
                                              添加
                                            </div>
                                          </button>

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
                                      </>
                                    );
                                  }}
                                </Form.List>
                              </div>
                            </div>
                          ))}
                          <div className='flex justify-end'>
                            <button
                              type='button'
                              className='ant-btn css-kstbbx ant-btn-default'
                              onClick={() => {
                                add([
                                  {
                                    key: '',
                                    operate: '==',
                                    value: [],
                                  },
                                ]);
                              }}
                            >
                              <div className='flex items-center'>
                                <PlusOutlined></PlusOutlined>
                                新的条件
                              </div>
                            </button>
                          </div>
                        </>
                      );
                    }}
                  </Form.List>
                )
              }
            </Form.Item>

            <div className={styles.templateRow}>
              按照模板
              <Form.Item name='templateId' rules={[{ required: true, message: '请选择通知模板' }]}>
                <Select
                  getPopupContainer={(triggerNode) => triggerNode.parentElement || document.body}
                  className={styles.select}
                  placeholder='请选择通知模板'
                >
                  {baseConfig?.templateList?.map((item) => (
                    <Select.Option key={item.value} value={item.value}>
                      {item.label}
                    </Select.Option>
                  ))}
                </Select>
              </Form.Item>
              进行通知
            </div>
          </div>
        </div>
        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>3</div>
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
                              tooltip={
                                <a target='_blank' rel='noopener noreferrer' href='https://github.com/omnitracing/omnitracing' className='text-white'>
                                  点击查看配置文档
                                </a>
                              }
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
                                    <>
                                      <Form.Item
                                        name={[name, 'groupChatList']}
                                        rules={[
                                          ({ getFieldValue }) => ({
                                            validator(_, value) {
                                              const groupChatList = getFieldValue('alertDispatcherUpgradeReqList')?.[name]?.groupChatList;
                                              if (!Array.isArray(groupChatList) || groupChatList.length === 0) {
                                                return Promise.reject(new Error('请至少配置一个群聊渠道'));
                                              }
                                              const hasEmptyWebhookOrToken = groupChatList.some((item) => !item?.webhookOrToken);
                                              if (hasEmptyWebhookOrToken) {
                                                return Promise.reject(new Error('Webhook 通知地址或 Token 不能为空'));
                                              }
                                              return Promise.resolve();
                                            },
                                          }),
                                        ]}
                                      >
                                        <GroupForm baseConfig={baseConfig} />
                                      </Form.Item>
                                    </>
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
                          add({
                            userIdList: [],
                            groupIdList: [],
                            smart: false,
                            handleTimeLimit: 30,
                            alertUpgradeType: 2,
                            groupChatList: [{ channelType: 11 }],
                            groupChannelType: 11,
                            viaPersonal: true,
                            viaGroup: false,
                          });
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

export default Drawer;
