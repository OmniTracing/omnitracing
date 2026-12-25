import React, { useState, useEffect, useContext, useRef, useMemo, useCallback } from 'react';
import { Form, Input, Select, Card, Button, Col, Tag, Tooltip, Space, Radio, message, Checkbox, Drawer, ConfigProvider } from 'antd';
import {
  CloseCircleOutlined,
  MinusCircleOutlined,
  PlusOutlined,
  QuestionCircleOutlined,
  PlusCircleOutlined,
  WarningOutlined,
  UpOutlined,
  DownOutlined,
} from '@ant-design/icons';
import { panelBaseProps } from '../../constants';
import { getEnumList, getAliasList, getAlertRuleOptions, getTemplateInfo } from '@/services/warning';
import IntervalAndDuration from '@/pages/alertRules/Form/components/IntervalAndDuration';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@/utils';
import copy from 'copy-to-clipboard';
import Chart from './Chart';
import Highcharts from 'highcharts';
import styles from './index.module.less';
import { CommonStateContext } from '@/App';
import { getServicesByProject, getMetricInfo } from '@/services/trace';
import { getIndicatorList, getLabelValueApi, getAlertRuleQl } from '@/services/indicator';
import moment from 'moment';
import _, { cloneDeep, filter, isArray } from 'lodash';

interface Props {
  form: any;
  customConfig?: any;
  type?: number;
  initialValues?: any;
  from?: string;
  feType?: 'frontend' | 'backend';
}

export default function Base({ form, customConfig, type, initialValues, from: fromProp, feType }: Props) {
  const { t } = useTranslation('alertRules');
  const urlQuery = useQuery();
  const [enumData, setEnumData] = useState({
    timeEnum: [],
    operatorEnum: [],
    labelOperatorEnum: [],
  });
  const [labelList, setLabelList] = useState([]);
  const category = Form.useWatch(['metric_alert_rule', 'metric_group_category'], form);
  const metric_group_id = Form.useWatch(['metric_alert_rule', 'metric_group_id'], form);
  const metric_ids = Form.useWatch(['metric_alert_rule', 'metric_ids'], form);
  const target_ids = Form.useWatch(['metric_alert_rule', 'target_ids'], form);
  const [chartData, setChartData] = useState({});
  // 前端配置告警时使用的指标类型选项，接口不返回该字段，需前端兜底
  const frontendOptionsDefault = [
    { code: 'CUSTOM', name: '自定义指标组' },
    { code: 'FRONT', name: '前端监控' },
  ];

  const [options, setOptions] = useState<any>({
    metricGroupCategoryOptions: [],
    targetMetricGroupCategoryOptions: [],
    labelOperator: [],
    operatorEnum: [],
    unitOptions: [],
    frontMetricGroupCategoryOptions: frontendOptionsDefault,
  });
  const { businessGroup, commonHeader } = useContext(CommonStateContext);
  // 前端 APM 取 fe_service_name，后端 APM 取 service_name
  const apmServiceName = feType === 'frontend' ? commonHeader?.fe_service_name : commonHeader?.service_name;
  // 前端告警 label_key 用 frontend_service_name，后端用 service_name
  const serviceNameLabelKey = 'service_name';
  const [serviceList, setServiceList] = useState([]);
  const [indicatorList, setIndicatorList] = useState([]);
  const [metricList, setMetricList] = useState<any>([]);
  const [metricTime, setMetricTime] = useState<any>([]);
  const [selectMetricList, setSelectMetricList] = useState([]);
  const chartList = useRef<any>({});
  const prevIndicatorParams = useRef<string>('');

  const categoryChange = (value) => {
    setIndicatorList([]);
    // from=apm 或 initialValues?.target_id 有值时，切换到 CUSTOM 类型，target_ids 直接设置为当前服务名；如果 initialValues?.target_id 有值则优先使用

    const targetIds = initialValues?.target_id ? initialValues.target_id : apmServiceName;
    // from=apm 或 initialValues?.target_id 有值时，切换到 APM 类型，label_filters 自动加上服务名和环境
    let labelFilters: any = [];
    if (value === 'APM') {
      if (fromProp === 'apm') {
        labelFilters = [
          { label_key: serviceNameLabelKey, op: '=~', values: apmServiceName ? [apmServiceName] : [] },
          { label_key: 'service_namespace', op: '=~', values: commonHeader?.namespace ? [commonHeader.namespace] : [] },
        ];
      }
      if (initialValues?.target_id) {
        labelFilters = [
          { label_key: serviceNameLabelKey, op: '=~', values: initialValues?.target_id ? [initialValues?.target_id] : [] },
          { label_key: 'service_namespace', op: '=~', values: commonHeader?.namespace ? [commonHeader.namespace] : [] },
        ];
      }
    }
    form.setFieldValue('metric_alert_rule', {
      metric_group_category: value,
      target_ids: targetIds,
      metric_group_id: '',
      metric_ids: [],
      label_filters: labelFilters,
      label_groups: [],
      metric_alert_rule_conditions: [],
      severity: 2,
    });
  };

  const getPath = () => {
    const { metric_alert_rule } = form.getFieldsValue();
    const paths = [
      ['metric_alert_rule', 'metric_group_category'],
      ['metric_alert_rule', 'metric_group_id'],
      ['metric_alert_rule', 'metric_ids'],
      ['metric_alert_rule', 'label_filters'],
      ['metric_alert_rule', 'label_groups'],
      ['metric_alert_rule', 'metric_alert_rule_conditions'],
    ];

    if (metric_alert_rule.metric_group_category !== 'APM' && metric_alert_rule.metric_group_category !== 'HOST') {
      paths.push(['metric_alert_rule', 'target_ids']);
    }

    if (metric_alert_rule.label_filters) {
      metric_alert_rule.label_filters.forEach((_, index) => {
        paths.push(['metric_alert_rule', 'label_filters', index, 'label_key']);
        paths.push(['metric_alert_rule', 'label_filters', index, 'op']);
        paths.push(['metric_alert_rule', 'label_filters', index, 'values']);
      });
    }

    if (metric_alert_rule.metric_alert_rule_conditions) {
      metric_alert_rule.metric_alert_rule_conditions.forEach((condition, index) => {
        paths.push(['metric_alert_rule', 'metric_alert_rule_conditions', index, 'metric_registry_id']);
        paths.push(['metric_alert_rule', 'metric_alert_rule_conditions', index, 'rule_operator']);
        paths.push(['metric_alert_rule', 'metric_alert_rule_conditions', index, 'trigger_value']);

        const show_time_range = metricTime?.find((item: any) => item.metric_id === condition.metric_registry_id)?.time_range;
        if (show_time_range) {
          paths.push(['metric_alert_rule', 'metric_alert_rule_conditions', index, 'time_range']);
          paths.push(['metric_alert_rule', 'metric_alert_rule_conditions', index, 'time_range_unit']);
        }
      });
    }

    return paths;
  };

  const copyQl = async () => {
    try {
      const paths = getPath();
      await form.validateFields(paths);
      const { metric_alert_rule } = form.getFieldsValue();
      let clone = _.cloneDeep(metric_alert_rule);
      if (clone.target_ids) {
        clone.target_ids = isArray(clone.target_ids) ? clone.target_ids : [clone.target_ids];
      }

      const { dat } = await getAlertRuleQl(clone);
      console.log('ql', dat);
      if (copy(dat)) {
        message.success('复制成功');
      }
    } catch (error) {
      console.log('表单验证失败:', error);
    }
  };

  const queryQlChart = async (name: number) => {
    console.log('queryQlChart', name);
    try {
      const paths = getPath();
      await form.validateFields(paths);
      const { metric_alert_rule } = form.getFieldsValue();
      const ruleData = cloneDeep(metric_alert_rule);
      ruleData.metric_alert_rule_conditions.forEach((e) => {
        e.metric_name = metricList.find((metric) => metric.id === e.metric_registry_id)?.metric_alias;
        e.unit = metricList?.find((item: any) => item.id === e.metric_registry_id)?.unit;
        e.unitName = options.unitOptions.find((item: any) => item.code === e.unit)?.name;
      });
      // 一次查询触发所有触发条件(fields)对应的 Chart 同时刷新
      // 使用统一的 queryTs 作为查询版本号，保证每次点击查询都能触发 Chart 内部的 useEffect 重新拉取数据
      const queryTs = Date.now();
      const newChartData: any = {};
      ruleData.metric_alert_rule_conditions.forEach((_: any, index: number) => {
        newChartData[index] = {
          data: ruleData,
          current: index,
          expanded: chartData[index]?.expanded !== undefined ? chartData[index].expanded : true,
          queryTs,
        };
      });
      // 当前点击的那一项强制展开
      if (newChartData[name]) {
        newChartData[name].expanded = true;
      }
      setChartData(newChartData);
    } catch (error) {
      console.log(error);
    }
  };

  const toggleChart = (name: number) => {
    setChartData((prev: any) => ({
      ...prev,
      [name]: {
        ...prev[name],
        expanded: !prev[name]?.expanded,
      },
    }));
  };

  const groupByList = useMemo(() => {
    return labelList.filter((item: any) => item.label_group === true);
  }, [labelList]);

  useEffect(() => {
    getEnumList().then((res) => {
      setEnumData(res);
    });
    getAlertRuleOptions().then((res) => {
      // 接口不返回 frontendOptions，需保留前端默认值
      setOptions({
        ...res,
      });
    });
  }, []);

  useEffect(() => {
    // 优先从 initialValues 读取（弹窗场景），其次从 urlQuery 读取（路由场景）
    const templateId = initialValues?.templateId || urlQuery.get('templateId');
    const from = fromProp;
    if (templateId) {
      getTemplateInfo(templateId).then((res) => {
        console.log('templateInfo', res, from, initialValues, commonHeader);
        const { metric_alert_rule, notify_template_id } = res;

        if (from === 'apm' && metric_alert_rule?.label_filters) {
          metric_alert_rule.label_filters = metric_alert_rule.label_filters.map((filter: any) => {
            if (filter.label_key === serviceNameLabelKey) {
              console.log('service_name', apmServiceName);
              return {
                ...filter,
                values: apmServiceName ? [apmServiceName] : filter.values,
              };
            }
            return filter;
          });
        }

        if (from === 'apm' && (metric_alert_rule?.metric_group_category === 'CUSTOM' || metric_alert_rule?.metric_group_category === 'FRONT')) {
          metric_alert_rule.label_filters = [];
          metric_alert_rule.label_groups = [];
          metric_alert_rule.metric_alert_rule_conditions = [];
          metric_alert_rule.metric_ids = [];
          metric_alert_rule.metric_group_id = '';
          metric_alert_rule.target_ids = apmServiceName || '';
        }

        form.setFieldValue('metric_alert_rule', metric_alert_rule);
        if (notify_template_id) {
          form.setFieldValue('setNotify', true);
          form.setFieldValue('notify_template_id', notify_template_id);
        }
      });
    }
  }, [urlQuery, initialValues?.templateId]);

  useEffect(() => {
    if (businessGroup?.id) {
      getServicesByProject({
        project_id: businessGroup?.id,
      }).then((res) => {
        let arr = res?.data?.list;
        if (arr) {
          arr = arr.map((e) => {
            return {
              label: e.target_id,
              value: e.target_id,
            };
          });
          setServiceList(arr);
        }
      });
    }
  }, [businessGroup]);

  useEffect(() => {
    if (category) {
      let params: any = { category: category, current: 1, pageSize: 500 };
      if (category === 'CUSTOM' || category === 'FRONT') {
        if (!target_ids?.length) {
          return;
        }
        params.targetId = target_ids;
      }
      const paramsStr = JSON.stringify(params);
      if (prevIndicatorParams.current === paramsStr) {
        return;
      }
      prevIndicatorParams.current = paramsStr;
      getIndicatorList(params).then((res) => {
        setIndicatorList(res.dat.list);
      });
    }
  }, [category, target_ids]);

  useEffect(() => {
    console.log('type', type);
    if (customConfig && !type) {
      let label_filters = customConfig.search.left.labels?.filter((e) => e.values?.length) || [];
      let groupBy = cloneDeep(customConfig.search.groupBy);
      label_filters = label_filters?.map((e) => {
        return {
          label_key: e.label_key,
          op: e.op,
          values: e.values,
        };
      });
      if (!groupBy.includes(serviceNameLabelKey)) {
        groupBy.push(serviceNameLabelKey);
      }
      // 检查是否已存在service_name和service_namespace
      const hasServiceInstance = label_filters?.some((filter: any) => filter.label_key === serviceNameLabelKey);
      const hasServiceNamespace = label_filters?.some((filter: any) => filter.label_key === 'service_namespace');
      // 添加service_name（服务名）
      if (!hasServiceInstance) {
        label_filters.push({
          label_key: serviceNameLabelKey,
          op: '=~',
          values: [target_ids],
        });
      }

      // 添加service_namespace（环境）
      if (!hasServiceNamespace) {
        label_filters.push({
          label_key: 'service_namespace',
          op: '=~',
          values: [commonHeader.namespace],
        });
      }
      console.log('label_filters', label_filters);
      const updatedConditions: any = [];
      updatedConditions.push({
        metric_registry_id: customConfig.data.id,
        metric_name: customConfig.data.metric_alias,
      });
      updatedConditions[0].main_metric = 1;
      form.setFieldsValue({
        name: customConfig.filter.service_name + '-' + customConfig.groupName + '-' + customConfig.data.metric_alias + '告警',
        metric_alert_rule: {
          metric_group_category: customConfig.data.source,
          target_ids: customConfig.filter.service_name,
          metric_group_id: customConfig.data.metric_group_id,
          metric_ids: [customConfig.data.id],
          label_filters,
          label_groups: groupBy,
          metric_alert_rule_conditions: updatedConditions,
          severity: 2,
        },
      });
    }
  }, [customConfig, type, target_ids]);

  useEffect(() => {
    if (!metric_ids?.length || !metricList?.length) {
      setLabelList([]);
      return;
    }
    const metric_group_id = form.getFieldValue(['metric_alert_rule', 'metric_group_id']);
    const target_id = form.getFieldValue(['metric_alert_rule', 'target_ids']);

    let option: any = metricList.filter((e: any) => metric_ids.includes(e.id));
    setSelectMetricList(option);
    if (!metric_group_id || ((category === 'CUSTOM' || category === 'FRONT') && !target_id?.length)) {
      return;
    }
    let params: any = {
      metric_ids: metric_ids.join(','),
      metric_group_id,
    };
    if (category === 'CUSTOM' || category === 'FRONT') {
      params.target_id = target_id;
    }
    getMetricInfo(params).then((res) => {
      setLabelList(res?.filter_label);
      setMetricTime(res?.metric_time);
    });
  }, [metric_ids, metricList]);

  useEffect(() => {
    if (labelList?.length) {
      const currentLabelFilters = form.getFieldValue(['metric_alert_rule', 'label_filters']) || [];
      const newLabelFilters = currentLabelFilters.filter((item: any) => {
        return labelList.some((label: any) => label.label_key === item.label_key);
      });
      if (currentLabelFilters.length !== newLabelFilters.length) {
        form.setFieldValue(['metric_alert_rule', 'label_filters'], newLabelFilters);
      }
    }
  }, [labelList]);

  // 监听groupByList，过滤label_groups中不在groupByList内的值
  useEffect(() => {
    if (groupByList?.length) {
      const currentLabelGroups = form.getFieldValue(['metric_alert_rule', 'label_groups']) || [];
      const newLabelGroups = currentLabelGroups.filter((labelKey: string) => {
        return groupByList.some((item: any) => item.label_key === labelKey);
      });
      if (currentLabelGroups.length !== newLabelGroups.length) {
        form.setFieldValue(['metric_alert_rule', 'label_groups'], newLabelGroups);
      }
    }
  }, [groupByList]);

  useEffect(() => {
    indicatorList.forEach((item: any) => {
      if (item.metric_group_id === metric_group_id) {
        setMetricList(item.metrics);
      }
    });
  }, [metric_group_id, indicatorList]);

  // 多 chart 联动：参考 Highcharts 官方 Synchronized Charts 示例。
  // 关键点：源 chart（鼠标真实所在的 chart）由 Highcharts 原生 pointer 系统处理；
  // 目标 chart 通过 xValue 找到对应数据点，再用 searchPoint 拿到带 plotX/plotY 的完整 Point 实例。
  //
  // 为什么不直接遍历 series.points 取 nearest：
  // 在某些时机（如 dataGrouping 处理中），series.points 中的对象可能缺失 plotX/plotY，
  // 这会导致 tooltip.refresh 计算 tooltip 位置失败，crosshair 能画出来但 tooltip 不显示。
  // searchPoint 返回的 Point 实例由 Highcharts 内部 hover 流程使用，保证有完整定位信息。
  const chartHover = useCallback((sourceChartKey: number, e: MouseEvent) => {
    const sourceChart = chartList.current[sourceChartKey];
    if (!sourceChart || !sourceChart.pointer) return;

    const sourceEvent = sourceChart.pointer.normalize(e);
    const sourceXAxis = sourceChart.xAxis?.[0];
    if (!sourceXAxis) return;

    // 直接用鼠标像素位置反推 x 轴时间戳（不做吸附）
    const xValue = sourceXAxis.toValue(sourceEvent.chartX, false);
    if (xValue === null || xValue === undefined || isNaN(xValue)) return;

    // 取源 chart 吸附后的实际 point.x，作为联动 tooltip 顶部统一显示的时间
    let sourceSnappedX: number | null = null;
    for (const s of sourceChart.series) {
      if (!s.visible || typeof s.searchPoint !== 'function') continue;
      const sp = s.searchPoint({ chartX: sourceEvent.chartX, chartY: sourceChart.plotTop + sourceChart.plotHeight / 2 } as any, true);
      if (sp) {
        sourceSnappedX = sp.x;
        break;
      }
    }
    // 通过全局变量传递给目标 chart 的 tooltip formatter，让所有 chart 显示同一时间
    (Highcharts as any).__syncTooltipX = sourceSnappedX;

    // 同步其他 chart
    Object.entries(chartList.current).forEach(([key, chart]: [string, any]) => {
      if (Number(key) === sourceChartKey || !chart) return;
      const targetXAxis = chart.xAxis?.[0];
      if (!targetXAxis) return;

      // 把 xValue 转成目标 chart 的像素坐标，构造伪事件给 searchPoint
      const targetChartX = targetXAxis.toPixels(xValue, false);
      const fakeEvent = { chartX: targetChartX, chartY: chart.plotTop + chart.plotHeight / 2 } as any;

      const points: any[] = [];
      let referencePoint: any = null;
      chart.series.forEach((s: any) => {
        if (!s.visible || typeof s.searchPoint !== 'function') return;
        const p = s.searchPoint(fakeEvent, true);
        if (p) {
          points.push(p);
          if (!referencePoint) referencePoint = p;
        }
      });
      if (!referencePoint) return;

      if (typeof referencePoint.onMouseOver === 'function') {
        referencePoint.onMouseOver();
      }
      if (chart.tooltip && typeof chart.tooltip.refresh === 'function') {
        if (chart.tooltip.shared) {
          chart.tooltip.refresh(points);
        } else {
          chart.tooltip.refresh(referencePoint);
        }
      }
      if (typeof targetXAxis.drawCrosshair === 'function') {
        targetXAxis.drawCrosshair(undefined, referencePoint);
      }
    });
  }, []);

  const chartMouseOut = useCallback((sourceChartKey: number) => {
    // 鼠标离开源 chart 时清空联动时间戳
    (Highcharts as any).__syncTooltipX = null;
    // 清理所有 chart（包括源 chart）的 tooltip 和 crosshair
    // 注意：Pointer.prototype.reset 已被覆写为空函数，Highcharts 自身无法隐藏 tooltip，必须手动处理
    Object.entries(chartList.current).forEach(([key, chart]: [string, any]) => {
      if (!chart) return;
      chart.tooltip?.hide();
      chart.xAxis?.[0]?.hideCrosshair();
      chart.series?.forEach((s: any) => s.setState && s.setState(''));
    });
  }, []);

  return (
    <ConfigProvider getPopupContainer={(triggerNode) => (triggerNode?.parentNode as HTMLElement) || document.body}>
      <Card
        {...panelBaseProps}
        title={
          <div>
            <div className='mr-2 h-6 w-6 rounded-full bg-primary text-center text-l2 text-white inline-block'>2</div>规则配置
          </div>
        }
      >
        <Space align='start'>
          <Form.Item label='指标类型' className='mb-[32px]' name={['metric_alert_rule', 'metric_group_category']} rules={[{ required: true }]}>
            <Select
              className='w-[300px]'
              fieldNames={{ label: 'name', value: 'code' }}
              options={
                category === 'FRONT'
                  ? options.frontMetricGroupCategoryOptions
                  : feType === 'frontend'
                  ? options.frontMetricGroupCategoryOptions
                  : fromProp === 'apm' || !!initialValues?.target_id
                  ? options.targetMetricGroupCategoryOptions
                  : options.metricGroupCategoryOptions
              }
              onChange={categoryChange}
            />
          </Form.Item>
          {(category === 'CUSTOM' || category === 'FRONT') && (
            <Form.Item label='应用' className='mb-[32px]' name={['metric_alert_rule', 'target_ids']} rules={[{ required: true }]}>
              <Select
                className='w-[300px]'
                options={serviceList}
                showSearch
                disabled={(fromProp === 'apm' && (category === 'CUSTOM' || category === 'FRONT')) || !!initialValues?.target_id}
                onChange={(value) => {
                  const category = form.getFieldValue(['metric_alert_rule', 'metric_group_category']);
                  form.setFieldValue('metric_alert_rule', {
                    metric_group_category: category,
                    target_ids: value,
                    metric_group_id: '',
                    metric_ids: [],
                    label_filters: [],
                    label_groups: [],
                    metric_alert_rule_conditions: [],
                    severity: 2,
                  });
                }}
              />
            </Form.Item>
          )}

          <Form.Item label='指标组' className='mb-[32px]' name={['metric_alert_rule', 'metric_group_id']} rules={[{ required: true }]}>
            <Select
              className='w-[300px]'
              fieldNames={{ label: 'metric_group_alias', value: 'metric_group_id' }}
              options={indicatorList}
              onChange={(value) => {
                const category = form.getFieldValue(['metric_alert_rule', 'metric_group_category']);
                const target_ids = form.getFieldValue(['metric_alert_rule', 'target_ids']);
                // from=apm 或 initialValues?.target_id 有值 且 category=APM 时，保留 label_filters 中的服务名和环境
                let label_filters: any[] = [];
                if ((fromProp === 'apm' || !!initialValues?.target_id) && category === 'APM') {
                  const currentLabelFilters = form.getFieldValue(['metric_alert_rule', 'label_filters']) || [];
                  label_filters = currentLabelFilters.filter(
                    (item: any) => item.label_key === serviceNameLabelKey || item.label_key === 'service_namespace',
                  );
                }
                form.setFieldValue('metric_alert_rule', {
                  metric_group_category: category,
                  target_ids: target_ids,
                  metric_group_id: value,
                  metric_ids: [],
                  label_filters,
                  label_groups: [],
                  metric_alert_rule_conditions: [],
                  severity: 2,
                });
              }}
            />
          </Form.Item>
          <Form.Item label='指标' className='mb-[32px]' name={['metric_alert_rule', 'metric_ids']} rules={[{ required: true }]}>
            <MetricFormItem form={form} metricList={metricList} commonHeader={commonHeader} serviceNameLabelKey={serviceNameLabelKey} />
          </Form.Item>
        </Space>

        <Form.Item label='维度筛选(where)' className='mb-[32px]' required>
          <Form.List
            name={['metric_alert_rule', 'label_filters']}
            rules={[
              {
                validator: async (_, names) => {
                  console.log('names', names);
                  if (!names || names.length < 1) {
                    console.log('触发');
                    return Promise.reject(new Error('请添加维度筛选'));
                  }
                },
              },
            ]}
          >
            {(fields, { add: add, remove: remove }, { errors }) => {
              return (
                <>
                  <div className='space-y-'>
                    {fields.map(({ key: key, name: name, ...restField }) => {
                      const currentLabelKey = form.getFieldValue(['metric_alert_rule', 'label_filters', name, 'label_key']);
                      const isServiceNameDisabled = (fromProp === 'apm' || !!initialValues?.target_id) && currentLabelKey === serviceNameLabelKey;
                      return (
                        <div className='flex flex-1' style={{ paddingLeft: fields.length > 1 && name === 0 ? '32px' : 0 }} key={key}>
                          <Space.Compact className='w-full'>
                            {name > 0 ? (
                              <div className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'>且</div>
                            ) : null}
                            <Form.Item
                              name={[name, 'label_key']}
                              rules={[{ required: true, message: '请选择维度' }]}
                              className='w-[300px]  -mr-[1px]'
                            >
                              <Select
                                placeholder='请选择维度'
                                fieldNames={{ label: 'label_desc', value: 'label_key' }}
                                options={labelList}
                                disabled={isServiceNameDisabled}
                                onChange={() => {
                                  form.setFieldValue(['metric_alert_rule', 'label_filters', name, 'values'], []);
                                }}
                              ></Select>
                            </Form.Item>
                            <Form.Item name={[name, 'op']} rules={[{ required: true, message: '请选择' }]} className='w-[120px]  -mr-[1px]'>
                              <Select
                                placeholder='请选择'
                                fieldNames={{ label: 'name', value: 'code' }}
                                options={options?.labelOperator}
                                disabled={isServiceNameDisabled}
                              ></Select>
                            </Form.Item>
                            <Form.Item shouldUpdate noStyle>
                              {({ getFieldValue }) => {
                                const key = getFieldValue(['metric_alert_rule', 'label_filters', name, 'label_key']);
                                const target_id = form.getFieldValue(['metric_alert_rule', 'target_id']);
                                let metric_keys = metricList.map((item: any) => item.metric_key)?.filter((val) => val !== '');

                                return (
                                  <Form.Item name={[name, 'values']} rules={[{ required: true, message: '请选择' }]} className='min-w-[300px]'>
                                    <FilterSelect
                                      metric_keys={metric_keys}
                                      label={key}
                                      target_id={target_id}
                                      category={category}
                                      disabled={isServiceNameDisabled}
                                    />
                                  </Form.Item>
                                );
                              }}
                            </Form.Item>

                            {fields.length > 1 && !isServiceNameDisabled ? (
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
                          label_key: '',
                          op: '=~',
                          values: [],
                        });
                      }}
                    >
                      <div className='flex items-center'>
                        <PlusOutlined></PlusOutlined>
                        添加
                      </div>
                    </button>
                    <Form.ErrorList errors={errors} />
                  </div>
                </>
              );
            }}
          </Form.List>
        </Form.Item>
        <Form.Item
          label='分组维度(group by)'
          className='mb-[32px]'
          name={['metric_alert_rule', 'label_groups']}
          tooltip={{
            title:
              '用于按选中的维度分别计算和触发告警（例如按实例、机房、状态码拆分）。不选择时会把数据整体聚合后判断；选择后会对每个分组独立判断并分别告警。仅可选择所有指标都包含的公共维度（含复合指标引用的指标）。',
            getPopupContainer: () => document.body,
          }}
        >
          <Select
            className='w-[600px]'
            mode='multiple'
            fieldNames={{ label: 'label_desc', value: 'label_key' }}
            placeholder='请选择分组维度'
            allowClear
            options={groupByList}
          />
        </Form.Item>
        <Form.Item label='触发条件' className='mb-[32px]' required>
          <Form.List
            name={['metric_alert_rule', 'metric_alert_rule_conditions']}
            rules={[
              {
                validator: async (_, names) => {
                  console.log('names', names);
                  if (!names || names.length < 1) {
                    console.log('触发');
                    return Promise.reject(new Error('请添加触发条件'));
                  }
                },
              },
            ]}
          >
            {(fields, { add: add, remove: remove }, { errors }) => {
              return (
                <>
                  <div className='space-y-'>
                    {fields.map(({ key: key, name: name, ...restField }) => {
                      return (
                        <div className='' style={{ paddingLeft: fields.length > 1 && name === 0 ? '32px' : 0 }} key={key}>
                          <Space.Compact block className='w-full'>
                            {name > 0 ? (
                              <div
                                style={{ paddingLeft: fields.length > 1 && name === 0 ? '32px' : 0 }}
                                className='mr-2 mt-1 flex h-6 w-6 items-center justify-center rounded bg-fc-200 text-primary'
                              >
                                且
                              </div>
                            ) : null}
                            <Form.Item
                              name={[name, 'metric_registry_id']}
                              rules={[{ required: true, message: '请选择指标' }]}
                              className='w-[300px] -mr-[1px]'
                            >
                              <Select
                                placeholder='请选择指标'
                                fieldNames={{ label: 'metric_alias', value: 'id' }}
                                options={selectMetricList}
                              ></Select>
                            </Form.Item>
                            <Form.Item shouldUpdate noStyle>
                              {({ getFieldValue }) => {
                                const metric = getFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions', name, 'metric_registry_id']);
                                const show_time_range = metricTime?.find((item: any) => item.metric_id === metric)?.time_range;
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
                            <Form.Item
                              name={[name, 'rule_operator']}
                              rules={[{ required: true, message: '请选择条件' }]}
                              className='w-[200px] -mr-[1px]'
                            >
                              <Select
                                placeholder='请选择条件'
                                fieldNames={{ label: 'name', value: 'code' }}
                                options={options.operatorEnum}
                                onChange={(val) => {
                                  const operatorUnit = options.operatorEnum?.find((item) => item.code === val)?.unit;
                                  const metric_registry_id = form.getFieldValue([
                                    'metric_alert_rule',
                                    'metric_alert_rule_conditions',
                                    name,
                                    'metric_registry_id',
                                  ]);
                                  const unit = operatorUnit || metricList?.find((item: any) => item.id === metric_registry_id)?.unit;
                                  form.setFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions', name, 'unit'], unit);
                                }}
                              ></Select>
                            </Form.Item>
                            <Form.Item shouldUpdate noStyle>
                              {({ getFieldValue }) => {
                                const metric_registry_id = getFieldValue([
                                  'metric_alert_rule',
                                  'metric_alert_rule_conditions',
                                  name,
                                  'metric_registry_id',
                                ]);
                                const operator = getFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions', name, 'rule_operator']);
                                const operatorUnit = options.operatorEnum?.find((item) => item.code === operator)?.unit;
                                const unit = metricList?.find((item: any) => item.id === metric_registry_id)?.unit;
                                const unitName = operatorUnit || options.unitOptions.find((item: any) => item.code === unit)?.name;

                                return (
                                  <>
                                    <Form.Item
                                      name={[name, 'trigger_value']}
                                      rules={[{ required: true, message: '请输入阈值' }]}
                                      className='w-[200px]'
                                    >
                                      <Input addonAfter={unitName ? unitName : null} placeholder='请输入阈值' />
                                    </Form.Item>
                                  </>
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
                                  const metric = form.getFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions']);
                                  metric.forEach((e, index) => {
                                    if (index === name) {
                                      e.main_metric = 1;
                                    } else {
                                      e.main_metric = 0;
                                    }
                                  });
                                  form.setFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions'], metric);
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
                            {chartData[name] && (
                              <Button type='link' onClick={() => toggleChart(name)}>
                                {chartData[name]?.expanded ? '收起' : '展开'}
                                {chartData[name]?.expanded ? <UpOutlined /> : <DownOutlined />}
                              </Button>
                            )}
                          </Space.Compact>
                          {chartData[name] && chartData[name].expanded && (
                            <div style={{ paddingLeft: name > 0 ? '32px' : 0 }}>
                              <Chart
                                source={chartData[name]}
                                addChart={(chart) => {
                                  chartList.current[name] = chart;
                                }}
                                removeChart={() => {
                                  delete chartList.current[name];
                                }}
                                onHover={chartHover}
                                onMouseOut={chartMouseOut}
                              />
                            </div>
                          )}
                        </div>
                      );
                    })}

                    <button
                      type='button'
                      className='ant-btn css-kstbbx ant-btn-default'
                      onClick={() => {
                        add({});
                      }}
                    >
                      <div className='flex items-center'>
                        <PlusOutlined></PlusOutlined>
                        添加
                      </div>
                    </button>
                    <Form.ErrorList errors={errors} />
                  </div>
                </>
              );
            }}
          </Form.List>
        </Form.Item>
        <Form.Item
          label='触发告警'
          className='mb-[32px]'
          name={['metric_alert_rule', 'severity']}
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
      </Card>
    </ConfigProvider>
  );
}

const MetricFormItem = ({ value, onChange, form, metricList, commonHeader, serviceNameLabelKey }: any) => {
  return (
    <Select
      className='min-w-[300px]'
      fieldNames={{ label: 'metric_alias', value: 'id' }}
      mode='multiple'
      options={metricList}
      value={value}
      onChange={(value) => {
        const prev = form.getFieldValue(['metric_alert_rule', 'metric_ids']) || [];
        const current = value || [];

        // 找出新增的metric_ids
        const added = current.filter((id: any) => !prev.includes(id));
        // 找出删除的metric_ids
        const removed = prev.filter((id: any) => !current.includes(id));

        // 获取当前的metric_alert_rule_conditions
        const currentConditions = form.getFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions']) || [];

        // 删除被移除的metric对应的条件
        const updatedConditions = currentConditions.filter((condition: any) => !removed.includes(condition.metric_registry_id));

        // 为新增的metric添加条件
        added.forEach((metricId: any) => {
          const metricInfo = metricList.find((metric: any) => metric.id === metricId);
          if (metricInfo) {
            updatedConditions.push({
              metric_registry_id: metricId,
              metric_name: metricInfo.metric_alias,
              unit: metricInfo.unit,
            });
          }
        });

        // 检查是否存在main_metric，如果没有则设置第一条数据的main_metric为1
        const hasMainMetric = updatedConditions.some((condition: any) => condition.main_metric === 1);
        if (!hasMainMetric && updatedConditions.length > 0) {
          updatedConditions[0].main_metric = 1;
        }

        // 更新metric_alert_rule_conditions
        form.setFieldValue(['metric_alert_rule', 'metric_alert_rule_conditions'], updatedConditions);

        // 如果指标类型为自定义，自动添加服务名和环境字段到label_filters
        const category = form.getFieldValue(['metric_alert_rule', 'metric_group_category']);
        if ((category === 'CUSTOM' || category === 'FRONT') && current.length > 0) {
          const currentLabelFilters = form.getFieldValue(['metric_alert_rule', 'label_filters']) || [];

          // 检查是否已存在service_name和service_namespace
          const hasServiceInstance = currentLabelFilters.some((filter: any) => filter.label_key === serviceNameLabelKey);
          const hasServiceNamespace = currentLabelFilters.some((filter: any) => filter.label_key === 'service_namespace');

          const target_ids = form.getFieldValue(['metric_alert_rule', 'target_ids']);

          let updatedLabelFilters = [...currentLabelFilters];

          // 添加service_name（服务名）
          if (!hasServiceInstance) {
            updatedLabelFilters.push({
              label_key: serviceNameLabelKey,
              op: '=~',
              values: [target_ids],
            });
          }

          // 添加service_namespace（环境）
          if (!hasServiceNamespace) {
            updatedLabelFilters.push({
              label_key: 'service_namespace',
              op: '=~',
              values: [commonHeader.namespace],
            });
          }

          form.setFieldValue(['metric_alert_rule', 'label_filters'], updatedLabelFilters);
        }

        onChange(value);
      }}
    />
  );
};

const FilterSelect = ({ metric_keys, label, target_id, category, value, onChange, disabled }: any) => {
  const [options, setOptions] = useState([]);
  const prevPropsRef = useRef({ metric_keys: '', label: '' });

  useEffect(() => {
    const prevProps = prevPropsRef.current;
    const metricKeysChanged = JSON.stringify(prevProps.metric_keys) !== JSON.stringify(metric_keys);
    const labelChanged = prevProps.label !== label;

    if (metricKeysChanged || labelChanged) {
      if (metric_keys?.length && label) {
        let params: any = {
          metric_keys,
          labels: [label],
          start_time: moment().unix(),
          end_time: moment().subtract(1, 'day').unix(),
        };
        if (category === 'CUSTOM' || category === 'FRONT') {
          params.target_id = target_id;
        }
        getLabelValueApi(params).then((res) => {
          let arr = res?.dat?.[label];
          arr = arr.map((item: any) => {
            return {
              label: item,
              value: item,
            };
          });
          setOptions(arr);
        });
      }

      prevPropsRef.current = { metric_keys, label };
    }
  }, [metric_keys, label, category, target_id]);

  return (
    <Select
      mode='tags'
      style={{ minWidth: '300px' }}
      value={value}
      onChange={onChange}
      placeholder='请选择'
      options={options}
      disabled={disabled}
    ></Select>
  );
};
