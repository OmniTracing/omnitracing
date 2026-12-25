import { Input, Row, Col, Button, message, Popconfirm, Switch, Select } from 'antd';
import { ProTable } from '@ant-design/pro-components';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { alertTemplateList, deleteAlertTemplate } from '@/services/alert';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import { CommonStateContext } from '@/App';
import styles from './index.module.less';
import AddModal from './AddModal';

const Index: FC = () => {
  const { t } = useTranslation('');
  let history = useHistory();
  const actionRef = useRef<any>();
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [addVisible, setAddVisible] = useState(false);

  const toDetail = (item?: any) => {
    if (item) {
      history.push(`/alert-template/add?id=${item.id}&type=${item.editType}`);
    } else {
      history.push(`/alert-template/add`);
    }
  };

  const deleteData = (item) => {
    deleteAlertTemplate({ id: item.id }).then(() => {
      message.success('删除成功');
      actionRef.current?.reloadAndRest();
    });
  };

  const columns = [
    {
      dataIndex: 'queryType',
      hideInTable: true,
      renderFormItem: () => {
        return (
          <Select
            defaultValue='1'
            options={[
              {
                value: '1',
                label: '全部',
              },
              {
                value: '2',
                label: '我创建的',
              },
            ]}
          />
        );
      },
    },
    {
      dataIndex: 'templateName',
      title: '模板标题',
    },
    {
      title: '使用次数',
      hideInSearch: true,
      dataIndex: 'useCount',
    },
    {
      title: '描述',
      hideInSearch: true,
      dataIndex: 'remark',
    },
    {
      title: '更新人',
      hideInSearch: true,
      dataIndex: 'updateBy',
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
          <Popconfirm title='确定删除该数据?' onConfirm={() => deleteData(record)} okText='确定' cancelText='取消'>
            <Button type='link'>删除</Button>
          </Popconfirm>
        </div>
      ),
    },
  ];

  useEffect(() => {
    actionRef.current?.reloadAndRest();
  }, [groupId]);

  return (
    <PageLayout title={t('通知模板')}>
      <div className={styles.container}>
        <ProTable
          rowKey='id'
          columns={columns}
          options={false}
          scroll={{ x: '100%' }}
          actionRef={actionRef}
          request={(tablePram) => {
            return alertTemplateList({
              templateName: tablePram.templateName || '',
              queryType: tablePram.queryType || '',
              pageNo: tablePram.current || 1,
              pageSize: tablePram.pageSize || 10,
            }).then((data) => {
              return {
                data: data?.items || [],
                success: true,
                total: data?.total || 0,
              };
            });
          }}
          search={{
            optionRender: (searchConfig, formProps, dom) => {
              return [
                ...dom,
                <Button
                  htmlType='button'
                  type='primary'
                  onClick={() => {
                    setAddVisible(true);
                  }}
                >
                  新增
                </Button>,
              ];
            },
          }}
          pagination={{
            defaultPageSize: 10,
          }}
        />
      </div>
      <AddModal
        visible={addVisible}
        onOk={() => {
          setAddVisible(false);
        }}
        onCancel={() => {
          setAddVisible(false);
        }}
      />
    </PageLayout>
  );
};

export default Index;
