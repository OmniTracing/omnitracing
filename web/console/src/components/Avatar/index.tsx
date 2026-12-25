import React, { useMemo, useState, useEffect } from 'react';
import { Avatar as AntAvatar } from 'antd';
import { UserOutlined } from '@ant-design/icons';
import styles from './index.module.less';

interface Iprops {
  id?: string;
  username?: string;
  src?: string;
  showName?: boolean;
  className?: string;
  size?: number;
}

function Avatar({ id, username, src, showName = true, className, size = 18 }: Iprops) {
  const name = username || id || '';
  const [loadFailed, setLoadFailed] = useState(false);

  useEffect(() => {
    setLoadFailed(false);
  }, [name, src]);

  const avatarSrc = useMemo(() => {
    if (loadFailed) return undefined;
    if (src) return src;
    return undefined;
  }, [loadFailed, src]);

  const avatarNode = (
    <AntAvatar
      size={size}
      src={avatarSrc}
      icon={<UserOutlined />}
      className={className}
      onError={() => {
        setLoadFailed(true);
        return false;
      }}
    >
      {!avatarSrc && name ? name.charAt(0).toUpperCase() : null}
    </AntAvatar>
  );

  if (!showName) {
    return avatarNode;
  }

  return (
    <div className={styles.avatar}>
      {avatarNode}
      {name}
    </div>
  );
}

export default Avatar;
