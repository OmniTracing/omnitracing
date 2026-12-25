import { DatePicker, Button, message, Popconfirm, Select } from 'antd';
import { ProTable } from '@ant-design/pro-components';
import React, { useEffect, useState, FC, useRef, useContext, useMemo } from 'react';
import { dutyListApi, dutyDeleteApi } from '@/services/duty';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import { CommonStateContext } from '@/App';
import AddModal from './components/AddModal';
import styles from './index.module.less';

const { RangePicker } = DatePicker;

enum DutyStatus {
  ENABLED = 'enabled',
  DISABLED = 'disabled',
}

const Index: FC = () => {
  const { t } = useTranslation('');
  let history = useHistory();
  const [dataSource, setDataSource] = useState([]);
  const [inputVal, setInputVal] = useState('');
  const actionRef = useRef<any>();
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [modalData, setModalData] = useState({
    visible: false,
    data: null,
  });

  const toDetail = (item?: any) => {
    history.push(`/duty-manage/detail/${item.id}?name=${item.name}`);
  };

  const deleteData = (item) => {
    dutyDeleteApi({ id: item.id }).then(() => {
      message.success('删除成功');
      actionRef.current?.reloadAndRest();
    });
  };

  const onOk = (res) => {
    history.push(`/duty-manage/detail/${res.id}?name=${res.name}`);
    actionRef.current?.reloadAndRest();
    setModalData({ visible: false, data: null });
  };

  const onSettingClose = () => {
    setModalData({ visible: false, data: null });
  };

  const docLink = () => {
    window.open('https://github.com/omnitracing/omnitracing');
  };

  const columns = [
    {
      title: '',
      dataIndex: 'startTime',
      hideInTable: true,
      renderFormItem: () => {
        return (
          <Button style={{ width: 'auto' }} type='link' onClick={docLink}>
            配置文档
          </Button>
        );
      },
    },
    {
      title: '标题',
      hideInSearch: true,
      dataIndex: 'name',
    },
    {
      title: '状态',
      hideInSearch: true,
      dataIndex: 'status',
      render: (_, record) => {
        if (record.status === DutyStatus.ENABLED) {
          return <span className={styles.status}>启用中</span>;
        } else {
          return <span className={styles.status}>已停用</span>;
        }
      },
    },
    {
      title: '操作',
      dataIndex: 'operation',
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

  return (
    <PageLayout title={t('值班管理')}>
      <div className={styles.container}>
        <ProTable
          rowKey='id'
          columns={columns}
          options={false}
          scroll={{ x: '100%' }}
          actionRef={actionRef}
          request={(tablePram) => {
            console.log(tablePram);
            return dutyListApi({
              groupId,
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
                  onClick={() =>
                    setModalData({
                      visible: true,
                      data: null,
                    })
                  }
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
      <AddModal visible={modalData.visible} data={modalData.data} onOk={onOk} onClose={onSettingClose}></AddModal>
    </PageLayout>
  );
};

export default Index;
