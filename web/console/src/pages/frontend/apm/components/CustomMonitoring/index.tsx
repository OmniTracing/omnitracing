import React, { useEffect, useState, useMemo } from 'react';
import { Row, Col, Select, Popover, Checkbox, Divider, Form, Result, Tag, DatePicker } from 'antd';
import { RightOutlined, LeftOutlined } from '@ant-design/icons';
import Item from './Item';
import styles from './index.module.less';
import { getIndicatorList, getIndicatorConfig, getLabelValueApi } from '@/services/indicator';
import LabelItem from './LabelItem';
import TimeSelect from './TimeSelect';
import './index.less';
import { getTimeRange } from '@/utils';
interface ChartProps {
  filter: any;
  active?: boolean;
}

const contrastOptions = [
  {
    label: '时间对比',
    value: 1,
  },
  {
    label: '不对比',
    value: 0,
  },
];

function index(props: ChartProps) {
  const { filter, active } = props;
  const [data, setData] = useState([]);
  const [metricList, setMetricList] = useState([]);
  const [metricId, setMetricId] = useState(null);
  const [curMetric, setCurMetric] = useState<any>({});
  const [config, setConfig] = useState<any>({});
  const [labelValueMap, setLabelValueMap] = useState<any>({});
  const [search, setSearch] = useState<any>({
    left: {},
    timeSelect: {
      checked: [],
    },
    groupBy: [],
  });
  const [refreshKey, setRefreshKey] = useState(1);
  const [isContrast, setIsContrast] = useState(0);
  const [groupByOptions, setGroupByOptions] = useState([]);
  const [form] = Form.useForm();
  const [leftCollapsed, setLeftCollapsed] = useState(true);

  useEffect(() => {
    if (filter.fe_service_name) {
      getIndicatorList({
        targetId: filter.fe_service_name || '',
        source: 'CUSTOM',
        pageNo: 1,
        pageSize: 100,
      }).then((data) => {
        const list = data?.dat?.list || [];
        setMetricList(list);
        setMetricId(list[0]?.metric_group_id);
      });
      getIndicatorConfig().then((res) => {
        let map = {};
        for (const key in res.dat) {
          map[key] = {};
          if (key === 'unitOptions') {
            console.log('unitOptions', res.dat[key]);
            res.dat[key].forEach((item) => {
              item.units.forEach((e) => {
                map[key][e.code] = e.name;
              });
            });
          } else {
            res.dat[key].forEach((e) => {
              map[key][e.code] = e.name;
            });
          }
        }
        setConfig({
          option: res.dat,
          map,
        });
      });
    }
  }, [filter.fe_service_name]);

  useEffect(() => {
    if (metricId) {
      const metric: any = metricList.find((e: any) => e.metric_group_id === metricId) || {};
      setCurMetric(metric);
      // 设置表单初始值
      const labels = metric.labels;
      setGroupByOptions(
        labels.map((e) => {
          return {
            label: e.label_alias,
            value: e.label_key,
          };
        }),
      );
      labels.forEach((e) => {
        e.op = '=~';
      });
      form.setFieldsValue({
        labels: metric.labels,
      });
      setSearch({
        ...search,
        left: {},
        groupBy: [],
      });
    } else {
      setCurMetric({});
    }
  }, [metricId]);

  useEffect(() => {
    if (curMetric.metrics) {
      const metric_keys = curMetric?.metrics?.map((e) => e.metric_key).filter((e) => e);
      const labelKey = curMetric?.labels?.map((e) => e.label_key);
      const [start, end] = getTimeRange(filter.range);
      getLabelValueApi({
        target_id: filter.fe_service_name,
        metric_keys: metric_keys,
        labels: labelKey,
        start_time: start,
        end_time: end,
        namespace: filter.namespace,
      }).then((res) => {
        let obj = {};
        for (const key in res?.dat) {
          obj[key] = res?.dat[key].map((e) => ({ label: e, value: e }));
        }
        setLabelValueMap(obj);
      });
    }
  }, [curMetric, filter.range, filter.namespace]);

  const chartData = useMemo(() => {
    const arr = curMetric?.metrics?.filter((item) => item.display === 1) || [];
    return arr;
  }, [curMetric]);

  const onFormValuesChange = (changedValues, allValues) => {
    setSearch((val) => {
      return {
        ...val,
        left: allValues,
      };
    });
  };

  const contrastChange = (value) => {
    if (value === 0) {
      setSearch({
        ...search,
        timeSelect: {
          checked: [],
        },
      });
    } else {
      setSearch({
        ...search,
        timeSelect: {
          checked: ['day'],
        },
        groupBy: [],
      });
    }
    setIsContrast(value);
  };

  return (
    <div>
      <div className={styles.header}>
        <div className={styles.left}>
          <span className={styles.label}>指标组:</span>
          <Select
            className='w-[240px]'
            value={metricId}
            options={metricList}
            fieldNames={{ label: 'metric_group_alias', value: 'metric_group_id' }}
            onChange={setMetricId}
          ></Select>
        </div>

        <div className={styles.right}>
          <div>
            <span className={styles.label}>维度对比:</span>
            <Select
              className='mr-[10px] min-w-[120px]'
              options={groupByOptions}
              value={search.groupBy}
              onChange={(val) => {
                setSearch({
                  ...search,
                  groupBy: val,
                  timeSelect: {
                    checked: [],
                  },
                });
                setIsContrast(0);
              }}
              mode='multiple'
            ></Select>
          </div>
          <div className='flex items-center'>
            <span className={styles.label}>时间对比:</span>
            <Select className='mr-[10px]' options={contrastOptions} value={isContrast} onChange={contrastChange}></Select>
            {isContrast === 1 && (
              <TimeSelect
                value={search.timeSelect}
                onChange={(val) => {
                  setSearch({
                    ...search,
                    timeSelect: val,
                  });
                }}
              />
            )}
          </div>
        </div>
      </div>
      <div className={styles.container}>
        <div className={styles.leftWrap}>
          <div className={styles.left} style={{ width: leftCollapsed ? 0 : 296 }}>
            <div className={styles.leftHeader}>
              <span className={styles.leftTitle}>维度</span>
            </div>
            <div className={styles.leftBody}>
              <Form form={form} onValuesChange={onFormValuesChange}>
                <Form.List name='labels'>
                  {(fields) => (
                    <div className={styles.labelList}>
                      {fields.map((field, index) => {
                        return (
                          <Form.Item {...field} key={field.key}>
                            <LabelItem config={config} labelValueMap={labelValueMap} />
                          </Form.Item>
                        );
                      })}
                    </div>
                  )}
                </Form.List>
              </Form>
            </div>
          </div>
          <div className={styles.collapseBtn} onClick={() => setLeftCollapsed((v) => !v)}>
            {leftCollapsed ? <RightOutlined className={styles.icon} /> : <LeftOutlined className={styles.icon} />}
          </div>
        </div>
        <div className={styles.right} key={refreshKey}>
          <Row gutter={[16, 16]} className='ant-row overflow-y-scroll overflow-x-hidden py-1' style={{ position: 'relative' }}>
            {chartData?.map((item: any, index) => {
              return (
                <Col span={12} key={index}>
                  <div>
                    {filter?.range && <Item filter={filter} search={search} data={item} metricList={metricList} config={config} active={active} />}
                  </div>
                </Col>
              );
            })}
          </Row>
          {chartData?.length === 0 && (
            <div className='flex items-center justify-center'>
              <Result title='请选择指标' />
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export default index;
