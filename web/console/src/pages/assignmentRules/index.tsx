import React, { useEffect, useState, FC, useContext } from 'react';
import { getBaseConfig, getDispatcherList, addDispatcher, updateDispatcher, updateStatus, getStrategyDetail } from '@/services/strategy';
import { CommonStateContext } from '@/App';
import PageLayout from '@/components/pageLayout';
import { Button, Table, Space, Popconfirm, message } from 'antd';
import { PlusOutlined, EditOutlined, DeleteOutlined } from '@ant-design/icons';
import RuleForm from './RuleForm';

const AssignmentRules: FC<{ embedded?: boolean }> = ({ embedded }) => {
  const { businessGroup } = useContext(CommonStateContext);
  const [list, setList] = useState<any[]>([]);
  const [baseConfig, setBaseConfig] = useState<any>({});
  const [drawerVisible, setDrawerVisible] = useState(false);
  const [drawerType, setDrawerType] = useState<'add' | 'modify'>('add');
  const [currentRule, setCurrentRule] = useState<any>({});

  const fetchList = () => {
    if (businessGroup?.ids) {
      getDispatcherList(businessGroup?.ids, 2).then((data) => {
        setList(data || []);
      });
    }
  };

  useEffect(() => {
    getBaseConfig(businessGroup?.ids).then((data) => {
      setBaseConfig(data || {});
    });
  }, [businessGroup?.ids]);

  useEffect(() => {
    fetchList();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [businessGroup?.ids]);

  const handleOk = async (values: any) => {
    try {
      if (drawerType === 'add') {
        await addDispatcher({
          ...values,
          groupId: Number(businessGroup?.ids),
          type: 2,
          status: 2,
        });
        message.success('新增成功');
      } else {
        await updateDispatcher({
          ...currentRule,
          ...values,
          groupId: Number(businessGroup?.ids),
          type: 2,
          status: 2,
        });
        message.success('编辑成功');
      }
      setDrawerVisible(false);
      setCurrentRule({});
      fetchList();
    } catch (err) {
      message.error(JSON.stringify(err));
    }
  };

  const handleDelete = async (strategyId: number) => {
    try {
      await updateStatus({
        strategyId,
        status: 0,
        groupId: Number(businessGroup?.ids),
      });
      message.success('删除成功');
      fetchList();
    } catch (err) {
      message.error(JSON.stringify(err));
    }
  };

  const openAdd = () => {
    setDrawerType('add');
    setCurrentRule({});
    setDrawerVisible(true);
  };

  const openEdit = async (record: any) => {
    setDrawerType('modify');
    if (record?.strategyId) {
      try {
        const data = await getStrategyDetail(record.strategyId);
        const contextMap = data?.contextMap;
        const values = { ...data, ...contextMap };
        if (values?.alertDispatcherUpgradeReqList?.length > 0) {
          values.alertDispatcherUpgradeReqList = values.alertDispatcherUpgradeReqList.map((item: any) => {
            item.groupIdList = item.groupIdList || [];
            item.userIdList = item.userIdList || [];
            item.scheduleIdList = item.scheduleIdList || [];
            return item;
          });
          values.alertDispatcherUpgradeReqList.forEach((item: any) => {
            if (item?.alertChannelList?.length > 0) {
              item.viaPersonal = true;
              item.criticalChannels = item.alertChannelList;
              item.warningChannels = item.alertChannelList;
              item.infoChannels = item.alertChannelList;
              item.viaGroup = false;
              item.groupChatList = [{ channelType: 11 }];
            }
            item.groupChannelType = 11;
          });
        }
        setCurrentRule(values);
      } catch (err) {
        message.error(JSON.stringify(err));
        setCurrentRule(record);
      }
    } else {
      setCurrentRule({});
    }
    setDrawerVisible(true);
  };

  const columns = [
    {
      title: '规则ID',
      dataIndex: 'strategyId',
      width: 90,
    },
    {
      title: '规则名称',
      dataIndex: 'strategyName',
      render: (val: string) => val || '-',
    },
    {
      title: '操作',
      key: 'action',
      width: 140,
      render: (_: any, record: any) => (
        <Space>
          <Button type='link' icon={<EditOutlined />} onClick={() => openEdit(record)}>
            编辑
          </Button>
          <Popconfirm title='确认删除该通知规则？' onConfirm={() => handleDelete(record.strategyId)}>
            <Button type='link' danger icon={<DeleteOutlined />}>
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  const content = (
    <>
      <div style={{ padding: embedded ? 0 : 20 }}>
        <div className='mb-4 flex items-center justify-between'>
          <span className='text-hint'>通知规则用于定义故障的升级分派环节，可在此集中管理后在告警规则中引用。</span>
          <Button type='primary' icon={<PlusOutlined />} onClick={openAdd}>
            新建通知规则
          </Button>
        </div>
        <Table rowKey='strategyId' columns={columns} dataSource={list} pagination={false} />
      </div>
      <RuleForm
        visible={drawerVisible}
        initValue={currentRule}
        type={drawerType}
        baseConfig={baseConfig}
        onOk={handleOk}
        onClose={() => {
          setDrawerVisible(false);
          setCurrentRule({});
        }}
      />
    </>
  );

  if (embedded) {
    return content;
  }

  return <PageLayout title='通知规则'>{content}</PageLayout>;
};

export default AssignmentRules;
