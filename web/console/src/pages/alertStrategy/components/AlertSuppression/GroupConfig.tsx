import { CommonStateContext } from '@/App';
import { getGroupRule, updateGroupRule } from '@/services/alertSuppression';
import { ExclamationCircleFilled, MinusCircleOutlined, PlusOutlined, QuestionCircleOutlined } from '@ant-design/icons';
import { useRequest } from 'ahooks';
import { Button, Card, Form, Input, Radio, Select, Space, Switch, Tag, Tooltip } from 'antd';
import React, { FC, useContext } from 'react';

const EditGroupForm: FC<{
  onCancel?: () => void;
  submitSuccess?: () => void;
  initValue: any;
  groupId: number;
}> = ({ onCancel, submitSuccess, groupId, initValue }) => {
  const [iChecked, setIChecked] = React.useState(initValue?.stormThreshold > 0);
  const [windowIChecked, setWindowIChecked] = React.useState(initValue?.timeWindow > 0);
  const [form] = Form.useForm();
  const { labelKeys } = useContext(CommonStateContext);

  return (
    <Form
      form={form}
      initialValues={
        initValue || {
          mode: 'n',
          equals: [[]],
        }
      }
      onFinish={async (values) => {
        await updateGroupRule({
          groupId,
          ...values,
        });
        submitSuccess?.();
      }}
    >
      <Form.Item name='mode' noStyle>
        <Radio.Group className='mb-4'>
          <Radio disabled value={'not——use'}>
            智能聚合
          </Radio>
          <Radio value={'r'}>规则聚合</Radio>
          <Radio value={'n'}>不聚合</Radio>
        </Radio.Group>
      </Form.Item>

      <Form.Item dependencies={['mode']} noStyle>
        {({ getFieldValue }) => {
          const mode = getFieldValue('mode');

          return (
            <div className='mb-2 flex items-center rounded bg-fc-200 p-4'>
              <ExclamationCircleFilled className='iconpark-icon mr-1 h-4 w-4 text-primary' />
              <span className='font-bolder mr-2'>模式说明</span>
              {mode === 'r' ? '当告警的部分属性或标签与某个未关闭故障完全相同时，将告警合入故障。' : '不进行聚合，每一个告警都会生成一个新故障。'}
            </div>
          );
        }}
      </Form.Item>

      <Form.Item dependencies={['mode']} noStyle>
        {({ getFieldValue }) => {
          const mode = getFieldValue('mode');
          const stormThreshold = getFieldValue('stormThreshold');
          const timeWindow = getFieldValue('timeWindow');

          if (mode === 'n') {
            return null;
          }

          return (
            <>
              <div className='rounded bg-fc-200 p-4'>
                <div className='font-bolder'>聚合维度</div>
                <div className='mt-1 text-hint'>支持设置多组条件，任一组条件匹配，即认为告警与故障相似；</div>
                <div className='mb-2 text-hint'>每一组条件内，支持选择多个属性和标签，仅当所有属性和标签完全相同时，该组条件匹配。</div>

                <Form.List name='equals'>
                  {(fields, { add, remove }) => {
                    return (
                      <div>
                        <div className='space-y-2'>
                          {fields.map(({ key, name, ...restField }) => (
                            <div className='flex' key={key}>
                              {name > 0 ? <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'>或</div> : null}
                              <Form.Item name={[name]} className='w-full' rules={[{ required: true, message: '请选择属性或标签' }]}>
                                <Select
                                  showSearch
                                  placeholder='请选择和输入key'
                                  mode='multiple'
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
                              {fields.length > 1 ? (
                                <div
                                  className='ml-2 flex-shrink-0'
                                  onClick={() => {
                                    remove(name);
                                  }}
                                >
                                  <div className='flex h-8 w-8 cursor-pointer items-center justify-center rounded transition hover:text-primary'>
                                    <MinusCircleOutlined className='h-4 w-4' />
                                  </div>
                                </div>
                              ) : null}
                            </div>
                          ))}

                          <div
                            onClick={() => {
                              add();
                            }}
                            className='mt-2 flex w-full cursor-pointer justify-center rounded border border-dashed border-fc-300 px-2 py-1 text-hint transition hover:border-primary'
                          >
                            新增
                          </div>
                        </div>
                      </div>
                    );
                  }}
                </Form.List>
              </div>

              <div className='mt-2 rounded bg-fc-200 p-4'>
                <div className='flex items-center'>
                  <div className='font-bolder mr-2'>聚合窗口</div>
                  <Switch
                    size='small'
                    checked={timeWindow > 0 || windowIChecked}
                    onChange={(checked) => {
                      setWindowIChecked(checked);
                      // change的时候 zhi0
                      form.setFieldsValue({
                        timeWindow: 0,
                      });
                    }}
                  ></Switch>
                </div>

                {timeWindow > 0 || windowIChecked ? (
                  <div className='mt-2 flex items-center'>
                    聚合
                    <Form.Item name='timeWindow' noStyle>
                      <Input className='mx-2 w-14' size='small' type='number'></Input>
                    </Form.Item>
                    分钟
                    <Tooltip title='注意：窗口将跟随新事件合入滑动延长，最多不超过 24 小时'>
                      <QuestionCircleOutlined />
                    </Tooltip>
                    内发生的告警。超出时间范围后告警将被聚合到新的故障。
                  </div>
                ) : (
                  <div className='mt-2'>未开启，将持续合入新告警，直到故障被关闭</div>
                )}

                <div className='mt-4 flex items-center'>
                  <div className='font-bolder mr-2'>风暴预警</div>
                  <Switch
                    size='small'
                    checked={stormThreshold > 0 || iChecked}
                    onChange={(checked) => {
                      setIChecked(checked);

                      // change的时候 zhi0
                      form.setFieldsValue({
                        stormThreshold: 0,
                      });
                    }}
                  ></Switch>
                </div>

                {stormThreshold > 0 || iChecked ? (
                  <div className='flex items-center'>
                    聚合告警达到
                    <Form.Item noStyle name='stormThreshold'>
                      <Input size='small' className='mx-2 w-14' type='number'></Input>
                    </Form.Item>
                    条时，再次提醒我。
                  </div>
                ) : (
                  <div className='mt-2'>未开启，不进行风暴预警</div>
                )}
              </div>
            </>
          );
        }}
      </Form.Item>

      <div className='mt-4 flex space-x-2'>
        <Button type='primary' htmlType='submit'>
          保存
        </Button>
        {/* <Button>预览</Button> */}
        <Button
          onClick={() => {
            onCancel?.();
          }}
        >
          取消
        </Button>
      </div>
    </Form>
  );
};

// 告警聚合组件
const GroupConfig: FC = () => {
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [isEdit, setIsEdit] = React.useState(false);
  const { data, run } = useRequest(() => getGroupRule(groupId));
  const { labelKeyMap } = useContext(CommonStateContext);

  console.log('labelKeyMap', labelKeyMap);

  return (
    <div>
      <Card>
        {isEdit ? (
          <EditGroupForm
            groupId={groupId}
            initValue={data}
            submitSuccess={() => {
              setIsEdit(false);
              run();
            }}
            onCancel={() => {
              setIsEdit(false);
            }}
          ></EditGroupForm>
        ) : (
          <div>
            <Space>
              <div className='font-bolder mr-2 rounded bg-fc-200 px-1'> {data?.mode === 'r' ? '规则聚合' : '不聚合'}</div>
              <div>{data?.mode === 'r' ? '当告警的部分属性或标签与某个未关闭故障完全相同时，将告警合入故障。' : '不进行聚合，每一个告警都会生成一个新故障。'}</div>

              <Button
                type='primary'
                size='small'
                onClick={() => {
                  setIsEdit(!isEdit);
                }}
              >
                编辑
              </Button>
            </Space>
            {data?.mode === 'r' ? (
              <div className='mt-4 rounded bg-fc-200 p-4'>
                <div className='font-bolder'>聚合维度</div>
                <div>
                  {data?.equals?.map((equal, index) => {
                    return (
                      <div className='mt-1 flex flex-wrap items-center' key={index}>
                        {index > 0 ? <div className='mb-1 mr-1 flex h-[22px] w-[22px] items-center justify-center rounded bg-fc-200 text-primary'>或</div> : null}

                        {equal.map((e) => (
                          <div className='flex items-center' key={e}>
                            <div className='mb-1 mr-1 rounded bg-fc-200 px-2 py-0.5'>{labelKeyMap?.[e] || e}</div>
                          </div>
                        ))}
                      </div>
                    );
                  })}
                </div>
                <div className='mt-4 flex items-center'>
                  <span className='font-bolder mr-2'>聚合窗口</span>
                </div>
                <div className='mt-2'>
                  {data.timeWindow > 0 ? (
                    <div className='mt-2 flex items-center'>
                      聚合
                      <div className='mx-1 rounded bg-fc-200 px-2'>{data.timeWindow}</div>
                      分钟内发生的告警。超出时间范围后告警将被聚合到新的故障。
                    </div>
                  ) : (
                    '未开启，将持续合入新告警，直到故障被关闭'
                  )}
                </div>
                <div className='mt-4 flex items-center'>
                  <span className='font-bolder mr-2'>风暴预警</span>
                </div>
                <div className='mt-2'>
                  {data.stormThreshold > 0 ? (
                    <div className='mt-2 flex items-center'>
                      聚合告警达到
                      <div className='mx-1 rounded bg-fc-200 px-2'>{data.stormThreshold}</div>
                      条时，再次提醒我。
                    </div>
                  ) : (
                    '未开启，不进行风暴预警'
                  )}
                </div>
              </div>
            ) : null}
          </div>
        )}
      </Card>
    </div>
  );
};

export default GroupConfig;
