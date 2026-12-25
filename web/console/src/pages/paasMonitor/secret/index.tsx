import React, { useEffect, useState, FC, useRef, useContext } from 'react';
import { getPaasKeyApi, deletePaasKeyApi } from '@/services/paasMonitor';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { ProTable } from '@ant-design/pro-components';
import { CommonStateContext } from '@/App';
import { EditOutlined, DeleteOutlined } from '@ant-design/icons';
import { Button, message, Tooltip } from 'antd';
import AddModal from './AddModal';

import styles from './index.module.less';

const PaasSecret: FC = () => {
  const { t } = useTranslation('');
  const [list, setList] = useState<any[]>([]);
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const actionRef = useRef<any>();
  const [addModalOpen, setAddModalOpen] = useState(false);
  const [curEdit, setCurEdit] = useState(null);

  const columns = [
    {
      dataIndex: 'secretId',
      title: 'SecretId ',
      hideInSearch: true,
    },
    {
      dataIndex: 'secretKey',
      title: 'secretKey ',
      hideInSearch: true,
    },
    {
      title: '操作',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => (
        <div>
          <Tooltip title='编辑'>
            <EditOutlined className={styles.edit} onClick={() => edit(record)} />
          </Tooltip>
          <Tooltip title='删除'>
            <DeleteOutlined className={styles.delete} onClick={() => deleteData(record.id)} />
          </Tooltip>
        </div>
      ),
    },
  ];

  const edit = (record) => {
    setCurEdit(record);
    setAddModalOpen(true);
  };

  const deleteData = (id: number) => {
    deletePaasKeyApi({ id }).then(() => {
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
    };

    return getPaasKeyApi(param).then((data) => {
      return {
        data: data?.items || [],
        success: true,
        total: data?.total || 0,
      };
    });
  };

  const addOk = () => {
    actionRef.current?.reload();
    setAddModalOpen(false);
  };

  const onCancel = () => {
    setCurEdit(null);
    setAddModalOpen(false);
  };

  return (
    <PageLayout title={t('秘钥管理')}>
      <div className={styles.container}>
        <ProTable
          rowKey='id'
          actionRef={actionRef}
          columns={columns}
          scroll={{ x: '100%' }}
          search={false}
          request={request}
          options={false}
          pagination={{
            defaultPageSize: 10,
          }}
          toolBarRender={() => [
            <Button
              type='primary'
              key='create'
              onClick={() => {
                setAddModalOpen(true);
                setCurEdit(null);
              }}
            >
              新增秘钥
            </Button>,
          ]}
        />
      </div>
      <AddModal groupId={groupId} open={addModalOpen} onCancel={onCancel} onOk={addOk} initialValues={curEdit} />
    </PageLayout>
  );
};

export default PaasSecret;
