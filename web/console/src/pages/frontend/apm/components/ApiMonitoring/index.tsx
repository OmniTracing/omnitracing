import React, { useEffect, useState, useMemo } from 'react';
import { Row, Col, Select, Popover, Checkbox, Divider, Form, Result, Tag, DatePicker, Tooltip } from 'antd';
import { RightOutlined, LeftOutlined, ArrowUpOutlined, ArrowDownOutlined, QuestionCircleOutlined } from '@ant-design/icons';
import Item from '../CustomMonitoring/Item';
import styles from './index.module.less';
import { getIndicatorList, getIndicatorConfig, getLabelValueApi } from '@/services/indicator';
import LabelItem from '../CustomMonitoring/LabelItem';
import TimeSelect from '../CustomMonitoring/TimeSelect';
import { getTimeRange } from '@/utils';
import DimensionDistributionCard from '@/pages/frontend/apm/components/DimensionDistributionCard/DimensionDistributionCard';
import ApiUrlStatsCard from '@/pages/frontend/apm/components/ApiUrlStatsCard/ApiUrlStatsCard';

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
  const { filter, active = false } = props;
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
  // 默认注入的 service_name 筛选（仅用于传给 label_filters，不在 UI 维度列表展示）
  const defaultServiceLabel = {
    label_key: 'service_name',
    label_alias: '前端应用',
    op: '=~',
    values: filter.fe_service_name ? [filter.fe_service_name] : [],
  };

  useEffect(() => {
    if (filter.fe_service_name) {
      getIndicatorList({
        targetId: filter.fe_service_name || '',
        source: 'SYSTEM',
        category: 'FRONT',
        pageNo: 1,
        pageSize: 100,
      }).then((data) => {
        const list = data?.dat?.list?.filter((e) => e.metric_group_key === 'fe_api') || [];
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
      // UI 维度列表不展示 service_name，仅把默认筛选注入到 search.left.labels 传给 Item
      form.setFieldsValue({
        labels: metric.labels,
      });
      // setFieldsValue 不会触发 onValuesChange，需手动同步 search.left；默认 service_name 仅在这里传给 label_filters
      setSearch({
        ...search,
        left: { labels: [defaultServiceLabel, ...metric.labels] },
        groupBy: [],
      });
    } else {
      setCurMetric({});
    }
  }, [metricId]);

  // 切换应用时，用最新应用名更新 search.left 中的 service_name 默认筛选
  useEffect(() => {
    setSearch((val) => {
      const labels = val.left?.labels || [];
      const newLabels = labels.map((label) =>
        label?.label_key === 'service_name' ? { ...label, values: filter.fe_service_name ? [filter.fe_service_name] : [] } : label,
      );
      const hasService = newLabels.some((l) => l?.label_key === 'service_name');
      return { ...val, left: { labels: hasService ? newLabels : [defaultServiceLabel, ...newLabels] } };
    });
  }, [filter.fe_service_name]);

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
  }, [curMetric, filter.range, filter.namespace, filter.fe_service_name]);

  const chartData = useMemo(() => {
    const arr = curMetric?.metrics?.filter((item) => item.display === 1) || [];
    return arr;
  }, [curMetric]);

  const onFormValuesChange = (changedValues, allValues) => {
    setSearch((val) => {
      return {
        ...val,
        left: { labels: [defaultServiceLabel, ...(allValues?.labels || [])] },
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
    <div className={styles.pageLayout}>
      <div className={styles.header}>
        <div className={styles.topFilter}>
          <div className={styles.headerRow}>
            <span className={styles.label}>指标组:</span>
            <Select
              className='w-[240px]'
              value={metricId}
              options={metricList}
              fieldNames={{ label: 'metric_group_alias', value: 'metric_group_id' }}
              onChange={setMetricId}
            ></Select>
          </div>
          <div className={`${styles.headerRow} ${styles.pushRight}`}>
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
          <div className={styles.headerRow}>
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

        <div className={styles.bottomFilter}>
          <div className={styles.leftHeader}>
            <span className={styles.leftTitle}>维度：</span>
          </div>
          <Form form={form} layout='inline' onValuesChange={onFormValuesChange}>
            <Form.List name='labels'>
              {(fields) => (
                <>
                  {fields.map((field, index) => {
                    return (
                      <Form.Item {...field} key={field.key}>
                        <LabelItem config={config} labelValueMap={labelValueMap} />
                      </Form.Item>
                    );
                  })}
                </>
              )}
            </Form.List>
          </Form>
        </div>
      </div>
      <div className={styles.content}>
        <div className={styles.right} key={refreshKey}>
          <Row gutter={[16, 16]} className='ant-row overflow-y-scroll py-1' style={{ position: 'relative' }}>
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

        <div className={styles.bottomPanels}>
          <div className={styles.dimensionHalfWrap}>
            <DimensionDistributionCard filter={filter} search={search} active={active} />
          </div>
        </div>

        <ApiUrlStatsCard filter={filter} search={search} />
      </div>
    </div>
  );
}

export default index;
