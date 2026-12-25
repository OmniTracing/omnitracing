import RHAvatar from '@/components/Avatar';
import { Input, Row, Col, Button, message, Popconfirm, Switch, Select, Avatar, Tooltip, Modal, Form } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { ProTable } from '@ant-design/pro-components';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { deleteAlertTemplate, getAppListApi, updateApmApplication } from '@/services/alert';
import { getUserProjects } from '@/services/common';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import { CommonStateContext } from '@/App';
import MiniChart from '@/components/MiniChart';
import styles from './index.module.less';
import { getTimeRange } from '@/utils';

interface AppInfo {
  target_id: string;
  alias?: string;
  git_url?: string;
  project_id?: number;
}

const Index: FC = () => {
  const { t } = useTranslation('');
  let history = useHistory();
  const [dataSource, setDataSource] = useState([]);
  const [inputVal, setInputVal] = useState('');
  const [editVisible, setEditVisible] = useState(false);
  const [editingRecord, setEditingRecord] = useState<AppInfo | null>(null);
  const [groupOptions, setGroupOptions] = useState<{ label: string; value: number }[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [editForm] = Form.useForm();
  const actionRef = useRef<any>();
  const { businessGroup, commonHeader, setCommonHeader } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const { namespace, range } = commonHeader;

  const toDetail = (id?: any) => {
    setCommonHeader({
      ...commonHeader,
      service_name: id,
    });
    history.push(`/apm?service_name=${id}`);
  };

  const deleteData = (item) => {
    deleteAlertTemplate({ id: item.id }).then(() => {
      message.success('删除成功');
      actionRef.current?.reloadAndRest();
    });
  };

  const openEditModal = (record: AppInfo) => {
    setEditingRecord(record);
    editForm.setFieldsValue({
      target_id: record.target_id,
      alias: record.alias,
      git_url: record.git_url,
      project_id: record.project_id || groupId,
    });
    setEditVisible(true);
  };

  const fetchGroupOptions = (query?: string) => {
    getUserProjects().then((res) => {
      const list = res?.data || [];
      const filtered = query ? list.filter((item) => item?.name?.includes(query)) : list;
      setGroupOptions(filtered.map((item) => ({ label: item.name, value: item.id })));
    });
  };

  const handleEditSubmit = async () => {
    if (!editingRecord) return;
    const values = await editForm.validateFields();
    setSubmitting(true);
    updateApmApplication({
      target_id: editingRecord.target_id,
      target_type: 'backend',
      alias: values.alias,
      git_url: values.git_url,
      project_id: values.project_id,
    })
      .then(() => {
        message.success('修改成功');
        setEditVisible(false);
        setEditingRecord(null);
        actionRef.current?.reload();
      })
      .finally(() => {
        setSubmitting(false);
      });
  };

  const columns = [
    {
      dataIndex: 'target_id',
      title: '应用名',
      render: (text, record) => (
        <div>
          <a onClick={() => toDetail(text)}>{text}</a>
          <br /> {record.alias}
        </div>
      ),
    },
    {
      title: '语言',
      hideInSearch: true,
      dataIndex: 'language',
    },
    {
      title: '上报状态',
      hideInSearch: true,
      dataIndex: 'probe_status',
      render: (status) => (
        <div className='flex items-center'>
          <span className={`${styles.dot} ${status === 1 ? styles.success : styles.error}`}></span>
          {status ? '正常' : '异常'}
        </div>
      ),
    },
    {
      title: '分钟请求数',
      hideInSearch: true,
      dataIndex: 'request_count_dp',
      render: (_, record) => {
        const processedData = record?.request_count_dp?.map(([timestamp, value]: [number, string]) => [timestamp * 1000, Number(value)]);
        const chartData = {
          name: '分钟请求数',
          data: processedData,
          color: '#1f62e0',
          marker: {
            enabled: false,
          },
        };
        const last = record?.request_count_dp?.[record?.request_count_dp?.length - 1][1] || 0;
        return (
          <div className='flex items-center'>
            <div style={{ width: '100px' }}>
              <MiniChart data={chartData} height={30} />
            </div>
            <span className='ml-[12px]'>{last ? last : ''}</span>
          </div>
        );
      },
    },
    {
      title: '分钟错误数',
      hideInSearch: true,
      dataIndex: 'error_request_dp',
      render: (_, record) => {
        const processedData = record?.error_request_dp?.map(([timestamp, value]: [number, string]) => [timestamp * 1000, Number(value)]) || [];
        const chartData = {
          name: '分钟错误数',
          data: processedData,
          color: '#ff4d4f',
          marker: {
            enabled: false,
          },
        };
        const last = record?.error_request_dp?.[record?.error_request_dp?.length - 1][1] || 0;
        return (
          <div className='flex items-center'>
            <div style={{ width: '100px' }}>
              <MiniChart data={chartData} height={30} />
            </div>
            <span className='ml-[12px]'>{last ? last : ''}</span>
          </div>
        );
      },
    },
    {
      title: '平均响应时间',
      hideInSearch: true,
      dataIndex: 'avg_rt_dp',
      render: (status, record) => {
        const processedData = status?.map(([timestamp, value]: [number, string]) => [timestamp * 1000, Number(value)]) || [];
        const chartData = {
          name: '平均响应时间',
          data: processedData,
          color: '#1f62e0',
          marker: {
            enabled: false,
          },
        };
        const last = record?.avg_rt_dp?.[record?.avg_rt_dp?.length - 1][1] || 0;
        return (
          <div className='flex items-center'>
            <div style={{ width: '100px' }}>
              <MiniChart data={chartData} height={30} />
            </div>
            <span className='ml-[12px]'>{last ? last : ''}ms</span>
          </div>
        );
      },
    },
    {
      title: '开发负责人',
      hideInSearch: true,
      dataIndex: 'dev_users',
      render: (_, record) => (
        <div className={styles.responders}>
          <Avatar.Group maxCount={2} size='small' maxStyle={{ color: '#f56a00', backgroundColor: '#fde3cf' }}>
            {record.dev_users.map((e) => (
              <Tooltip key={e} title={e} placement='top'>
                <RHAvatar id={e} showName={false} />
              </Tooltip>
            ))}
          </Avatar.Group>
        </div>
      ),
    },
    {
      title: '运维负责人',
      hideInSearch: true,
      dataIndex: 'dev_users',
      render: (_, record) => (
        <div className={styles.responders}>
          <Avatar.Group maxCount={2} size='small' maxStyle={{ color: '#f56a00', backgroundColor: '#fde3cf' }}>
            {record.dev_users.map((e) => (
              <Tooltip key={e} title={e} placement='top'>
                <RHAvatar id={e} showName={false} />
              </Tooltip>
            ))}
          </Avatar.Group>
        </div>
      ),
    },
    {
      title: '操作',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => (
        <a
          onClick={() => {
            openEditModal(record);
          }}
        >
          编辑
        </a>
      ),
    },
  ];

  useEffect(() => {
    actionRef.current?.reload();
  }, [groupId, namespace, range]);

  useEffect(() => {
    fetchGroupOptions('');
  }, []);

  return (
    <PageLayout title={t('应用列表')}>
      <div className={styles.container}>
        <ProTable
          rowKey='target_id'
          columns={columns}
          options={false}
          scroll={{ x: '100%' }}
          actionRef={actionRef}
          request={(tablePram) => {
            console.log('tablePram', tablePram);
            const [start, end] = getTimeRange(range);
            return getAppListApi({
              target_id: tablePram.target_id || '',
              project_id: groupId,
              pageNo: tablePram.current || 1,
              limit: tablePram.pageSize || 10,
              namespace: namespace,
              startTime: start,
              endTime: end,
              target_types: 'backend',
            }).then((data) => {
              console.log('data', data);
              return {
                data: data?.data?.list || [],
                success: true,
                total: data?.data?.total || 0,
              };
            });
          }}
          search={{
            labelWidth: 'auto',
            optionRender: (searchConfig, formProps, dom) => {
              return [
                <Button type='primary' icon={<PlusOutlined />} onClick={() => history.push('/access?returnTo=/appList')}>
                  新应用接入
                </Button>,
                ...dom,
              ];
            },
          }}
          pagination={{
            defaultPageSize: 10,
            showSizeChanger: true,
          }}
        />

        <Modal
          title='编辑应用'
          visible={editVisible}
          confirmLoading={submitting}
          onCancel={() => {
            setEditVisible(false);
            setEditingRecord(null);
          }}
          onOk={handleEditSubmit}
          destroyOnClose
        >
          <Form form={editForm} layout='vertical'>
            <Form.Item label='应用名' name='target_id'>
              <Input disabled />
            </Form.Item>
            <Form.Item label='应用别名' name='alias'>
              <Input placeholder='请输入应用别名' />
            </Form.Item>
            <Form.Item label='Git仓库地址' name='git_url'>
              <Input placeholder='请输入 Git 仓库地址' />
            </Form.Item>
            <Form.Item label='归属组别' name='project_id' rules={[{ required: true, message: '请选择归属组别' }]}>
              <Select
                showSearch
                placeholder='请选择归属组别'
                options={groupOptions}
                filterOption={false}
                onSearch={(val) => fetchGroupOptions(val)}
                onFocus={() => fetchGroupOptions('')}
              />
            </Form.Item>
          </Form>
        </Modal>
      </div>
    </PageLayout>
  );
};

export default Index;
