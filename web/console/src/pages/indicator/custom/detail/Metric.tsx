import { CloseCircleOutlined, ExclamationCircleOutlined, MinusCircleOutlined, PlusOutlined } from '@ant-design/icons';
import { ModalForm, ProFormCascader, ProFormSelect, ProFormText } from '@ant-design/pro-components';
import { Button, Card, Col, Form, Input, InputNumber, message, Modal, Popconfirm, Radio, Row, Select, Space, Table } from 'antd';
import React, { useState, useMemo, useEffect, useRef } from 'react';
import {
  getLabelValueApi,
  getMetricListApi,
  deleteIndicatorMetric,
  addIndicatorMetric,
  editIndicatorMetric,
  updateCheckMetric,
} from '@/services/indicator';
import { validateArithmeticExpression } from '@/utils';
import NumberSwitch from '../create/NumberSwitch';
import { ValueSelect, DollarTriggerTextArea } from '../create/Step4';
import { METRICTYPEMAP, SOURCEMAP, getUnitValues } from '../create/config';
import { LabelSelect } from '../create/Step4';
import { getMetricPromQl } from '@/services/trace';

const { confirm } = Modal;

interface MetricProps {
  data: any;
  update: () => void;
  config: any;
}

const Metric = (props: MetricProps) => {
  const { data, update, config } = props;
  const [modalOpen, setModalOpen] = useState(false);
  const [type, setType] = useState<'add' | 'edit'>('add');
  const [curMetric, setCurMetric] = useState<any>({});
  const [open, setOpen] = useState(false);
  const [metricKeyList, setMetricKeyList] = useState([]);
  const [form] = Form.useForm();
  const sub_query_metrics = Form.useWatch('sub_query_metrics', form);
  const enhanced = Form.useWatch('enhanced', form);
  const metric_type = Form.useWatch('metric_type', form);
  const compute_type = Form.useWatch('compute_type', form);
  const data_type = Form.useWatch('data_type', form);

  const simpleMetrics = useMemo(() => {
    const metrics = data?.metrics?.filter((e) => e.metric_type === 'SIMPLE');
    return metrics;
  }, [data]);

  const calculateOptions = useMemo(() => {
    let arr: any = [];
    const metrics = data?.metrics?.filter((e) => e.metric_type === 'SIMPLE');
    arr = metrics?.map((e) => {
      return { label: e.metric_alias, value: e.metric_alias };
    });
    if (sub_query_metrics?.length) {
      for (let i = 0; i < sub_query_metrics.length; i++) {
        arr.push({ label: i + '', value: i + '' });
      }
    }
    return arr;
  }, [sub_query_metrics, data]);

  const computeTypeOptions = useMemo(() => {
    const map = {
      COUNTER: [
        {
          code: 'RATE',
          name: '求速率',
        },
        {
          code: 'INCREASE',
          name: '求增量',
        },
        {
          code: 'ORIGIN',
          name: '原始值',
        },
      ],
      GAUGE: [
        {
          code: 'ORIGIN',
          name: '原始值',
        },
      ],
      HISTOGRAM: [
        {
          code: 'QUANTILE',
          name: '求百分位',
        },
      ],
    };
    return map[data_type] || [];
  }, [data_type]);

  useEffect(() => {
    if (data) {
      getMetricListApi({
        target_id: data?.target_id,
        source: config.source,
      }).then((res) => {
        setMetricKeyList(
          res.dat?.map((e) => {
            return {
              label: e,
              value: e,
            };
          }),
        );
      });
    }
  }, [data]);

  const columns = [
    {
      title: '指标名',
      dataIndex: 'metric_alias',
      key: 'metric_alias',
      width: 150,
    },
    {
      title: '指标id',
      dataIndex: 'id',
      key: 'id',
      width: 70,
    },
    {
      title: '上报指标',
      dataIndex: 'metric_key',
      key: 'metric_key',
      width: 150,
      render: (val) => <span>{val || '-'}</span>,
    },
    {
      title: '指标类型',
      dataIndex: 'metric_type',
      key: 'metric_type',
      width: 100,
      render: (val) => <span>{METRICTYPEMAP[val]}</span>,
    },
    {
      title: '单位',
      dataIndex: 'unit',
      key: 'unit',
      width: 100,
      render: (val) => <span>{config?.map?.unitOptions[val]}</span>,
    },
    {
      title: '数据类型',
      dataIndex: 'data_type',
      key: 'data_type',
      width: 100,
      render: (val) => <span>{config?.map?.metricDataType[val] || '-'}</span>,
    },
    {
      title: '计算方式',
      dataIndex: 'compute_type',
      key: 'compute_type',
      width: 200,
      render: (_, record) => {
        if (record.metric_type === 'SIMPLE') {
          return config?.map?.metricComputeType[record.compute_type];
        } else {
          return record.composite_metric_expression;
        }
      },
    },
    {
      title: '聚合计算',
      dataIndex: 'group_type',
      key: 'group_type',
      width: 100,
      render: (val) => <span>{config?.map?.groupType[val] || '-'}</span>,
    },
    {
      title: '指标来源',
      dataIndex: 'source',
      key: 'source',
      width: 100,
      render: (val) => <span>{SOURCEMAP[val]}</span>,
    },
    {
      title: '是否展示',
      dataIndex: 'display',
      key: 'display',
      width: 100,
      render: (val) => <span>{val ? '是' : '否'}</span>,
    },
    {
      title: '操作',
      dataIndex: 'oper',
      key: 'oper',
      width: 150,
      fixed: 'right' as const,
      render: (_, record) => (
        <div>
          <Button type='link' onClick={() => editMetric(record)}>
            编辑
          </Button>
          {config.source === 'SYSTEM' && (
            <Button type='link' onClick={() => copyQl(record)}>
              复制ql
            </Button>
          )}
          <Popconfirm title='确定删除该指标？' onConfirm={() => deleteMetric?.(record)}>
            <Button type='link'>删除</Button>
          </Popconfirm>
        </div>
      ),
    },
  ];

  const copyQl = (item) => {
    getMetricPromQl({
      metric_group_id: item.metric_group_id,
      metric_id: item.id,
    }).then((res) => {
      if (res?.dat) {
        navigator.clipboard.writeText(res.dat);
        message.success('复制成功');
      } else {
        message.error('复制失败');
      }
    });
  };

  const addMetric = () => {
    setType('add');
    setModalOpen(true);
    form.resetFields();
  };

  const deleteMetric = (record) => {
    if (data?.metrics?.length === 1) {
      message.error('至少保留一个指标');
      return;
    }
    deleteIndicatorMetric(record.id).then((res) => {
      update();
    });
  };

  const editMetric = (record) => {
    setType('edit');
    setModalOpen(true);
    let params = { ...record };
    params.unit = getUnitValues(config?.option?.unitOptions, params.unit);
    if (params.sub_query_metrics?.length) {
      params.enhanced = 1;
    }
    console.log('params', params);
    form.setFieldsValue(params);
    setCurMetric(params);
  };

  const onFinish = async (values) => {
    let params = {
      ...values,
    };
    params.unit = params.unit[params.unit.length - 1];
    params.source = config.source;
    params.metric_group_id = data.metric_group_id;
    params?.sub_query_metrics?.forEach((item) => {
      const metric = simpleMetrics?.find((e) => e.metric_alias === item.metric_alias);
      if (metric.id) {
        item.metric_id = metric.id;
      }
      item?.label_filters?.forEach((filterItem) => {
        if (!Array.isArray(filterItem.values)) {
          filterItem.values = [filterItem.values];
        }
      });
    });
    console.log('params', params);
    if (type === 'add') {
      addIndicatorMetric(params).then((res) => {
        message.success('新增成功');
        update();
        setModalOpen(false);
      });
    } else {
      params.id = curMetric.id;
      const editFc = () => {
        editIndicatorMetric(params).then((res) => {
          message.success('编辑成功');
          update();
          setModalOpen(false);
        });
      };
      updateCheckMetric(params).then((res) => {
        const data = res.dat;
        if (!data.check) {
          confirm({
            title: '提示',
            icon: <ExclamationCircleOutlined />,
            content: data.msg,
            onOk() {
              editFc();
            },
            onCancel() {
              console.log('Cancel');
            },
          });
        } else {
          editFc();
        }
      });
    }
  };

  const onDataTypeChange = (value) => {
    form.setFieldValue('compute_type', '');
    if (value === 'GAUGE') {
      form.setFieldValue('compute_type', 'ORIGIN');
    }
    if (value === 'HISTOGRAM') {
      form.setFieldValue('compute_type', 'QUANTILE');
    }
  };

  useEffect(() => {
    if (enhanced) {
      const subQueryMetrics = form.getFieldValue('sub_query_metrics');
      if (!subQueryMetrics?.length) {
        form.setFieldValue('sub_query_metrics', [
          {
            metric_alias: '',
            label_filters: [],
          },
        ]);
      }
    }
  }, [enhanced]);

  return (
    <div>
      <div className='flex pb-[10px]'>
        <Button type='primary' className='mr-[10px]' onClick={addMetric}>
          新增指标
        </Button>
      </div>
      <Table rowKey='id' dataSource={data?.metrics} columns={columns} scroll={{ x: 1300 }} pagination={false}></Table>

      <ModalForm
        form={form}
        title={type === 'add' ? '新增指标' : '编辑指标'}
        initialValues={{ metric_type: 'SIMPLE', display: 1 }}
        onFinish={onFinish}
        onOpenChange={setModalOpen}
        layout='horizontal'
        labelCol={{ span: '3' }}
        open={modalOpen}
      >
        <Form.Item label='指标类型' name='metric_type'>
          <Radio.Group disabled={type === 'edit'}>
            <Radio value='SIMPLE'>简单指标</Radio>
            <Radio value='COMPLEX'>复合指标</Radio>
          </Radio.Group>
        </Form.Item>
        {metric_type === 'SIMPLE' && (
          <ProFormSelect label='指标' name='metric_key' showSearch rules={[{ required: true }]} options={metricKeyList}></ProFormSelect>
        )}
        <Form.Item
          label='指标名'
          name='metric_alias'
          rules={[
            { required: true },
            {
              validator: (_, value) => {
                if (value) {
                  const regex = /^[\u4e00-\u9fa5a-zA-Z][\u4e00-\u9fa5a-zA-Z0-9_]*$/;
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
          <Input placeholder='指标名只能包含中文、字母、数字、或者_, 不能以_或数字开头'></Input>
        </Form.Item>
        {metric_type === 'SIMPLE' ? (
          <>
            <ProFormCascader
              label='单位'
              name='unit'
              rules={[{ required: true }]}
              fieldProps={{ options: config?.option?.unitOptions, fieldNames: { label: 'name', value: 'code', children: 'units' } }}
            ></ProFormCascader>
            <ProFormSelect
              label='数据类型'
              name='data_type'
              rules={[{ required: true }]}
              options={config?.option?.metricDataType}
              onChange={onDataTypeChange}
              fieldProps={{ fieldNames: { label: 'name', value: 'code' } }}
            ></ProFormSelect>
            <ProFormSelect
              label='计算方式'
              placeholder='请选择'
              name='compute_type'
              rules={[{ required: true }]}
              options={computeTypeOptions}
              fieldProps={{ fieldNames: { label: 'name', value: 'code' } }}
            ></ProFormSelect>
            {data_type === 'HISTOGRAM' && (
              <Form.Item label='百分位' name='quantile_value' rules={[{ required: true }]}>
                <InputNumber min={1} max={99.99} precision={2} addonAfter='%' />
              </Form.Item>
            )}
            {data_type !== 'HISTOGRAM' && (
              <ProFormSelect
                label='聚合计算'
                name='group_type'
                options={config?.option?.groupType}
                fieldProps={{ fieldNames: { label: 'name', value: 'code' } }}
              ></ProFormSelect>
            )}
          </>
        ) : (
          <>
            <ProFormCascader
              label='单位'
              name='unit'
              rules={[{ required: true }]}
              fieldProps={{ options: config?.option?.unitOptions, fieldNames: { label: 'name', value: 'code', children: 'units' } }}
            ></ProFormCascader>
            <Form.Item label='增强运算' name='enhanced'>
              <NumberSwitch />
            </Form.Item>
            {Boolean(enhanced) && (
              <Form.List name='sub_query_metrics'>
                {(fields, { add, remove }) => (
                  <Row>
                    <Col span={3} />
                    <Col span={21}>
                      {fields.map(({ key, name, ...restField }) => (
                        <Card
                          key={key}
                          className='mb-[10px]'
                          title={`#${name}`}
                          extra={<CloseCircleOutlined className='iconpark-icon h-4 w-4 text-primary' onClick={() => remove(name)} />}
                        >
                          <ProFormSelect
                            name={[name, 'metric_alias']}
                            label='指标选择'
                            options={simpleMetrics}
                            fieldProps={{ fieldNames: { label: 'metric_alias', value: 'metric_alias' } }}
                          ></ProFormSelect>
                          <Form.Item label='维度过滤'>
                            <Form.List name={[name, 'label_filters']}>
                              {(fields2, { add: add2, remove: remove2 }) => (
                                <div>
                                  {fields2.map(({ key: key2, name: name2, ...restField }) => (
                                    <div className='flex' key={key2}>
                                      <Space.Compact className='w-full'>
                                        <Form.Item shouldUpdate noStyle>
                                          {({ getFieldValue }) => {
                                            const metric_alias = getFieldValue(['sub_query_metrics', name, 'metric_alias']);
                                            const item = simpleMetrics?.find((item) => item.metric_alias === metric_alias);
                                            const metricNames = item?.metric_key;
                                            return (
                                              <Form.Item name={[name2, 'label_key']} className='min-w-[160px] -mr-1'>
                                                <LabelSelect
                                                  onChange={() => {
                                                    console.log('onChange');
                                                    form.setFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'values'], []);
                                                  }}
                                                  targetId={data.target_id}
                                                  metricNames={metricNames}
                                                  labels={data.labels}
                                                />
                                              </Form.Item>
                                            );
                                          }}
                                        </Form.Item>
                                        <Form.Item name={[name2, 'op']} className='w-[100px]'>
                                          <Select options={config?.option?.labelOperator} fieldNames={{ label: 'name', value: 'code' }}></Select>
                                        </Form.Item>
                                        <Form.Item shouldUpdate noStyle>
                                          {({ getFieldValue }) => {
                                            const metric_alias = getFieldValue(['sub_query_metrics', name, 'metric_alias']);
                                            const item = simpleMetrics?.find((item) => item.metric_alias === metric_alias);
                                            const metricNames = item?.metric_key;
                                            const labelKey = getFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'label_key']);
                                            const opCode = getFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'op']);
                                            const opSelect = config?.option?.labelOperator.find((item) => item.code === opCode);
                                            const multiple = opSelect?.multiple;
                                            console.log('metricNames', metricNames, labelKey, multiple);
                                            const values = getFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'values']);
                                            if (!multiple) {
                                              if (Array.isArray(values) && values.length > 0) {
                                                form.setFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'values'], values[0]);
                                              }
                                            }
                                            let disabled = false;

                                            if (opCode === '==' || opCode === 'exists' || opCode === '!exists') {
                                              disabled = true;
                                            }

                                            let mode = '';
                                            if (multiple) {
                                              mode = 'multiple';
                                            }
                                            if (config.source === 'SYSTEM') {
                                              mode = 'tags';
                                            }

                                            return (
                                              <Form.Item name={[name2, 'values']} className='flex-1 w-full  -ml-1'>
                                                <ValueSelect
                                                  targetId={data.target_id}
                                                  labelKey={labelKey}
                                                  metricNames={metricNames}
                                                  mode={mode}
                                                  disabled={disabled}
                                                ></ValueSelect>
                                              </Form.Item>
                                            );
                                          }}
                                        </Form.Item>
                                        <div className='ml-2 flex-shrink-0'>
                                          <MinusCircleOutlined
                                            className='flex h-8 w-8 cursor-pointer items-center justify-center rounded transition hover:text-primary'
                                            onClick={() => remove2(name2)}
                                          />
                                        </div>
                                      </Space.Compact>
                                    </div>
                                  ))}
                                  <div className='flex'>
                                    <Button onClick={() => add2({ op: '=~' })} icon={<PlusOutlined />}>
                                      添加过滤条件
                                    </Button>
                                  </div>
                                </div>
                              )}
                            </Form.List>
                          </Form.Item>
                        </Card>
                      ))}
                      <Form.Item>
                        <Button className='mt-[10px]' type='dashed' onClick={() => add()} block icon={<PlusOutlined />}>
                          新增指标
                        </Button>
                      </Form.Item>
                    </Col>
                  </Row>
                )}
              </Form.List>
            )}
            <Form.Item
              label='计算公式'
              name='composite_metric_expression'
              rules={[
                { required: true },
                {
                  validator: (_, value) => {
                    if (value) {
                      const flag = validateArithmeticExpression(value);
                      if (flag) {
                        return Promise.resolve();
                      } else {
                        return Promise.reject(new Error('请输入正确的表达式'));
                      }
                    } else {
                      return Promise.resolve();
                    }
                  },
                },
              ]}
            >
              <DollarTriggerTextArea
                options={calculateOptions}
                placeholder='请输入四则计算表达式，输入$可选择指标，输入#可选择增强复合运算的条件，不支持复制粘贴'
              />
            </Form.Item>
          </>
        )}

        <Form.Item label='是否展示' name='display'>
          <NumberSwitch></NumberSwitch>
        </Form.Item>
      </ModalForm>
    </div>
  );
};

export default Metric;
