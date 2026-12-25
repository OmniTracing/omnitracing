import { DrawerForm } from '@ant-design/pro-form';
import { Alert, Collapse, DatePicker, Form, Input, Radio, Space, Select, message } from 'antd';
import { CloseCircleOutlined, MinusCircleOutlined, PlusOutlined, PlusCircleOutlined } from '@ant-design/icons';
import React, { useEffect, useContext, FC, useState } from 'react';
import { useRequest } from 'ahooks';
import { CommonStateContext } from '@/App';
import { getLabelValue } from '@/services/common';
import { createSilenceRule, updateSilenceRule } from '@/services/alertSuppression';
import ValueSelect from '../ValueSelect';
import moment from 'moment';
import { week } from '../../config';

const { RangePicker } = DatePicker;
const { Option } = Select;

const operOptions = [
  {
    label: '匹配',
    value: 'IN',
  },
  {
    label: '不匹配',
    value: 'NOTIN',
  },
];

const MuteRuleDrawer: FC<{
  visible: boolean;
  initValue?: any;
  onOk?: () => void;
  onClose?: () => void;
}> = ({ visible, initValue, onOk, onClose }) => {
  const [form] = Form.useForm();
  const { labelKeys } = useContext(CommonStateContext);
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [isAdd, setIsAdd] = useState(true);
  console.log('labelKeys', labelKeys);

  useEffect(() => {
    if (Object.keys(initValue)?.length > 0 && visible) {
      form.setFieldsValue(initValue);
      setIsAdd(false);
    } else {
      setIsAdd(true);
      form.setFieldsValue({
        ruleName: '规则1',
        description: '',
        mode: 0,
        filters: [[{ key: undefined, oper: 'IN', val: [] }]],
        periodWindow: [{ days: [1], timePicker: [] }],
        time: [],
      });
    }
  }, [initValue, visible]);

  return (
    <DrawerForm
      title={isAdd ? '新建规则' : '编辑规则'}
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
        if (val.mode === 1) {
          form.setFieldValue('periodWindow', [{ days: [1], timePicker: [] }]);
        }
      }}
      onFinish={async (values) => {
        console.log(values);
        let param = {
          ...values,
        };
        if (param.mode === 0) {
          param.startTime = moment(param.time[0]).format('X');
          param.endTime = moment(param.time[1]).format('X');
          delete param.periodWindow;
        }
        if (param.mode === 1) {
          param.periodWindow = param.periodWindow.map((item: any) => {
            item.start = moment(item.timePicker[0]).format('HH:mm');
            item.end = moment(item.timePicker[1]).format('HH:mm');
            return item;
          });
        }
        const apiReq = isAdd ? createSilenceRule : updateSilenceRule;
        if (!isAdd) {
          param.id = initValue.id;
        }
        await apiReq({
          groupId,
          ...param,
        });
        message.success('提交成功');
        onOk?.();
        return true;
      }}
    >
      <Alert
        message={'说明提示'}
        className='mb-8'
        description={
          <div>
            <div>在系统维护等特定时间段，提前设定静默规则，减少无用通知。您可以设定单次有效或者重复生效的规则。</div>
            请注意，一条故障被静默时，仍然会在控制台展示和处理，只是不会触发通知。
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
            <Form.Item name='ruleName' label='规则名称' rules={[{ required: true, message: '请输入策略名称' }]}>
              <Input></Input>
            </Form.Item>
            <Form.Item name='description' label='规则描述'>
              <Input.TextArea></Input.TextArea>
            </Form.Item>
          </div>
        </div>

        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>2</div>
              <div className='font-bolder text-l1'>静默时间</div>
            </div>
            <div className='ml-8 text-l1 text-hint'>您指定的时间段内，故障将不会触发。</div>
          </div>

          <div className='one-test-ont flex-[2] rounded bg-fc-100 p-6 pb-2 pt-4 shadow-mf'>
            <Form.Item name='mode' style={{ marginBottom: 0 }}>
              <Radio.Group className='mb-4'>
                <Radio value={0}>单次静默</Radio>
                <Radio value={1}>周期静默</Radio>
              </Radio.Group>
            </Form.Item>
            <Form.Item shouldUpdate noStyle>
              {({ getFieldValue }) => {
                const mode = getFieldValue('mode');
                if (mode === 1) {
                  return (
                    <Form.List name='periodWindow'>
                      {(fields, { add, remove }) => {
                        return (
                          <>
                            {fields.map((field) => (
                              <Space key={field.key} align='baseline'>
                                <span>星期</span>
                                <Form.Item {...field} name={[field.name, 'days']} rules={[{ required: true, message: '请选择日期' }]}>
                                  <Select mode='multiple' allowClear style={{ width: 150 }} placeholder='选择日期'>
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
                  return (
                    <Form.Item name='time'>
                      <RangePicker
                        showTime={{
                          hideDisabledOptions: true,
                        }}
                        format='YYYY-MM-DD HH:mm'
                      />
                    </Form.Item>
                  );
                }
              }}
            </Form.Item>
          </div>
        </div>

        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>3</div>
              <div className='font-bolder text-l1'>静默条件</div>
            </div>
            <div className='ml-8 text-l1 text-hint'>
              <div>在静默时间内，符合静默条件的故障将不会触发。您至少需要添加一项静默条件。</div>
            </div>
          </div>

          <div className='one-test-ont flex-[2] rounded bg-fc-100 p-6 pb-2 pt-4 shadow-mf'>
            <Form.List name='filters'>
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
                          <Form.List name={name}>
                            {(fields2, { add: add2, remove: remove2 }) => {
                              return (
                                <>
                                  <div className='space-y-2'>
                                    {fields2.map(({ key: key2, name: name2, ...restField }) => {
                                      return (
                                        <div className='flex items-start justify-between' key={key2}>
                                          <div className='flex flex-1'>
                                            <Space.Compact className='w-full'>
                                              {name2 > 0 ? <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'>且</div> : null}
                                              <Form.Item
                                                name={[name2, 'key']}
                                                rules={[{ required: true, message: '请选择和输入key' }]}
                                                className='w-fit max-w-[320px] flex-grow-0 min-w-[230px] -mr-1'
                                              >
                                                <Select
                                                  showSearch
                                                  key={name2}
                                                  placeholder='请选择和输入key'
                                                  options={[
                                                    {
                                                      label: '属性',
                                                      options: labelKeys?.props,
                                                    },
                                                    {
                                                      label: '标签',
                                                      options: labelKeys?.labels,
                                                    },
                                                  ]}
                                                  suffixIcon={null}
                                                ></Select>
                                              </Form.Item>
                                              <Form.Item name={[name2, 'oper']} className='w-[70px] flex-shrink-0'>
                                                <Select suffixIcon={null} options={operOptions}></Select>
                                              </Form.Item>
                                              <Form.Item shouldUpdate noStyle>
                                                {({ getFieldValue }) => {
                                                  const labelKey = getFieldValue(['filters', name, name2, 'key']);
                                                  return (
                                                    <Form.Item name={[name2, 'vals']} className='flex-1 max-w-[400px] -ml-1'>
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
                                          oper: 'IN',
                                          key: '',
                                          val: [],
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
                              oper: 'IN',
                              key: '',
                              vals: [],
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
          </div>
        </div>
      </div>
    </DrawerForm>
  );
};

export default MuteRuleDrawer;
