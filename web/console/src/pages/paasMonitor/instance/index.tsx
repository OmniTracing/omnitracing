import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import {
  getPaasInstanceApi,
  deletePaasInstanceApi,
  updatePaasInstanceApi,
  getListInstanceTypeApi,
  savePassRelationApi,
} from '@/services/paasMonitor';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { ProTable } from '@ant-design/pro-components';
import { CommonStateContext } from '@/App';
import { EditOutlined, DeleteOutlined } from '@ant-design/icons';
import { Button, message, Tooltip, Switch, Popconfirm, Input, Tabs, Tag, Modal, Empty } from 'antd';
import InstanceModal from './ImportInstance';
import AddApplication from './AddApplication';
import NameSpace from '@/components/NameSpace';
import { useHistory } from 'react-router-dom';
import { updateLocalStorageKey } from '@/utils';
import SecretModal from './SecretModal';

import styles from './index.module.less';

export const TypeNnum = {
  TDSQL: '云数据库TDSQL',
  CDB: '云数据库CDB',
  REDIS: '云数据库Redis',
  ES: '云数据库ES',
};

const arr = [
  { name: '云数据库TDSQL', value: 'TDSQL' },
  { name: '云数据库CDB', value: 'CDB' },
  { name: '云数据库Redis', value: 'REDIS' },
  { name: '云数据库ES', value: 'ES' },
];

type tabItem = {
  name: string;
  count: number;
  type: string;
};

const PaasSecret: FC = () => {
  const { t } = useTranslation('');
  const { businessGroup, commonHeader } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const actionRef = useRef<any>();
  const [addModalOpen, setAddModalOpen] = useState(false);
  const [addAppOpen, setAddAppOpen] = useState(false);
  const [tab, setTab] = useState('');
  const [current, setCurrent] = useState({});
  const [tabArr, setTabArr] = useState<tabItem[]>([]);
  const [namespace, setNamespace] = useState('');
  const [curSecret, setCurSecret] = useState({});
  const [secretOpen, setSecretOpen] = useState(false);
  const [upApp, setUpApp] = useState([]);
  const [upOpen, setUpOpen] = useState(false);
  const history = useHistory();

  useEffect(() => {
    if (!namespace) {
      return;
    }
    getTab();
    actionRef.current?.reload();
  }, [namespace, groupId]);

  useEffect(() => {
    if (commonHeader?.namespace) {
      setNamespace(commonHeader?.namespace);
    }
  }, [commonHeader]);

  const getTab = () => {
    getListInstanceTypeApi({ groupId, env: namespace }).then((res) => {
      setTabArr(res);
      setTab(res[0].type);
    });
  };

  const toChart = (record: any) => {
    history.push(`/paas/chart?instanceId=${record.instanceId}`);
  };

  const columns = [
    {
      dataIndex: 'instanceId',
      title: '实例ID',
      hideInSearch: true,
      render: (_, record) => (
        <Button type='link' onClick={() => toChart(record)}>
          {record.instanceId}
        </Button>
      ),
    },
    {
      dataIndex: 'instanceId',
      title: '实例名称',
      hideInSearch: true,
      render: (_, record) => <div>{record.name}</div>,
    },
    {
      dataIndex: 'secretKey',
      title: 'IP 端口',
      hideInSearch: true,
      render: (_, record) => (
        <div>
          {record.ip}:{record.port}
        </div>
      ),
    },

    {
      dataIndex: 'ip',
      hideInTable: true,
      renderFormItem: () => {
        return <Input placeholder='请输入ip' />;
      },
    },
    {
      dataIndex: 'status',
      title: '状态',
      hideInSearch: true,
      render: (data) => <div>{data === 'enabled' ? '开启' : '关闭'}</div>,
    },
    {
      dataIndex: 'region',
      title: '可用区',
      hideInSearch: true,
    },
    {
      dataIndex: 'serviceList',
      title: '关联应用',
      width: 300,
      hideInSearch: true,
      render: (_, record) => (
        <div>
          {record.serviceList?.map((e) => (
            <Tag key={e}>{e}</Tag>
          ))}
        </div>
      ),
    },
    {
      dataIndex: 'topologyServiceList',
      title: '拓扑服务',
      hideInSearch: true,
      render: (_, record) => (
        <div>
          <a
            onClick={() => {
              setUpApp(record?.topologyServiceList || []);
              setUpOpen(true);
            }}
          >
            查看（{record?.topologyServiceList?.length || 0}）
          </a>
        </div>
      ),
    },
    {
      dataIndex: 'secretStatus',
      title: '秘钥是否可用',
      hideInSearch: true,
      width: 120,
      render: (data) => <div>{data === 'enabled' ? '可用' : '不可用'}</div>,
    },
    {
      title: '操作',
      dataIndex: 'startTime',
      width: 250,
      hideInSearch: true,
      render: (_, record) => (
        <div className='flex items-center justify-between'>
          <Tooltip title={record.status === 'enabled' ? '关闭' : '开启'}>
            <Switch checked={record.status === 'enabled' ? true : false} onChange={(checked) => switchStatus(checked, record.id)} />
          </Tooltip>
          <a
            onClick={() => {
              setCurrent(record);
              setAddAppOpen(true);
            }}
          >
            关联应用
          </a>
          <a
            onClick={() => {
              setCurSecret(record);
              setSecretOpen(true);
            }}
          >
            替换秘钥
          </a>
          <Popconfirm title='确定删除该条实例吗？' onConfirm={() => deleteData(record.id)} okText='是' cancelText='否'>
            <DeleteOutlined className={styles.delete} />
          </Popconfirm>
        </div>
      ),
    },
  ];

  const switchStatus = async (checked: boolean, id: string) => {
    await updatePaasInstanceApi({
      id,
      status: checked ? 'enabled' : 'disabled',
    });
    actionRef.current?.reload();
  };

  const deleteData = (id: number) => {
    deletePaasInstanceApi({ id }).then(() => {
      message.success('删除成功');
      actionRef.current?.reload();
    });
  };

  const request = (_params: any) => {
    // 表单搜索项会从 params 传入，传递给后端接口。
    const param = {
      groupId: groupId,
      pageNo: _params.current,
      pageSize: _params.pageSize,
      type: tab,
      env: namespace,
      ..._params,
    };

    return getPaasInstanceApi(param).then((data) => {
      return {
        data: data?.items || [],
        success: true,
        total: data?.total || 0,
      };
    });
  };

  const addOk = () => {
    getTab();
    actionRef.current?.reload();
    setAddModalOpen(false);
  };

  const onCancel = () => {
    setAddModalOpen(false);
  };

  const addAppOk = (params) => {
    savePassRelationApi(params).then(() => {
      message.success('关联成功');
      actionRef.current?.reload();
      setAddAppOpen(false);
    });
  };

  const onSecretCancel = () => {
    setSecretOpen(false);
  };

  const onSecretOk = () => {
    setSecretOpen(false);
  };

  const TableContent = useMemo(() => {
    return (
      <ProTable
        rowKey='id'
        actionRef={actionRef}
        columns={columns}
        scroll={{ x: '100%' }}
        request={request}
        options={false}
        pagination={{
          defaultPageSize: 10,
        }}
        form={{
          labelAlign: 'left',
          labelWidth: 50,
        }}
        search={{
          optionRender: (searchConfig, formProps, dom) => {
            return [
              ...dom,
              <Button
                type='primary'
                key='create'
                onClick={() => {
                  setAddModalOpen(true);
                }}
              >
                导入实例
              </Button>,
            ];
          },
        }}
      />
    );
  }, [tab, namespace, groupId]);

  const Label = ({ item }) => (
    <div>
      <span className='mr-2'>{item.name}</span>
      <span className={styles.tag}>{item.count}</span>
    </div>
  );

  const itemClick = ({ key }) => {
    updateLocalStorageKey('traceHeader', 'namespace', key);
    setNamespace(key);
  };

  return (
    <PageLayout title={t('实例接入')}>
      <div className={styles.container}>
        <div className={styles.content}>
          <Tabs
            items={tabArr.map((item) => {
              return {
                label: <Label item={item} />,
                key: item.type,
                children: TableContent,
              };
            })}
            onChange={(val) => {
              setTab(val);
            }}
          />
        </div>
      </div>
      {addModalOpen && (
        <InstanceModal namespace={namespace} typeArr={tabArr} groupId={groupId} open={addModalOpen} onCancel={onCancel} onOk={addOk} />
      )}
      <AddApplication
        namespace={namespace}
        groupId={groupId}
        open={addAppOpen}
        instance={current}
        onOk={addAppOk}
        onCancel={() => setAddAppOpen(false)}
      />
      <SecretModal groupId={groupId} open={secretOpen} onCancel={onSecretCancel} onOk={onSecretOk} initialValues={curSecret} />
      <Modal title='拓扑服务' open={upOpen} footer={null} onCancel={() => setUpOpen(false)}>
        <div style={{ height: '300px' }}>
          {upApp.map((item) => (
            <Tag key={item} className='mb-[6px]'>
              {item}
            </Tag>
          ))}
          {!upApp?.length && <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} />}
        </div>
      </Modal>
    </PageLayout>
  );
};

export default PaasSecret;
