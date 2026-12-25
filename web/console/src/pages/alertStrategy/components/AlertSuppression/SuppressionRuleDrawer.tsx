import { CommonStateContext } from '@/App';
import { createInhibit, updateInhibit } from '@/services/alertSuppression';
import { getLabelValue } from '@/services/common';
import { CloseCircleOutlined, MinusCircleOutlined, PlusOutlined, QuestionCircleOutlined } from '@ant-design/icons';
import { DrawerForm } from '@ant-design/pro-form';
import { useRequest } from 'ahooks';
import { Alert, Form, Input, Select, Space, Tooltip } from 'antd';
import React, { FC, useContext, useEffect, useMemo } from 'react';
import ValueSelect from '../ValueSelect';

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

export const Equals: FC<{
  value?: string[];
  onChange?: (value?: string[]) => void;
}> = ({ value, onChange }) => {
  const { labelKeys } = useContext(CommonStateContext);
  console.log('value', value);
  const { propsValue, labelValue } = (value || [])?.reduce(
    (pre, current) => {
      const { propsValue, labelValue } = pre;
      if (current.startsWith('labels.')) {
        labelValue.push(current);
      } else {
        propsValue.push(current);
      }
      return { propsValue, labelValue };
    },
    {
      propsValue: [] as string[],
      labelValue: [] as string[],
    },
  );

  return (
    <>
      <Space.Compact className='w-full mb-10'>
        <div className='flex items-center w-[60px] border border-solid border-fc-600 bg-fc-200/50 rounded-l border-r-0 px-3'>属性</div>
        <Select
          placeholder='请选择'
          options={labelKeys?.props}
          mode='tags'
          value={propsValue}
          onChange={(v) => {
            onChange?.(v.concat(labelValue));
          }}
        ></Select>
      </Space.Compact>

      <Space.Compact className='w-full  mb-10'>
        <div className='flex items-center w-[60px] border border-solid border-fc-600 bg-fc-200/50 rounded-l border-r-0 px-3'>标签</div>

        <Select
          value={labelValue}
          placeholder='请输入或选择标签'
          options={labelKeys?.labels}
          mode='tags'
          onChange={(v) => {
            onChange?.(v.concat(propsValue));
          }}
        ></Select>
      </Space.Compact>
    </>
  );
};

const SuppressionRuleDrawer: FC<{
  visible: boolean;
  initValue?: any;
  onOk?: () => void;
  onClose?: () => void;
}> = ({ visible, initValue, onOk, onClose }) => {
  const { labelKeys } = useContext(CommonStateContext);
  const [form] = Form.useForm();
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;

  const isAdd = !initValue;
  return (
    <DrawerForm
      title={isAdd ? '创建抑制规则' : '编辑抑制规则'}
      form={form}
      open={visible}
      width={900}
      drawerProps={{
        destroyOnClose: true,
        onClose: () => {
          onClose?.();
        },
      }}
      initialValues={
        isAdd
          ? {
              ruleName: '',
              targetFilters: [
                [
                  {
                    oper: 'IN',
                    key: undefined,
                    vals: [],
                  },
                ],
              ],
              sourceFilters: [
                [
                  {
                    oper: 'IN',
                    key: undefined,
                    vals: [],
                  },
                ],
              ],
            }
          : initValue
      }
      onFinish={async (values) => {
        console.log(values);

        if (isAdd) {
          await createInhibit({
            groupId,
            ...values,
          });
        } else {
          await updateInhibit({
            ...initValue,
            ...values,
          });
        }

        onOk?.();

        return true;
      }}
    >
      <Alert
        message={'说明提示'}
        className='mb-8'
        description={
          <div>
            <div>设定抑制规则，当一个故障发生时，避免通知另一个故障，减少通知。</div>
            <div>常见场景如：同一条告警策略存在 Critical 程度的活跃故障时，忽略 Info 和 Warning 程度的故障通知。</div>
            <div>请注意，一条故障被抑制时，仍然会在控制台展示和处理，只是不会触发通知。</div>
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
            <Form.Item name='ruleName' rules={[{ required: true, message: '请输入规则名称' }]} initialValue={'抑制规则1'} label='规则名称'>
              <Input placeholder='输入规则名称'></Input>
            </Form.Item>
            <Form.Item name='description' label='规则描述'>
              <Input.TextArea placeholder='请输入规则描述'></Input.TextArea>
            </Form.Item>
          </div>
        </div>

        <div>
          <div className='mb-4 flex-1'>
            <div className='mb-0.5 flex items-center'>
              <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white'>2</div>
              <div className='font-bolder text-l1'>抑制条件</div>
            </div>
          </div>

          <div className='one-test-ont flex-[2] rounded bg-fc-100 p-6 pb-2 pt-4 shadow-mf'>
            <div className='mb-2 '>
              当<span className='font-bolder mx-1'>新的故障</span>满足以下条件，
            </div>

            <Form.List name='targetFilters'>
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
                                                className='w-fit max-w-[320px] flex-grow-0 min-w-[160px] -mr-1'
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
                                                  const labelKey = getFieldValue(['targetFilters', name, name2, 'key']);
                                                  return (
                                                    <Form.Item name={[name2, 'vals']} className='flex-1 w-full  -ml-1'>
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
                                          vals: [],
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

            <div className='mb-2'>
              且 24 小时内有满足以下条件的
              <span className='font-bolder mx-1 inline-flex items-center'>
                活跃故障
                <Tooltip placement='topLeft' title='未被认领且未恢复的故障'>
                  <QuestionCircleOutlined className='ml-1' />
                </Tooltip>
              </span>
            </div>

            <Form.List name='sourceFilters'>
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
                                                rules={[{ required: true, message: '请选择和输入key' }]}
                                                name={[name2, 'key']}
                                                className='w-fit max-w-[320px] flex-grow-0 min-w-[160px] -mr-1'
                                              >
                                                <Select
                                                  showSearch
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
                                                  const labelKey = getFieldValue(['sourceFilters', name, name2, 'key']);
                                                  return (
                                                    <Form.Item rules={[{ required: true, message: '请选择和输入value' }]} name={[name2, 'vals']} className='flex-1 w-full  -ml-1'>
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
                                          vals: [],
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

            {/*  */}
            <div className='mb-2 flex items-center'>
              且<span className='font-bolder mx-1'>新的故障</span>与<span className='font-bolder mx-1'>活跃故障</span>存在以下相同项，
            </div>

            <Form.Item
              name='equals'
              rules={[
                {
                  required: true,
                  message: '请选择',
                },
              ]}
            >
              <Equals></Equals>
            </Form.Item>

            <div
              style={{
                marginTop: '-10px',
                color: 'rgb(255, 77, 79)',
              }}
            >
              属性和标签不可同时为空
            </div>
            <div>
              <span className='font-bolder mr-1'>新的故障</span>将被抑制。
            </div>
          </div>
        </div>
      </div>
    </DrawerForm>
  );
};

export default SuppressionRuleDrawer;
