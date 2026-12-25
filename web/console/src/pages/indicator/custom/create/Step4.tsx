import { CloseCircleOutlined, MinusCircleOutlined, PlusOutlined } from '@ant-design/icons';
import { ModalForm, ProFormCascader, ProFormSelect, ProFormSwitch, ProFormText } from '@ant-design/pro-components';
import { Button, Card, Col, Form, Input, List, message, Popover, Row, Select, Space, Table } from 'antd';
import React, { useState, forwardRef, useImperativeHandle, useMemo, useEffect, useRef } from 'react';
import { getLabelListApi, getLabelValueApi } from '@/services/indicator';
import { validateArithmeticExpression } from '@/utils';
import NumberSwitch from './NumberSwitch';
import { getUnitValues } from './config';

const { TextArea } = Input;

interface Step4Props {
  current: number;
  config: any;
  formData: any;
}

export const LabelSelect = ({ value, onChange, metricNames, targetId, labels, multiple = false }: any) => {
  const [options, setOptions] = useState<any>([]);

  useEffect(() => {
    if (metricNames) {
      const params = {
        target_id: targetId,
        metric_keys: metricNames,
      };
      getLabelListApi(params).then((res) => {
        console.log('res', res);
        const arr = labels?.filter((e) => res?.dat?.includes(e.label_key));
        setOptions(arr);
      });
    }
  }, [metricNames]);

  return (
    <Select
      value={value}
      onChange={onChange}
      options={options}
      fieldNames={{ label: 'label_alias', value: 'label_key' }}
      placeholder='请选择'
    ></Select>
  );
};

export const ValueSelect = ({ value, onChange, labelKey, metricNames, targetId, multiple = false, disabled = false, ...rest }: any) => {
  const [options, setOptions] = useState<any>([]);

  const selectProps = useMemo(() => {
    let obj: any = {};
    if (multiple) {
      obj.mode = 'multiple';
    }
    obj = { ...obj, ...rest };
    return obj;
  }, [multiple]);

  useEffect(() => {
    if (labelKey) {
      getLabelValueApi({ target_id: targetId, metric_keys: [metricNames], labels: [labelKey] }).then((res) => {
        console.log(res);
        let arr = [];
        for (const key in res?.dat) {
          arr = res?.dat[key];
        }
        setOptions(arr.map((e) => ({ label: e, value: e })));
      });
    }
  }, [labelKey]);

  return (
    <Select
      className='value-select'
      value={value}
      onChange={onChange}
      options={options}
      disabled={disabled}
      placeholder='请选择'
      {...selectProps}
    ></Select>
  );
};

/**
 * 带有 '$' 符号触发下拉框的 TextArea 组件
 */
export const DollarTriggerTextArea = (props) => {
  const { value, onChange, options, ...rest } = props;
  const [textValue, setTextValue] = useState(value);
  const [showDropdown, setShowDropdown] = useState(false);
  const [filterText, setFilterText] = useState(''); // 用于过滤选项
  const textAreaRef = useRef<any>(null);
  const containerRef = useRef<any>(null);

  useEffect(() => {
    setTextValue(value);
  }, [value]);

  // 过滤下拉选项
  const filteredOptions = useMemo(() => {
    if (!filterText) return options;
    return options.filter((option) => option.label.includes(filterText) || option.value.includes(filterText));
  }, [filterText, options]);

  // 处理输入变化
  const handleChange = (e) => {
    const newValue = e.target.value;
    setTextValue(newValue);
    onChange(newValue);

    const target = e.target;
    const cursorPosition = target.selectionStart;

    // 检查是否在 '$' 模式下
    if (showDropdown) {
      // 找到最近的 '$' 符号
      const lastDollarIndex = newValue.lastIndexOf('$', cursorPosition - 1);

      if (lastDollarIndex !== -1 && lastDollarIndex < cursorPosition) {
        // 更新过滤文本 (从 '$' 符号后开始到光标前)
        const currentFilterText = newValue.substring(lastDollarIndex + 1, cursorPosition);
        setFilterText(currentFilterText);
        setShowDropdown(true);
      } else {
        // 如果 '$' 符号被删除或光标移动到其他位置
        setShowDropdown(false);
        setFilterText('');
      }
    } else {
      // 检查是否输入了 '$' 符号并开启模式
      if (newValue.endsWith('$')) {
        setShowDropdown(true);
        setFilterText('');
      }
    }
  };

  // 处理选项选择
  const handleSelect = (option) => {
    console.log('option', option);

    const newValue = value + option.value; // 插入格式化的值

    setTextValue(newValue);
    onChange(newValue);

    // 2. 隐藏下拉框并清除过滤文本
    setShowDropdown(false);
    setFilterText('');

    // AntD TextArea需要通过 ref.current.resizableTextArea.textArea 才能访问原生DOM
    setTimeout(() => {
      textAreaRef.current.focus();
    }, 0);
  };

  // 处理失焦，隐藏下拉框
  const handleBlur = (e) => {
    // 使用 setTimeout 确保点击下拉选项的操作可以先完成
    setTimeout(() => {
      // 只有当点击目标不在下拉框内时才隐藏
      if (containerRef.current && !containerRef.current.contains(document.activeElement)) {
        setShowDropdown(false);
        setFilterText('');
      }
    }, 500);
  };

  // 简单的下拉框样式（紧贴 TextArea 底部）
  const dropdownStyle: any = {
    position: 'absolute',
    top: '106%', // 位于父元素底部
    left: 0,
    zIndex: 10,
    width: '100%',
    maxHeight: '200px',
    overflow: 'auto',
    backgroundColor: '#fff',
    border: '1px solid #d9d9d9',
    boxShadow: '0 2px 8px rgba(0, 0, 0, 0.15)',
    borderRadius: '4px',
  };

  return (
    <div style={{ position: 'relative' }} ref={containerRef}>
      <TextArea
        ref={textAreaRef}
        value={textValue}
        onChange={handleChange}
        onBlur={handleBlur}
        placeholder='输入 $ 符号触发下拉框...'
        autoSize={{ minRows: 3, maxRows: 6 }}
        {...rest}
      />

      {showDropdown && filteredOptions.length > 0 && (
        <div style={dropdownStyle}>
          <List
            size='small'
            dataSource={filteredOptions}
            renderItem={(item: any) => (
              <List.Item
                key={item.code}
                onClick={() => handleSelect(item)}
                style={{ cursor: 'pointer', padding: '4px 12px' }}
                // 增加 hover 效果
                className='dropdown-item'
              >
                {item.label}
              </List.Item>
            )}
          />
        </div>
      )}

      {/* 用于调试的显示 */}
      {/* <div style={{marginTop: '10px'}}>
          当前过滤: <strong>{filterText}</strong> | 
          显示下拉: <strong>{showDropdown ? '是' : '否'}</strong>
      </div> */}
    </div>
  );
};

const Step4 = forwardRef((props: Step4Props, ref) => {
  const { current, config, formData } = props;
  const [modalOpen, setModalOpen] = useState(false);
  const [type, setType] = useState<'add' | 'edit'>('add');
  const [metricList, setMetricList] = useState<any>([]);
  const [curMetric, setCurMetric] = useState<any>({});
  const [open, setOpen] = useState(false);
  const [form] = Form.useForm();
  const sub_query_metrics = Form.useWatch('sub_query_metrics', form);
  const enhanced = Form.useWatch('enhanced', form);
  const editIndex = useRef(0);
  const [labelOptions, setLabelOptions] = useState<any>([]);

  useImperativeHandle(ref, () => ({
    next: () => {
      return metricList;
    },
  }));

  const calculateOptions = useMemo(() => {
    let arr: any = [];
    arr = formData?.simpleMetrics?.map((e) => {
      return { label: e.metric_alias, value: e.metric_alias };
    });
    if (sub_query_metrics?.length) {
      for (let i = 0; i < sub_query_metrics.length; i++) {
        arr.push({ label: i + '', value: i + '' });
      }
    }
    return arr;
  }, [sub_query_metrics, formData]);

  const columns = [
    {
      title: '指标名',
      dataIndex: 'metric_alias',
      key: 'metric_alias',
    },
    {
      title: '单位',
      dataIndex: 'unit',
      key: 'unit',
      render: (val) => <span>{config?.map?.unitOptions[val]}</span>,
    },
    {
      title: '计算方式',
      dataIndex: 'compute_type',
      key: 'compute_type',
      render: (_, record) => {
        if (record.metric_type === 'SIMPLE') {
          return record.compute_type;
        } else {
          return record.composite_metric_expression;
        }
      },
    },
    {
      title: '指标来源',
      dataIndex: 'source',
      key: 'source',
    },
    {
      title: '是否展示',
      dataIndex: 'display',
      key: 'display',
      render: (val) => <span>{val ? '是' : '否'}</span>,
    },
    {
      title: '操作',
      dataIndex: 'oper',
      key: 'oper',
      width: 220,
      render: (_, record, index) => (
        <div>
          <Button type='link' onClick={() => editMetric(record, index)}>
            编辑
          </Button>
          <Button type='link' onClick={() => deleteMetric(record)}>
            删除
          </Button>
        </div>
      ),
    },
  ];

  const addMetric = () => {
    setType('add');
    setModalOpen(true);
    form.resetFields();
  };

  const deleteMetric = (record) => {
    setMetricList((val) => val.filter((item) => item.metric_alias !== record.metric_alias));
  };

  const editMetric = (record, index) => {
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
    editIndex.current = index;
  };

  const onFinish = async (values) => {
    let params = {
      ...values,
    };
    params.unit = params.unit[params.unit.length - 1];
    params.source = config?.source;
    params.metric_type = 'COMPLEX';
    console.log('params', params);
    const arr = formData.simpleMetrics?.concat(metricList);
    console.log('arr', formData.simpleMetrics);
    const exists = arr.some((item) => item.metric_alias === params.metric_alias);
    if (exists) {
      if (type === 'add') {
        message.error('指标别名已存在，请重新输入');
        return false;
      }
      if (type === 'edit') {
        if (curMetric.metric_alias !== params.metric_alias) {
          message.error('指标别名已存在，请重新输入');
          return false;
        }
      }
    }
    if (type === 'add') {
      setMetricList((val) => [...val, params]);
    } else {
      setMetricList((val) => val.map((item, index) => (index === editIndex.current ? params : item)));
    }
    return true;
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
    <div style={{ display: current === 3 ? 'block' : 'none' }}>
      <div className='flex pb-[10px]'>
        <Button type='primary' className='mr-[10px]' onClick={addMetric}>
          新增复合指标
        </Button>
      </div>
      <Table dataSource={metricList} columns={columns} pagination={false}></Table>
      <ModalForm
        form={form}
        title='新增指标'
        initialValues={{ display: 1 }}
        onFinish={onFinish}
        onOpenChange={setModalOpen}
        layout='horizontal'
        labelCol={{ span: '3' }}
        open={modalOpen}
      >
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
                      title={`#${name}`}
                      className='mb-[10px]'
                      extra={<CloseCircleOutlined className='iconpark-icon h-4 w-4 text-primary' onClick={() => remove(name)} />}
                    >
                      <ProFormSelect
                        name={[name, 'metric_alias']}
                        label='指标选择'
                        options={formData.simpleMetrics}
                        fieldProps={{ fieldNames: { label: 'metric_alias', value: 'metric_alias' } }}
                      ></ProFormSelect>
                      <Form.Item label='维度过滤'>
                        <Form.List name={[name, 'label_filters']}>
                          {(fields2, { add: add2, remove: remove2 }) => (
                            <div>
                              {fields2.map(({ key: key2, name: name2, ...restField }) => (
                                <div className='flex'>
                                  <Space.Compact className='w-full'>
                                    <Form.Item shouldUpdate noStyle>
                                      {({ getFieldValue }) => {
                                        const metric_alias = getFieldValue(['sub_query_metrics', name, 'metric_alias']);
                                        const item = formData.simpleMetrics?.find((item) => item.metric_alias === metric_alias);
                                        const metricNames = item?.metric_key;
                                        return (
                                          <Form.Item name={[name2, 'label_key']} className='min-w-[160px] -mr-1'>
                                            <LabelSelect
                                              onChange={() => {
                                                console.log('onChange');
                                                form.setFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'values'], []);
                                              }}
                                              targetId={formData.target_id}
                                              metricNames={metricNames}
                                              labels={formData.labels}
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
                                        const item = formData.simpleMetrics?.find((item) => item.metric_alias === metric_alias);
                                        const metricNames = item?.metric_key;
                                        const labelKey = getFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'label_key']);
                                        const opCode = getFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'op']);
                                        const opSelect = config?.option?.labelOperator.find((item) => item.code === opCode);
                                        const multiple = opSelect?.multiple;
                                        const values = getFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'values']);

                                        let disabled = false;

                                        if (opCode === '==' || opCode === 'exists' || opCode === '!exists') {
                                          disabled = true;
                                        }

                                        if (!multiple) {
                                          if (Array.isArray(values) && values.length > 0) {
                                            form.setFieldValue(['sub_query_metrics', name, 'label_filters', name2, 'values'], values[0]);
                                          }
                                        }
                                        console.log('metricNames', metricNames, labelKey);
                                        let mode = '';
                                        if (multiple) {
                                          mode = 'multiple';
                                        }
                                        if (config.source === 'SYSTEM') {
                                          mode = 'tags';
                                        }
                                        return (
                                          <Form.Item name={[name2, 'values']} className='flex-1 w-full -ml-1'>
                                            <ValueSelect
                                              targetId={formData.target_id}
                                              labelKey={labelKey}
                                              metricNames={metricNames}
                                              disabled={disabled}
                                              mode={mode}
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
                    <Button className='mt-[14px]' type='dashed' onClick={() => add()} block icon={<PlusOutlined />}>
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
        <Form.Item label='是否展示' name='display'>
          <NumberSwitch></NumberSwitch>
        </Form.Item>
      </ModalForm>
    </div>
  );
});

export default Step4;
