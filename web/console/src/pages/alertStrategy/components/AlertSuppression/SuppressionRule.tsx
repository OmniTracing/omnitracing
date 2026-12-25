import { message } from 'antd';
import React, { FC, useContext, useState } from 'react';
import SuppressionRuleDrawer from './SuppressionRuleDrawer';
import { useRequest } from 'ahooks';
import { deleteInhibit, disableInhibit, enableInhibit, getInhibitList } from '@/services/alertSuppression';
import { CommonStateContext } from '@/App';
import List from '../Card';

// 告警聚合组件
const SuppressionRule: FC = () => {
  const [drawerVisible, setDrawerVisible] = React.useState(false);
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const { data, run } = useRequest(() => getInhibitList(groupId));
  const [ruleRow, setRuleRow] = useState(null);

  const disableFc = async (id) => {
    await disableInhibit(id);
    message.success('关闭成功');
    run();
  };

  const deleteFc = async (id) => {
    await deleteInhibit(id);
    message.success('删除成功');
    run();
  };

  const enableFc = async (id) => {
    await enableInhibit(id);
    message.success('开启成功');
    run();
  };

  const rowClick = (item) => {
    setRuleRow(item);
    setTimeout(() => {
      setDrawerVisible(true);
    }, 16);
  };

  const addFc = () => {
    setDrawerVisible(true);
  };

  return (
    <div>
      <List data={data} disableFc={disableFc} deleteFc={deleteFc} enableFc={enableFc} rowClick={rowClick} addFc={addFc}></List>

      {drawerVisible ? (
        <SuppressionRuleDrawer
          visible={drawerVisible}
          initValue={ruleRow}
          onClose={() => {
            setDrawerVisible(false);
            setRuleRow(null);
            run();
          }}
          onOk={() => {
            setDrawerVisible(false);
            setRuleRow(null);
            run();
          }}
        ></SuppressionRuleDrawer>
      ) : null}
    </div>
  );
};

export default SuppressionRule;
