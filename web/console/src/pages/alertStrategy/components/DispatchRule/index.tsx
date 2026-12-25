import React, { useEffect, useState, FC, useRef, useContext, useCallback } from 'react';
import { getDispatcherList, getBaseConfig, updateStatus, getStrategyDetail, updateOrderNoApi } from '@/services/strategy';
import { getLabelKeys } from '@/services/common';
import { ProList } from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import StrategyForm from './StrategyForm';
import { useTranslation } from 'react-i18next';
import { message, Space, Tooltip } from 'antd';
import { CommonStateContext } from '@/App';
import { PlusOutlined, UnorderedListOutlined } from '@ant-design/icons';
import moment from 'moment';
import { DndContext } from '@dnd-kit/core';
import { arrayMove, SortableContext, useSortable, rectSortingStrategy } from '@dnd-kit/sortable';
import { restrictToParentElement } from '@dnd-kit/modifiers';
import Drag from './Drag';
import { useLocation } from 'react-router-dom';

const getErrorMessage = (err: any) => {
  if (typeof err === 'string') return err;
  if (err?.message) return err.message;
  if (err?.msg) return err.msg;
  if (err?.response?.data?.msg) return err.response.data.msg;
  try {
    return JSON.stringify(err);
  } catch (e) {
    return '操作失败';
  }
};

const AlertStrategy: FC = () => {
  const { t } = useTranslation('AlertCurEvents');
  const [list, setList] = useState<any[]>([]);
  const [labelKyes, setLabelKyes] = useState<any[]>([]);
  const [baseConfig, setBaseConfig] = useState<any>({
    userList: [],
    templateList: [],
    userGroupList: [],
    alertChannelList: [],
    operateList: [],
    dutyScheduleList: [],
    singleChannelList: [],
    groupChannelList: [],
  });
  const actionRef = useRef<ActionType>();
  const [modalVisible, setModalVisible] = useState(false);
  const [templateValues, setTemplateValues] = useState<any>({});
  const [type, setType] = useState<'add' | 'modify'>('add');
  const [trigger, setTrigger] = useState<number>(0); // 触发更新
  const { businessGroup } = useContext(CommonStateContext);
  const location = useLocation();
  const lastAutoOpenedStrategyIdRef = useRef<number | null>(null);

  const openStrategyDetail = useCallback(async (strategyId: number) => {
    if (!strategyId) return;

    try {
      const data = await getStrategyDetail(strategyId);
      const contextMap = data?.contextMap; // 前端自定义参数
      const values = {
        ...data,
        ...contextMap,
        dayOfWeekEditItemList: Array.isArray(data?.dayOfWeekEditItemList) ? data.dayOfWeekEditItemList : [],
        alertDispatcherUpgradeReqList: Array.isArray(data?.alertDispatcherUpgradeReqList) ? data.alertDispatcherUpgradeReqList : [],
      };
      if (values.dayOfWeekEditItemList.length > 0) {
        values.dayOfWeekEditItemList = values.dayOfWeekEditItemList.map((item: any) => {
          item.timePicker = [moment(item.beginTime, 'HH:mm'), moment(item.endTime, 'HH:mm')];
          return item;
        });
      }
      if (values.alertDispatcherUpgradeReqList.length > 0) {
        values.alertDispatcherUpgradeReqList = values.alertDispatcherUpgradeReqList.map((item: any) => {
          item.groupIdList = item.groupIdList || [];
          item.userIdList = item.userIdList || [];
          item.scheduleIdList = item.scheduleIdList || [];
          item.groupChatList = Array.isArray(item.groupChatList) && item.groupChatList.length > 0 ? item.groupChatList : [{ channelType: 11 }];
          return item;
        });
        values.alertDispatcherUpgradeReqList.forEach((item: any) => {
          if (Array.isArray(item?.alertChannelList) && item.alertChannelList.length > 0) {
            item.viaPersonal = true;
            item.criticalChannels = item.alertChannelList;
            item.warningChannels = item.alertChannelList;
            item.infoChannels = item.alertChannelList;
            item.viaGroup = false;
          }
          item.groupChannelType = item.groupChannelType || 11;
          item.viaPersonal = Boolean(item.viaPersonal);
          item.viaGroup = Boolean(item.viaGroup);
        });
      }

      setTemplateValues(values);
      setType('modify');
      setModalVisible(true);
    } catch (err) {
      message.error(getErrorMessage(err));
    }
  }, []);

  useEffect(() => {
    if (businessGroup?.ids) {
      getDispatcherList(businessGroup?.ids, 1).then((data) => {
        setList(data || []);
      });
    }
  }, [trigger, businessGroup?.ids]);

  useEffect(() => {
    getLabelKeys().then((res) => {
      setLabelKyes(res);
    });
  }, []);

  useEffect(() => {
    getBaseConfig(businessGroup?.ids).then((data) => {
      setBaseConfig({
        userList: data?.userList || [],
        templateList: data?.templateList || [],
        userGroupList: data?.userGroupList || [],
        alertChannelList: data?.alertChannelList || [],
        operateList: data?.operateList || [],
        dutyScheduleList: data?.dutyScheduleList || [],
        singleChannelList: data?.singleChannelList || [],
        groupChannelList: data?.groupChannelList || [],
      });
    });
  }, [businessGroup?.ids]);

  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const strategyIdStr = params.get('strategyId') || params.get('escalateRuleId');
    const strategyId = Number(strategyIdStr);

    if (!Number.isFinite(strategyId) || strategyId <= 0) return;
    if (lastAutoOpenedStrategyIdRef.current === strategyId) return;

    lastAutoOpenedStrategyIdRef.current = strategyId;
    openStrategyDetail(strategyId);
  }, [location.search, openStrategyDetail]);

  const updateStrategyStatus = async (strategyId: number, status: 0 | 1 | 2) => {
    try {
      await updateStatus({
        strategyId,
        status,
        groupId: Number(businessGroup?.ids),
      });
      const map = {
        0: '删除成功',
        1: '关闭成功',
        2: '开启成功',
      };
      message.success(map[status]);
      setTrigger((prev) => prev + 1);
    } catch (err) {
      message.error(getErrorMessage(err));
    }
  };

  const updateOrderNo = (arr) => {
    const ids = arr.map((d) => d.strategyId);
    updateOrderNoApi({ strategyIdList: ids, groupId: Number(businessGroup?.ids) }).then(() => {
      message.success('排序更新成功');
    });
  };

  const dragEndEvent = (event: any) => {
    const { active, over } = event;

    if (active.id !== over.id) {
      setList((items) => {
        const arr = items.map((d) => d.strategyId);
        const oldIndex = arr.indexOf(active.id);
        const newIndex = arr.indexOf(over.id);

        console.log(arr, oldIndex, newIndex);
        const newArr = arrayMove(items, oldIndex, newIndex);
        updateOrderNo(newArr);
        return newArr;
      });
    }
  };

  return (
    <div style={{ maxHeight: 'calc(-180px + 100vh)', overflowY: 'scroll' }}>
      <div className='mb-2'>
        故障将按顺序依次匹配策略，匹配到即终止。您可以拖拽策略
        <UnorderedListOutlined className='mx-1' />
        进行排序。
      </div>
      <div className='grid grid-cols-2 gap-4 2xl:grid-cols-3'>
        <DndContext onDragEnd={dragEndEvent} modifiers={[restrictToParentElement]}>
          <SortableContext items={list.map((d) => d.strategyId)} strategy={rectSortingStrategy}>
            {(list || []).map((item, index) => {
              return (
                <Drag
                  id={item.strategyId}
                  key={item.strategyId}
                  item={item}
                  index={index}
                  updateStrategyStatus={updateStrategyStatus}
                  onClick={async (e) => {
                    console.log('测试');
                    if (item?.strategyId) {
                      openStrategyDetail(item.strategyId);
                    } else {
                      // 新增
                      setType('add');
                      setModalVisible(true);
                    }
                  }}
                ></Drag>
              );
            })}
          </SortableContext>
        </DndContext>

        <div
          onClick={() => {
            setType('add');
            setModalVisible(true);
          }}
          className='group relative flex min-h-[113px] cursor-pointer items-center justify-center overflow-hidden rounded border border-dashed border-fc-400 px-4 py-2 text-l1 text-hint transition hover:border-primary hover:shadow'
        >
          <Space>
            <PlusOutlined />
            <span style={{ fontSize: '14px' }}>新增一条规则</span>
          </Space>
        </div>
      </div>
      <StrategyForm
        initValue={templateValues}
        visible={modalVisible}
        type={type}
        baseConfig={baseConfig}
        // labelKeys={labelKyes}
        // groupId={businessGroup?.ids}
        onOk={() => {
          setModalVisible(false);
          setTemplateValues({});
          setTrigger((prev) => prev + 1);
        }}
        onClose={() => {
          setTemplateValues({});
          setModalVisible(false);
        }}
      />
    </div>
  );
};

export default AlertStrategy;
