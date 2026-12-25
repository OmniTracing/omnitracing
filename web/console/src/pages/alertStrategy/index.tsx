import React, { useEffect, useState, FC, useRef, useContext } from 'react';
import { getDispatcherList, getBaseConfig, updateStatus, getStrategyDetail } from '@/services/strategy';
import { ProList } from '@ant-design/pro-components';
import type { ActionType } from '@ant-design/pro-components';
import PageLayout from '@/components/pageLayout';
import BusinessGroup from '@/components/BusinessGroup';
import DispatchRule from './components/DispatchRule';
import { useTranslation } from 'react-i18next';
import { Tabs } from 'antd';
import styles from './index.module.less';
import AlertSuppression from './components/AlertSuppression';
import { CommonStateContext } from '@/App';

const AlertStrategy: FC = () => {
  const { t } = useTranslation('');
  const [list, setList] = useState<any[]>([]);
  const [baseConfig, setBaseConfig] = useState<any>({
    userList: [],
    templateList: [],
    userGroupList: [],
    alertChannelList: [],
  });
  const actionRef = useRef<ActionType>();
  const [modalVisible, setModalVisible] = useState(false);
  const [templateValues, setTemplateValues] = useState<any>({});
  const [type, setType] = useState<'add' | 'modify'>('add');
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;

  return (
    <PageLayout title={t('告警治理')}>
      <div className={styles.container}>
        {/* <BusinessGroup /> */}
        <div style={{ flex: 1, padding: '20px' }}>
          <Tabs defaultActiveKey='1'>
            <Tabs.TabPane tab='分派策略' key='1'>
              <DispatchRule />
            </Tabs.TabPane>
            <Tabs.TabPane tab='降噪配置' key='2'>
              <AlertSuppression key={groupId}></AlertSuppression>
            </Tabs.TabPane>
          </Tabs>
        </div>
      </div>
    </PageLayout>
  );
};

export default AlertStrategy;
