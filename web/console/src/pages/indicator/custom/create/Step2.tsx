import { ModalForm, ProFormCascader, ProFormSelect, ProFormSwitch, ProFormText, ProTable } from '@ant-design/pro-components';
import { Button, Form, Input, InputNumber, Popconfirm, Table } from 'antd';
import React, { useState, forwardRef, useImperativeHandle, useMemo, useEffect } from 'react';
import { getMetricListApi } from '@/services/indicator';
import NumberSwitch from './NumberSwitch';
import { SOURCEMAP, METRICTYPEMAP, getUnitValues } from './config';

interface Step2Props {
  current: number;
  config: any;
  formData: any;
}

interface TableListProps {
  data: any[];
  config: any;
  canEdit?: boolean;
  onEdit?: (record: any) => void;
  onDelete?: (record: any) => void;
}

export const TableList = ({ data, canEdit = true, onEdit, onDelete, config }: TableListProps) => {
  let columns: any = [
    {
      title: '指标名',
      dataIndex: 'metric_alias',
      key: 'metric_alias',
    },
    {
      title: '上报指标',
      dataIndex: 'metric_key',
      key: 'metric_key',
      render: (val) => <span>{val || '-'}</span>,
    },
    {
      title: '指标类型',
      dataIndex: 'metric_type',
      key: 'metric_type',
      render: (val) => <span>{METRICTYPEMAP[val]}</span>,
    },
    {
      title: '单位',
      dataIndex: 'unit',
      key: 'unit',
      render: (val) => <span>{config?.map?.unitOptions[val]}</span>,
    },
    {
      title: '数据类型',
      dataIndex: 'data_type',
      key: 'data_type',
      render: (val) => <span>{config?.map?.metricDataType[val] || '-'}</span>,
    },
    {
      title: '计算方式',
      dataIndex: 'compute_type',
      key: 'compute_type',
      render: (_, record) => {
        if (record.metric_type === 'SIMPLE') {
          return config?.map?.metricComputeType[record.compute_type];
        } else {
          return record.composite_metric_expression || '-';
        }
      },
    },
    {
      title: '聚合计算',
      dataIndex: 'group_type',
      key: 'group_type',
      render: (val) => <span>{config?.map?.groupType[val] || '-'}</span>,
    },
    {
      title: '指标来源',
      dataIndex: 'source',
      key: 'source',
      render: (val) => <span>{SOURCEMAP[val]}</span>,
    },
    {
      title: '是否展示',
      dataIndex: 'display',
      key: 'display',
      render: (val) => <span>{val ? '是' : '否'}</span>,
    },
  ];

  let oper = [
    {
      title: '操作',
      dataIndex: 'oper',
      key: 'oper',
      render: (_, record) => (
        <div>
          <Button type='link' onClick={() => onEdit?.(record)}>
            编辑
          </Button>
          <Popconfirm title='确定删除该指标？' onConfirm={() => onDelete?.(record)}>
            <Button type='link'>删除</Button>
          </Popconfirm>
        </div>
      ),
    },
  ];

  if (canEdit) {
    columns = [...columns, ...oper];
  }

  return <Table rowKey='metric_alias' dataSource={data} columns={columns} pagination={false}></Table>;
};

const Step2 = forwardRef((props: Step2Props, ref) => {
  const { current, config, formData } = props;
  const [modalOpen, setModalOpen] = useState(false);
  const [type, setType] = useState<'add' | 'edit'>('add');
  const [metricList, setMetricList] = useState<any>([]);
  const [curMetric, setCurMetric] = useState<any>({});
  const [metricKeyList, setMetricKeyList] = useState([]);
  const [form] = Form.useForm();
  const compute_type = Form.useWatch('compute_type', form);
  const data_type = Form.useWatch('data_type', form);

  console.log('config', config);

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

  useImperativeHandle(ref, () => ({
    next: () => {
      return metricList;
    },
  }));

  const addMetric = () => {
    setType('add');
    setModalOpen(true);
    form.resetFields();
  };

  const deleteMetric = (record) => {
    setMetricList((val) => val.filter((item) => item.metric_key !== record.metric_key));
  };

  const editMetric = (record) => {
    setType('edit');
    setModalOpen(true);
    let params = { ...record };
    params.unit = getUnitValues(config?.option?.unitOptions, params.unit);
    form.setFieldsValue(params);
    setCurMetric(params);
  };

  const onFinish = async (values) => {
    let params = {
      ...values,
    };
    params.source = config?.source;
    params.metric_type = 'SIMPLE';
    params.unit = params.unit[params.unit.length - 1];
    if (type === 'add') {
      setMetricList((val) => [...val, params]);
    } else {
      setMetricList((val) => val.map((item) => (item.metric_key === curMetric.metric_key ? params : item)));
    }
    return true;
  };

  useEffect(() => {
    form.setFieldValue('compute_type', '');
    console.log('data_type', data_type);
    if (data_type === 'GAUGE') {
      form.setFieldValue('compute_type', 'ORIGIN');
    }
    if (data_type === 'HISTOGRAM') {
      form.setFieldValue('compute_type', 'QUANTILE');
    }
  }, [data_type]);

  useEffect(() => {
    if (current === 1) {
      getMetricListApi({
        target_id: formData.target_id,
        source: config.source,
      }).then((res) => {
        console.log('res', res);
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
  }, [formData]);

  return (
    <div style={{ display: current === 1 ? 'block' : 'none' }}>
      <div className='flex pb-[10px]'>
        <Button type='primary' className='mr-[10px]' onClick={addMetric}>
          新增简单指标
        </Button>
      </div>
      <TableList data={metricList} config={config} onDelete={deleteMetric} onEdit={editMetric}></TableList>
      <ModalForm
        initialValues={{ display: 1 }}
        form={form}
        title='新增指标'
        onFinish={onFinish}
        onOpenChange={setModalOpen}
        layout='horizontal'
        labelCol={{ span: '3' }}
        open={modalOpen}
      >
        <ProFormSelect label='指标' name='metric_key' showSearch rules={[{ required: true }]} options={metricKeyList}></ProFormSelect>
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
        <ProFormSelect
          label='数据类型'
          name='data_type'
          rules={[{ required: true }]}
          options={config?.option?.metricDataType}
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
        <Form.Item label='是否展示' name='display'>
          <NumberSwitch />
        </Form.Item>
      </ModalForm>
    </div>
  );
});

export default Step2;
