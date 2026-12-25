import { PlusOutlined } from '@ant-design/icons';
import { message } from 'antd';
import React, { useState, useEffect, useContext, FC } from 'react';
import MuteRuleDrawer from './MuteRuleDrawer';
import List from '../Card';
import { getSilenceRuleList, deleteSilenceRule, disableSilenceRule, enableSilenceRule } from '@/services/alertSuppression';
import { CommonStateContext } from '@/App';
import moment from 'moment';

// 告警聚合组件
const MuteRule: FC = () => {
  const [drawerVisible, setDrawerVisible] = React.useState(false);
  const [data, setData] = useState<any>([]);
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [initValue, setInitValue] = useState({});

  useEffect(() => {
    getList();
  }, []);

  const getList = () => {
    getSilenceRuleList(groupId).then((res) => {
      console.log('res', res);
      setData(res);
    });
  };

  const disableFc = async (id) => {
    await disableSilenceRule(id);
    message.success('关闭成功');
    getList();
  };

  const deleteFc = async (id) => {
    await deleteSilenceRule(id);
    message.success('删除成功');
    getList();
  };

  const enableFc = async (id) => {
    await enableSilenceRule(id);
    message.success('开启成功');
    getList();
  };

  const rowClick = (item) => {
    const copy = { ...item };
    copy.time = [moment.unix(item.startTime), moment.unix(item.endTime)];
    copy.periodWindow.forEach((e) => {
      e.timePicker = [moment(e.start, 'HH:mm'), moment(e.end, 'HH:mm')];
    });

    setInitValue(copy);
    setDrawerVisible(true);
  };

  const addFc = () => {
    setInitValue({});
    setDrawerVisible(true);
  };

  return (
    <div>
      <List data={data} disableFc={disableFc} deleteFc={deleteFc} enableFc={enableFc} rowClick={rowClick} addFc={addFc} showEffective></List>
      <MuteRuleDrawer
        initValue={initValue}
        visible={drawerVisible}
        onClose={() => {
          setDrawerVisible(false);
        }}
        onOk={() => {
          getList();
          setDrawerVisible(false);
        }}
      ></MuteRuleDrawer>
    </div>
  );
};

export default MuteRule;
