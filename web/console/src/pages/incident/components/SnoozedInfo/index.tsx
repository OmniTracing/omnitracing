import React from 'react';
import moment from 'moment';
import { Tooltip } from 'antd';
import shieldImg from '@/image/shield.png';
import styles from './index.module.less';

interface Iprops {
  time: number;
  className?: any;
}

function index({ time, className }: Iprops) {
  const timeStr = moment.unix(time).format('YYYY/MM/DD hh:mm:ss');
  return (
    <Tooltip title={`故障被屏蔽，将于${timeStr}自动恢复`}>
      <img className={`${styles.shieldImg} ${className}`} src={shieldImg} />
    </Tooltip>
  );
}

export default index;
