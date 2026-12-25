import React, { useState, useEffect } from 'react';
import { Form, Input, Select, Card, Button, Col, Tag, Tooltip, Space, Radio, message, Checkbox, Drawer } from 'antd';
import {
  CloseCircleOutlined,
  MinusCircleOutlined,
  PlusOutlined,
  QuestionCircleOutlined,
  PlusCircleOutlined,
  WarningOutlined,
} from '@ant-design/icons';
import { panelBaseProps } from '../../constants';
import { getEnumList, getCategoryList, getAliasList, getLabelList, getTemplateInfo, getQl, getListMetricLabel } from '@/services/warning';
import IntervalAndDuration from '@/pages/alertRules/Form/components/IntervalAndDuration';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@/utils';
import copy from 'copy-to-clipboard';
import Graph from '@/components/PromGraphCpt/Graph';
import Chart from './Chart';
import styles from './index.module.less';

interface Props {
  form: any;
}

export default function Base({ form }: Props) {
  const { t } = useTranslation('alertRules');
  const urlQuery = useQuery();
  const [categoryList, setCategoryList] = useState([]);
  const [metricData, setMetricData] = useState<any>({});
  const [enumData, setEnumData] = useState({
    timeEnum: [],
    operatorEnum: [],
    labelOperatorEnum: [],
  });
  // const [category, setCategory] = useState('');
  const [unit, setUnit] = useState('%');
  const [labelList, setLabelList] = useState([]);
  const [range, setRange] = useState({ start: 'now-1h', end: 'now' });
  const [refreshFlag, setRefreshFlag] = useState(1);
  const [promql, setPromql] = useState<any>('');
  const category = Form.useWatch(['prom_ql_builder', 'category'], form);
  const [chartOpen, setChartOpen] = useState(false);
  const [chartData, setChartData] = useState({
    data: {},
    current: 0,
  });

  const Condition = [
    {
      label: '且',
      value: 'and',
    },
  ];

  const categoryChange = (value) => {
    form.setFieldValue('prom_ql_builder', {
      category: value,
      metric_selects: [
        {
          condition: 'and',
          operator: '',
          value: '',
          main_metric: 1,
        },
      ],
      label_filters: [
        {
          key: '',
          operator: '',
          value: [],
        },
      ],
      label_groups: [],
      severity: 3,
    });
  };

  const metricChange = (_, option) => {
    setUnit(option.unit);
  };

  const copyQl = async () => {
    const { prom_ql_builder } = form.getFieldsValue();
    const ql = await getQl(prom_ql_builder);
    if (copy(ql)) {
      message.success('复制成功');
    }
  };

  const search = async () => {
    const { prom_ql_builder } = form.getFieldsValue();
    const ql = await getQl(prom_ql_builder);
    setPromql(ql);
    setRefreshFlag((val) => val + 1);
  };

  const onChartClose = () => {
    setChartOpen(false);
  };

  const queryQlChart = (name: number) => {
    const { prom_ql_builder } = form.getFieldsValue();
    const current = name;
    setChartData({
      data: prom_ql_builder,
      current,
    });
    setChartOpen(true);
  };

  useEffect(() => {
    getEnumList().then((res) => {
      setEnumData(res);
    });
    getCategoryList().then((res) => {
      setCategoryList(res);
    });
    getAliasList().then((res) => {
      setMetricData(res);
    });
  }, []);

  useEffect(() => {
    if (category) {
      getLabelList(category).then((res) => {
        res.forEach((item) => {
          item.name = `${item.name}(${item.label})`;
        });
        setLabelList(res);
      });
    }
  }, [category]);

  useEffect(() => {
    const templateId = urlQuery.get('templateId');
    if (templateId) {
      getTemplateInfo(templateId).then((res) => {
        form.setFieldValue('prom_ql_builder', res);
      });
    }
  }, [urlQuery]);

  const FilterSelect = ({ category, label, value, onChange }: any) => {
    const [options, setOptions] = useState([]);

    useEffect(() => {
      if (category && label) {
        getListMetricLabel({ category, label }).then((res) => {
          const arr = res.map((item: any) => {
            return {
              label: item,
              value: item,
            };
          });
          setOptions(arr);
        });
      }
    }, [category, label]);

    return (
      <Select
        mode='tags'
        style={{ width: '300px' }}
        value={value}
        onChange={onChange}
        dropdownMatchSelectWidth={false}
        placeholder='请选择'
        options={options}
      ></Select>
    );
  };

  return (
    <Card
      {...panelBaseProps}
      title={
        <div>
          <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white inline-block'>2</div>规则配置
        </div>
      }
    >
      <Form.Item label='监控项' className='mb-[32px]' name={['prom_ql_builder', 'category']} rules={[{ required: true }]}>
        <Select className='w-[400px]' fieldNames={{ label: 'name', value: 'category' }} options={categoryList} onChange={categoryChange} />
      </Form.Item>

      <Form.Item label='标签筛选(where)' className='mb-[32px]' required>
        <Form.List name={['prom_ql_builder', 'label_filters']}>
          {(fields, { add: add, remove: remove }) => {
            return (
              <>
                <div className='space-y-'>
                  {fields.map(({ key: key, name: name, ...restField }) => {
                    return (
                      <div className='flex flex-1' key={key}>
                        <Space.Compact className='w-full'>
                          {name > 0 ? (
                            <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'>且</div>
                          ) : null}
                          <Form.Item name={[name, 'key']} rules={[{ required: true, message: '请选择指标' }]} className='w-[300px]  -mr-[1px]'>
                            <Select
                              placeholder='请选择指标'
                              fieldNames={{ label: 'name', value: 'label' }}
                              options={labelList}
                              onChange={metricChange}
                            ></Select>
                          </Form.Item>
                          <Form.Item name={[name, 'operator']} rules={[{ required: true, message: '请选择' }]} className='w-[120px]  -mr-[1px]'>
                            <Select placeholder='请选择' fieldNames={{ label: 'name', value: 'code' }} options={enumData?.labelOperatorEnum}></Select>
                          </Form.Item>
                          <Form.Item shouldUpdate noStyle>
                            {({ getFieldValue }) => {
                              const key = getFieldValue(['prom_ql_builder', 'label_filters', name, 'key']);
                              const category = getFieldValue(['prom_ql_builder', 'category']);
                              return (
                                <Form.Item name={[name, 'value']} rules={[{ required: true, message: '请选择' }]} className='w-[300px]'>
                                  {/* <Input placeholder='请输入' /> */}
                                  <FilterSelect category={category} label={key} />
                                </Form.Item>
                              );
                            }}
                          </Form.Item>

                          {fields.length > 1 ? (
                            <div
                              className='ml- flex-shrink-0'
                              onClick={() => {
                                remove(name);
                              }}
                            >
                              <div className='flex h-8 w-8 cursor-pointer items-center justify-center rounded transition hover:text-primary'>
                                <MinusCircleOutlined className='h-4 w-4' />
                              </div>
                            </div>
                          ) : null}
                        </Space.Compact>
                      </div>
                    );
                  })}

                  <button
                    type='button'
                    className='ant-btn css-kstbbx ant-btn-default'
                    onClick={() => {
                      add({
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
                </div>
              </>
            );
          }}
        </Form.List>
      </Form.Item>
      <Form.Item label='分组维度(group by)' className='mb-[32px]' name={['prom_ql_builder', 'label_groups']} rules={[{ required: true }]}>
        <Select className='w-[600px]' mode='multiple' fieldNames={{ label: 'name', value: 'label' }} allowClear options={labelList} />
      </Form.Item>
      <Form.Item label='触发条件' className='mb-[32px]' required>
        <Form.List name={['prom_ql_builder', 'metric_selects']}>
          {(fields, { add: add, remove: remove }) => {
            return (
              <>
                <div className='space-y-'>
                  {fields.map(({ key: key, name: name, ...restField }) => {
                    return (
                      <div className='flex flex-1' key={key}>
                        <Space.Compact block className='w-full'>
                          {name > 0 ? (
                            <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'>且</div>
                          ) : null}
                          <Form.Item
                            name={[name, 'metric_alias_id']}
                            rules={[{ required: true, message: '请选择指标' }]}
                            className='w-[300px] -mr-[1px]'
                          >
                            <Select
                              placeholder='请选择指标'
                              fieldNames={{ label: 'name', value: 'id' }}
                              options={metricData?.[category] || []}
                              onChange={metricChange}
                            ></Select>
                          </Form.Item>
                          <Form.Item shouldUpdate noStyle>
                            {({ getFieldValue }) => {
                              const metric = getFieldValue(['prom_ql_builder', 'metric_selects', name, 'metric_alias_id']);
                              const show_time_range = metricData?.[category]?.find((item) => item.id === metric)?.show_time_range;
                              if (show_time_range) {
                                return (
                                  <>
                                    <Form.Item
                                      name={[name, 'time_range']}
                                      rules={[{ required: true, message: '请输入时间' }]}
                                      className='w-[120px] -mr-[1px]'
                                    >
                                      <Input placeholder='请输入时间' />
                                    </Form.Item>
                                    <Form.Item
                                      name={[name, 'time_range_unit']}
                                      rules={[{ required: true, message: '请选择时间单位' }]}
                                      className='w-[200px] flex-shrink-0'
                                    >
                                      <Select
                                        placeholder='请选择时间单位'
                                        fieldNames={{ label: 'name', value: 'code' }}
                                        options={enumData?.timeEnum}
                                      ></Select>
                                    </Form.Item>
                                    <span className={styles.innerSpan}>内</span>
                                  </>
                                );
                              } else {
                                return null;
                              }
                            }}
                          </Form.Item>
                          <Form.Item shouldUpdate noStyle>
                            {({ getFieldValue }) => {
                              const metric = getFieldValue(['prom_ql_builder', 'metric_selects', name, 'metric_alias_id']);
                              const operator_enum = metricData?.[category]?.find((item) => item.id === metric)?.operator_enum;
                              console.log('operator_enum', operator_enum);
                              return (
                                <Form.Item
                                  name={[name, 'operator']}
                                  rules={[{ required: true, message: '请选择条件' }]}
                                  className='w-[200px] -mr-[1px]'
                                >
                                  <Select placeholder='请选择条件' fieldNames={{ label: 'name', value: 'code' }} options={operator_enum}></Select>
                                </Form.Item>
                              );
                            }}
                          </Form.Item>
                          <Form.Item shouldUpdate noStyle>
                            {({ getFieldValue }) => {
                              const metric = getFieldValue(['prom_ql_builder', 'metric_selects', name, 'metric_alias_id']);
                              const operator = getFieldValue(['prom_ql_builder', 'metric_selects', name, 'operator']);
                              const operator_enum = metricData?.[category]?.find((item) => item.id === metric)?.operator_enum;
                              const unit = operator_enum?.find((item) => item.code === operator)?.unit;
                              console.log('unit', unit);
                              return (
                                <Form.Item name={[name, 'value']} rules={[{ required: true, message: '请输入阈值' }]} className='w-[200px]'>
                                  <Input addonAfter={unit ? unit : null} placeholder='请输入阈值' />
                                </Form.Item>
                              );
                            }}
                          </Form.Item>
                          <Form.Item
                            className='ml-4'
                            name={[name, 'main_metric']}
                            valuePropName='checked'
                            getValueFromEvent={(e) => (e.target.checked ? 1 : 0)}
                          >
                            <Radio
                              onChange={() => {
                                const metric = form.getFieldValue(['prom_ql_builder', 'metric_selects']);
                                metric.forEach((e, index) => {
                                  if (index === name) {
                                    e.main_metric = 1;
                                  } else {
                                    e.main_metric = 0;
                                  }
                                });
                                form.setFieldValue(['prom_ql_builder', 'metric_selects'], metric);
                              }}
                            >
                              <Tooltip title='故障触发值、时序图为该指标数据' overlayStyle={{ maxWidth: 300 }}>
                                <div>
                                  主条件
                                  <QuestionCircleOutlined className='ml-[4px]' style={{ color: 'rgba(0,0,0,0.45)' }} />
                                </div>
                              </Tooltip>
                            </Radio>
                          </Form.Item>
                          {fields.length > 1 ? (
                            <div
                              className='ml- flex-shrink-0'
                              onClick={() => {
                                remove(name);
                              }}
                            >
                              <div className='flex h-8 w-8 cursor-pointer items-center justify-center rounded transition hover:text-primary'>
                                <MinusCircleOutlined className='h-4 w-4' />
                              </div>
                            </div>
                          ) : null}
                          <Button className='ml-4' type='primary' onClick={() => queryQlChart(name)}>
                            查询
                          </Button>
                        </Space.Compact>
                      </div>
                    );
                  })}

                  <button
                    type='button'
                    className='ant-btn css-kstbbx ant-btn-default'
                    onClick={() => {
                      add({
                        condition: 'and',
                        operate: '',
                        value: [],
                      });
                    }}
                  >
                    <div className='flex items-center'>
                      <PlusOutlined></PlusOutlined>
                      添加
                    </div>
                  </button>
                </div>
              </>
            );
          }}
        </Form.List>
      </Form.Item>
      <Form.Item
        label='触发告警'
        className='mb-[32px]'
        name={['prom_ql_builder', 'severity']}
        rules={[{ required: true, message: '请选择触发告警类型' }]}
      >
        <Radio.Group>
          <Radio value={1}>
            <div className={`${styles.severity} ${styles.error}`}>
              <WarningOutlined className='mr-[4px]' />
              P0级别
            </div>
          </Radio>
          <Radio value={2}>
            <div className={`${styles.severity} ${styles.warning}`}>
              <WarningOutlined className='mr-[4px]' />
              P1级别
            </div>
          </Radio>
          <Radio value={3}>
            <div className={`${styles.severity} ${styles.info}`}>
              <WarningOutlined className='mr-[4px]' />
              P2级别
            </div>
          </Radio>
        </Radio.Group>
      </Form.Item>
      <IntervalAndDuration
        intervalTip={(num) => {
          return t('datasource:es.alert.prom_eval_interval_tip', { num });
        }}
        durationTip={(num) => {
          return t('datasource:es.alert.prom_for_duration_tip', { num });
        }}
      />
      <div className='flex justify-center'>
        <div className='p-[10px]'>
          <Button type='primary' className='mr-[20px]' onClick={copyQl}>
            复制QL
          </Button>
        </div>
      </div>
      <Chart open={chartOpen} onClose={onChartClose} source={chartData} />
    </Card>
  );
}
