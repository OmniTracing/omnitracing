import React, { useState, useMemo, useEffect } from 'react';
import type { MenuProps } from 'antd';
import { Dropdown } from 'antd';
import { DownOutlined } from '@ant-design/icons';
import styles from './index.module.less';

interface Iprops {
  defaultSelectedKey: string;
  itemClick: (val: { key: string }) => void;
}

const NAMESPACE_ITEMS: MenuProps['items'] = [
  { key: 'prod', label: (<div><span className={`${styles.prefix} ${styles.prod}`}>正</span>正式环境</div>) },
  { key: 'grey', label: (<div><span className={`${styles.prefix} ${styles.grey}`}>灰</span>灰度环境</div>) },
  { key: 'pre', label: (<div><span className={`${styles.prefix} ${styles.pre}`}>预</span>预发环境</div>) },
  { key: 'uat', label: (<div><span className={`${styles.prefix} ${styles.uat}`}>测</span>测试环境</div>) },
  { key: 'demo', label: (<div><span className={`${styles.prefix} ${styles.demo}`}>演</span>演示环境</div>) },
];

const SPACE_MAP: Record<string, string> = {
  demo: '演示',
  uat: '测试',
  pre: '预发',
  grey: '灰度',
  prod: '正式',
};

function index(props: Iprops) {
  const { defaultSelectedKey, itemClick } = props;
  const [space, setSpace] = useState('');

  const spaceText = useMemo(() => SPACE_MAP[space], [space]);

  useEffect(() => {
    setSpace(defaultSelectedKey);
  }, [defaultSelectedKey]);

  return (
    <Dropdown
      menu={{
        items: NAMESPACE_ITEMS,
        selectable: true,
        defaultSelectedKeys: [defaultSelectedKey],
        onClick: itemClick,
      }}
      className={styles.mr10}
    >
      <span>
        <span className={`${styles[space]} ${styles.out} ${styles.prefix}`}>{spaceText}</span> <DownOutlined />
      </span>
    </Dropdown>
  );
}

export default index;
