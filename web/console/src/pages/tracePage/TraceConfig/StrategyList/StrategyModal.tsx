import React, { useContext, useEffect, useState } from 'react';
import { Modal, Form, Input, Select, InputNumber, Button, Space, DatePicker, Card } from 'antd';
import { PlusOutlined, MinusCircleOutlined } from '@ant-design/icons';
import type { Strategy } from './index';
import { getTagKeyApi } from '@/services/trace';
import type { TypeOption } from './index';
import { CommonStateContext } from '@/App';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';

interface IProps {
  open: boolean;
  editData?: Strategy | null;
  onOk: (values: Omit<Strategy, 'id'>) => void;
  onCancel: () => void;
  typeOptions: TypeOption[];
  scope?: 'service' | 'default';
}

const DATE_FORMAT = 'YYYY-MM-DD HH:mm';

// 需要展示 InputNumber 的类型
const INPUT_NUMBER_TYPES = ['probabilistic', 'latency', 'rate_guarantee'];

const INPUT_NUMBER_CONFIG: Record<
  string,
  { label: string; min?: number; max?: number; step?: number; addonAfter?: string; name?: any; tooltip?: string }
> = {
  probabilistic: {
    label: '采样百分比',
    min: 0,
    max: 100,
    step: 1,
    name: ['probabilistic', 'sampling_percentage'],
    tooltip: '请输入 0.00001 到 100 之间的数值。例如: 0.01 表示 0.01% 采样率，50 表示 50% 采样率',
  },
  latency: { label: '延迟阈值(ms)', min: 0, step: 1, name: ['latency', 'threshold_ms'], tooltip: '当 trace 的耗时超过指定阈值时进行采集' },
  rate_guarantee: { label: '采样间隔(秒)', min: 0, step: 1, name: ['rate_guarantee', 'interval'], tooltip: '每隔指定时间间隔进行一次采样' },
};

// 渲染单条子策略的字段（不含 and 类型）
interface SubStrategyItemProps {
  fieldName: number; // Form.List 中的 name
  typeOptions: { label: string; value: string }[];
  tagKeyOptions: { label: string; value: string }[];
  form: any;
}

function SubStrategyItem({ fieldName, typeOptions, tagKeyOptions, form }: SubStrategyItemProps) {
  const subType = Form.useWatch(['and', 'and_sub_policy', fieldName, 'type'], form);

  // 子策略类型选项：过滤掉 and
  const subTypeOptions = typeOptions.filter((opt) => opt.value !== 'and');

  const renderSubFields = () => {
    if (!subType) return null;

    if (INPUT_NUMBER_TYPES.includes(subType)) {
      const cfg = INPUT_NUMBER_CONFIG[subType];
      return (
        <Form.Item
          label={cfg.label}
          name={[fieldName, ...(cfg.name as string[])]}
          tooltip={cfg.tooltip}
          rules={[{ required: true, message: `请输入${cfg.label}` }]}
          style={{ marginBottom: 0 }}
        >
          <InputNumber style={{ width: '100%' }} min={cfg.min} max={cfg.max} step={cfg.step} placeholder={`请输入${cfg.label}`} />
        </Form.Item>
      );
    }

    if (subType === 'string_attribute') {
      return (
        <>
          <Form.Item
            label='属性名称'
            name={[fieldName, 'string_attribute', 'key']}
            rules={[{ required: true, message: '请选择属性名称' }]}
            style={{ marginBottom: 8 }}
          >
            <Select
              showSearch
              placeholder='请选择属性名称'
              options={tagKeyOptions}
              filterOption={(input, option) => (option?.label as string)?.toLowerCase().includes(input.toLowerCase())}
            />
          </Form.Item>
          <Form.Item
            label='匹配值'
            name={[fieldName, 'string_attribute', 'values']}
            rules={[{ required: true, message: '请输入匹配值' }]}
            style={{ marginBottom: 0 }}
          >
            <Select mode='tags' placeholder='按回车添加匹配值' />
          </Form.Item>
        </>
      );
    }

    if (subType === 'status_code') {
      return (
        <Form.Item
          label='状态码'
          name={[fieldName, 'status_code', 'status_codes']}
          rules={[{ required: true, message: '请输入或选择状态码' }]}
          style={{ marginBottom: 0 }}
        >
          <Select mode='tags' placeholder='请输入状态码，按 Enter 确认' />
        </Form.Item>
      );
    }

    if (subType === 'ottl_condition') {
      return (
        <Form.Item label='Span 条件' style={{ marginBottom: 0 }}>
          <Form.List name={[fieldName, 'ottl_condition', 'span']}>
            {(fields, { add, remove }) => (
              <>
                {fields.map(({ key, name, ...restField }) => (
                  <div key={key} style={{ display: 'flex', alignItems: 'center', width: '100%', marginBottom: 8 }}>
                    <Form.Item {...restField} rules={[{ required: true, message: '请输入Span 条件表达式' }]} style={{ marginBottom: 0, flex: 1 }}>
                      <Input placeholder='请输入Span 条件表达式' allowClear />
                    </Form.Item>
                    {fields.length > 1 && (
                      <MinusCircleOutlined onClick={() => remove(name)} style={{ color: '#ff4d4f', cursor: 'pointer', marginLeft: 10 }} />
                    )}
                  </div>
                ))}
                <Button type='dashed' onClick={() => add()} icon={<PlusOutlined />} style={{ width: '100%' }}>
                  添加Span条件
                </Button>
              </>
            )}
          </Form.List>
        </Form.Item>
      );
    }

    return null;
  };

  return (
    <>
      <Form.Item
        label='策略名称'
        name={[fieldName, 'name']}
        rules={[
          { required: true, message: '请输入子策略名称' },
          { max: 50, message: '最多 50 个字符' },
        ]}
        style={{ marginBottom: 8 }}
      >
        <Input placeholder='请输入子策略名称' allowClear />
      </Form.Item>
      <Form.Item label='策略类型' name={[fieldName, 'type']} rules={[{ required: true, message: '请选择子策略类型' }]} style={{ marginBottom: 8 }}>
        <Select placeholder='请选择子策略类型' options={subTypeOptions} />
      </Form.Item>
      {renderSubFields()}
    </>
  );
}

function StrategyModal({ open, editData, onOk, onCancel, typeOptions, scope = 'service' }: IProps) {
  const [form] = Form.useForm();
  const isEdit = !!editData;
  const [selectedType, setSelectedType] = useState<string | undefined>(undefined);
  const [tagKeyOptions, setTagKeyOptions] = useState<{ label: string; value: string }[]>([]);
  const { commonHeader } = useContext(CommonStateContext);

  // 获取 tag key 列表（string_attribute 类型需要）
  useEffect(() => {
    if (selectedType === 'string_attribute') {
      const params: any = {
        service_name: commonHeader.service_name,
        namespace: commonHeader.namespace,
      };
      if (commonHeader.range) {
        const parseTime = parseRange(commonHeader.range);
        params.start_time = moment(parseTime.start).valueOf();
        params.end_time = moment(parseTime.end).valueOf();
      }
      getTagKeyApi(params).then((res) => {
        const data = res?.data;
        if (Array.isArray(data)) {
          setTagKeyOptions(data.map((e: any) => ({ label: e.name + (e.desc ? `(${e.desc})` : ''), value: e.name })));
        }
      });
    }
  }, [selectedType, commonHeader]);

  useEffect(() => {
    if (open) {
      if (editData) {
        setSelectedType(editData.type);
        form.setFieldsValue({
          ...editData,
          start_date: editData.start_date ? moment(Number(editData.start_date) * 1000) : undefined,
          end_date: editData.end_date ? moment(Number(editData.end_date) * 1000) : undefined,
        });
      } else {
        setSelectedType(undefined);
        form.resetFields();
        if (scope !== 'default') {
          form.setFieldsValue({ start_date: moment() });
        }
      }
    }
  }, [open, editData]);

  const handleTypeChange = (val: string) => {
    setSelectedType(val);
    // 切换类型时清空类型相关字段
    form.setFieldsValue({
      numberValue: undefined,
      attrKey: undefined,
      attrValue: undefined,
      statusCodes: undefined,
      ottlConditions: [{ value: '' }],
    });
  };

  const handleOk = () => {
    form.validateFields().then((values) => {
      const { start_date, end_date } = values;
      onOk({
        ...values,
        scope,
        ...(scope !== 'default'
          ? {
              start_date: start_date ? Number(Math.floor(start_date.valueOf() / 1000)) : undefined,
              end_date: end_date ? Number(Math.floor(end_date.valueOf() / 1000)) : undefined,
            }
          : {}),
      });
    });
  };

  // 渲染类型相关的动态表单字段
  const renderTypeFields = () => {
    if (!selectedType) return null;

    // probabilistic / latency / rate_guarantee → InputNumber
    if (INPUT_NUMBER_TYPES.includes(selectedType)) {
      const cfg = INPUT_NUMBER_CONFIG[selectedType];
      return (
        <Form.Item label={cfg.label} name={cfg.name} tooltip={cfg.tooltip} rules={[{ required: true, message: `请输入${cfg.label}` }]}>
          <InputNumber style={{ width: '100%' }} min={cfg.min} max={cfg.max} step={cfg.step} placeholder={`请输入${cfg.label}`} />
        </Form.Item>
      );
    }

    // string_attribute → 属性名称（Select）+ 匹配值（Input）
    if (selectedType === 'string_attribute') {
      return (
        <>
          <Form.Item label='属性名称' name={['string_attribute', 'key']} rules={[{ required: true, message: '请选择属性名称' }]}>
            <Select
              showSearch
              placeholder='请选择属性名称'
              options={tagKeyOptions}
              filterOption={(input, option) => (option?.label as string)?.toLowerCase().includes(input.toLowerCase())}
            />
          </Form.Item>
          <Form.Item label='匹配值' name={['string_attribute', 'values']} rules={[{ required: true, message: '请输入匹配值' }]}>
            <Select mode='tags' placeholder='按回车添加匹配值'></Select>
          </Form.Item>
        </>
      );
    }

    // status_code → tag 模式的可输入 Select
    if (selectedType === 'status_code') {
      return (
        <Form.Item label='状态码' name={['status_code', 'status_codes']} rules={[{ required: true, message: '请输入或选择状态码' }]}>
          <Select mode='tags' placeholder='请输入状态码，按 Enter 确认' />
        </Form.Item>
      );
    }

    // ottl_condition → 多个可增删的输入框
    if (selectedType === 'ottl_condition') {
      return (
        <Form.Item label='Span 条件'>
          <Form.List name={['ottl_condition', 'span']}>
            {(fields, { add, remove }) => (
              <>
                {fields.map(({ key, name, ...restField }) => (
                  <div key={key} style={{ display: 'flex', alignItems: 'center', width: '100%', marginBottom: 8 }}>
                    <Form.Item
                      {...restField}
                      name={name}
                      rules={[{ required: true, message: '请输入Span 条件表达式' }]}
                      style={{ marginBottom: 0, flex: 1, minWidth: 500 }}
                    >
                      <Input placeholder='请输入Span 条件表达式' allowClear />
                    </Form.Item>
                    {fields.length > 1 && (
                      <MinusCircleOutlined onClick={() => remove(name)} style={{ color: '#ff4d4f', cursor: 'pointer', marginLeft: '10px' }} />
                    )}
                  </div>
                ))}
                <Button type='dashed' onClick={() => add('')} icon={<PlusOutlined />} style={{ width: '100%' }}>
                  添加Span条件
                </Button>
              </>
            )}
          </Form.List>
        </Form.Item>
      );
    }

    // and → 子策略列表
    if (selectedType === 'and') {
      return (
        <Form.Item label='子策略'>
          <Form.List name={['and', 'and_sub_policy']} initialValue={[{}]}>
            {(fields, { add, remove }) => (
              <>
                {fields.map(({ key, name }) => (
                  <Card
                    key={key}
                    size='small'
                    style={{ marginBottom: 12, background: '#fafafa' }}
                    extra={
                      fields.length > 1 ? <MinusCircleOutlined onClick={() => remove(name)} style={{ color: '#ff4d4f', cursor: 'pointer' }} /> : null
                    }
                    title={`子策略 ${name + 1}`}
                  >
                    <SubStrategyItem fieldName={name} typeOptions={typeOptions} tagKeyOptions={tagKeyOptions} form={form} />
                  </Card>
                ))}
                <Button type='dashed' onClick={() => add({})} icon={<PlusOutlined />} style={{ width: '100%' }}>
                  添加子策略
                </Button>
              </>
            )}
          </Form.List>
        </Form.Item>
      );
    }

    return null;
  };

  return (
    <Modal
      title={isEdit ? '编辑策略' : '添加策略'}
      open={open}
      onOk={handleOk}
      onCancel={onCancel}
      okText='确认'
      cancelText='取消'
      width={800}
      destroyOnClose
    >
      <Form form={form} layout='vertical' style={{ marginTop: 16 }}>
        <Form.Item
          label='策略名称'
          name='name'
          rules={[
            { required: true, message: '请输入策略名称' },
            { max: 50, message: '最多 50 个字符' },
          ]}
        >
          <Input placeholder='请输入策略名称' allowClear />
        </Form.Item>

        <Form.Item label='策略类型' name='type' rules={[{ required: true, message: '请选择策略类型' }]}>
          <Select placeholder='请选择策略类型' options={typeOptions} onChange={handleTypeChange} />
        </Form.Item>

        {scope !== 'default' && (
          <Form.Item label='时间限制' style={{ marginBottom: 0 }}>
            <Form.Item
              name='start_date'
              rules={[{ required: true, message: '请选择开始时间' }]}
              style={{ display: 'inline-block', width: 'calc(50% - 8px)', marginRight: 16 }}
            >
              <DatePicker showTime={{ format: 'HH:mm' }} format={DATE_FORMAT} placeholder='请选择开始时间' style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item
              name='end_date'
              tooltip='时间范围不能超过 1 天'
              dependencies={['start_date']}
              rules={[
                { required: true, message: '请选择结束时间' },
                ({ getFieldValue }) => ({
                  validator(_, value) {
                    if (!value) return Promise.resolve();
                    const start = getFieldValue('start_date');
                    if (start && value.diff(start, 'hour') > 24) {
                      return Promise.reject(new Error('时间范围不能超过 1 天'));
                    }
                    if (start && value.isBefore(start)) {
                      return Promise.reject(new Error('结束时间不能早于开始时间'));
                    }
                    return Promise.resolve();
                  },
                }),
              ]}
              style={{ display: 'inline-block', width: 'calc(50% - 8px)' }}
            >
              <DatePicker
                showTime={{ format: 'HH:mm' }}
                format={DATE_FORMAT}
                placeholder='请选择结束时间'
                style={{ width: '100%' }}
                disabledDate={(current) => current && current < moment().startOf('day')}
              />
            </Form.Item>
          </Form.Item>
        )}
        {/* 根据类型动态渲染字段 */}
        {renderTypeFields()}
      </Form>
    </Modal>
  );
}

export default StrategyModal;
