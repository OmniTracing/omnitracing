import React, { useEffect, useRef } from 'react';
import { AutoComplete, Select, Space, Checkbox, Dropdown, Tooltip } from 'antd';
import { SyncOutlined, DownOutlined } from '@ant-design/icons';
import type { MenuProps } from 'antd';
import styles from './index.module.less';

interface Props {
  refresh?: () => void;
  autoRefresh?: boolean;
  refreshItemClick?: (e: any) => void;
}

const refreshItems: MenuProps['items'] = [
  {
    label: '开启',
    key: '1',
  },
  {
    label: '关闭',
    key: '2',
  },
];

function index(props: Props) {
  const { refresh, autoRefresh, refreshItemClick } = props;
  const intervalRef = useRef<NodeJS.Timeout>();

  useEffect(() => {
    if (intervalRef.current) {
      clearInterval(intervalRef.current);
    }
    if (autoRefresh) {
      intervalRef.current = setInterval(() => {
        refresh && refresh();
      }, 30 * 1000);
    }
  }, [refresh]);

  return (
    <div className={styles.borderItem}>
      <Space>
        <Tooltip title='刷新'>
          <SyncOutlined className={styles.refresh} onClick={() => refresh && refresh()} />
        </Tooltip>
        {autoRefresh && <span>自动刷新</span>}
        <Dropdown
          menu={{
            items: refreshItems,
            onClick: refreshItemClick,
          }}
          trigger={['click']}
        >
          <Tooltip title='自动刷新'>
            <DownOutlined style={{ fontSize: '12px' }} />
          </Tooltip>
        </Dropdown>
      </Space>
    </div>
  );
}

export default index;
