import React from 'react';
import moment from 'moment';
import { Dropdown, Button, message } from 'antd';
import type { MenuProps } from 'antd';
import { snoozeIncident } from '@/services/alert';
import styles from './index.module.less';

interface Iprops {
  ids: any;
  success?: any;
}

function index({ ids, success }: Iprops) {
  const shieldItems: MenuProps['items'] = [
    {
      key: '1',
      label: '1天',
    },
    {
      key: '2',
      label: '3天',
    },
    {
      key: '3',
      label: '7天',
    },
  ];

  const shield = ({ key }) => {
    let minutes = 0;
    if (key === '1') {
      minutes = 24 * 60;
    }
    if (key === '2') {
      minutes = 3 * 24 * 60;
    }
    if (key === '3') {
      minutes = 7 * 24 * 60;
    }
    snoozeIncident({ incidentIds: ids, minutes }).then(() => {
      message.success('屏蔽成功');
      success && success();
    });
  };

  return (
    <Dropdown menu={{ items: shieldItems, onClick: shield }} placement='bottom' trigger={['click']}>
      <Button>屏蔽</Button>
    </Dropdown>
  );
}

export default index;
