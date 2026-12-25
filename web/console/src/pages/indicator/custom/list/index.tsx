import { Input, Row, Col, Button, message, Popconfirm, Switch, Select, Avatar, Tooltip } from 'antd';
import { ProTable } from '@ant-design/pro-components';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { getIndicatorList, deleteIndicatorLabel, deleteIndicatorGroup, getIndicatorConfig } from '@/services/indicator';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import { CommonStateContext } from '@/App';
import styles from './index.module.less';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import { getServicesByProject } from '@/services/trace';

interface Props {
  source: 'CUSTOM' | 'SYSTEM';
  title: string;
}

const Index = ({ source = 'CUSTOM', title = '自定义指标' }: Props) => {
  const { t } = useTranslation('');
  let history = useHistory();
  const actionRef = useRef<any>();
  const { businessGroup, commonHeader } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const { namespace, range } = commonHeader;
  const [serviceList, setServiceList] = useState([]);
  const [config, setConfig] = useState<any>({});

  const toDetail = (item) => {
    history.push(`/indicator/${source === 'CUSTOM' ? 'custom' : 'system'}/detail/${item.metric_group_id}`);
  };

  const onDelete = (item) => {
    deleteIndicatorGroup(item.metric_group_id).then(() => {
      message.success('删除成功');
      actionRef.current?.reloadAndRest();
    });
  };

  const add = () => {
    history.push(`/indicator/${source === 'CUSTOM' ? 'custom' : 'system'}/create`);
  };

  const preColumns = [
    {
      dataIndex: 'target_id',
      title: '应用名',
      width: 180,
      render: (text, record) => (
        <div>
          <span>{text}</span>
          <br /> {record.alias}
        </div>
      ),
      renderFormItem: () => {
        return <Select placeholder='选择应用' options={serviceList} showSearch />;
      },
    },
  ];

  let columns: any = [
    {
      title: '指标组',
      hideInSearch: true,
      dataIndex: 'metric_group_alias',
      width: 180,
      render: (text, record) => (
        <div>
          <a onClick={() => toDetail(record)}>{text}</a>
        </div>
      ),
    },
    {
      title: '类别',
      hideInTable: source === 'CUSTOM',
      hideInSearch: source === 'CUSTOM',
      dataIndex: 'metric_group_category',
      width: 120,
      formItemProps: {
        name: 'category',
      },
      valueEnum: config?.map?.metricGroupCategoryOptions,
    },
    {
      title: '指标',
      hideInSearch: true,
      dataIndex: 'metric_registry_desc',
    },
    {
      title: '维度',
      hideInSearch: true,
      dataIndex: 'metric_label_desc',
      render: (val) => <div style={{ wordBreak: 'break-all' }}>{val}</div>,
    },
    {
      title: '操作',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => (
        <div>
          <Button type='link' onClick={() => toDetail(record)}>
            编辑
          </Button>
          <Popconfirm title='确定删除该指标组？' onConfirm={() => onDelete(record)}>
            <Button type='link'>删除</Button>
          </Popconfirm>
        </div>
      ),
    },
  ];

  if (source === 'CUSTOM') {
    columns = [...preColumns, ...columns];
  }

  useEffect(() => {
    actionRef.current?.reload();
  }, [groupId, namespace, range]);

  useEffect(() => {
    if (groupId) {
      getServicesByProject({
        project_id: groupId,
      }).then((res) => {
        console.log('getServicesByProject', res);
        let arr = res?.data?.list;
        if (arr) {
          arr = arr.map((e) => {
            return {
              label: e.target_id,
              value: e.target_id,
            };
          });
          console.log('arr', arr);
          setServiceList(arr);
        }
      });
    }
  }, [groupId]);

  useEffect(() => {
    getIndicatorConfig().then((res) => {
      console.log('getIndicatorConfig', res);
      let map = {};
      for (const key in res.dat) {
        map[key] = {};
        res.dat[key].forEach((e) => {
          map[key][e.code] = e.name;
        });
      }
      setConfig({
        option: res.dat,
        map,
      });
    });
  }, []);

  return (
    <PageLayout title={title}>
      <div className={styles.container}>
        <ProTable
          rowKey='metric_group_id'
          columns={columns}
          options={false}
          scroll={{ x: '100%' }}
          actionRef={actionRef}
          request={(tablePram) => {
            console.log('tablePram', tablePram);
            return getIndicatorList({
              targetId: tablePram.target_id || '',
              source,
              ...tablePram,
            }).then((data) => {
              console.log('data', data);
              return {
                data: data?.dat?.list || [],
                success: true,
                total: data?.dat?.total || 0,
              };
            });
          }}
          search={{
            optionRender: (searchConfig, formProps, dom) => {
              return [
                ...dom,
                <Button htmlType='button' type='primary' onClick={() => add()}>
                  新增指标组
                </Button>,
              ];
            },
            labelWidth: 'auto',
          }}
        />
      </div>
    </PageLayout>
  );
};

export default Index;
