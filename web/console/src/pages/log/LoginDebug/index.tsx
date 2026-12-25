import React, { useMemo, useState, useEffect } from 'react';
import { Empty, Spin, Tabs, Tooltip } from 'antd';
import { AppstoreAddOutlined, MenuFoldOutlined, MenuUnfoldOutlined } from '@ant-design/icons';
import { useLogStreams } from '../LogSearch/hooks/useLogStreams';
import styles from './index.module.less';

interface LoginDebugProps {
  filter: any;
}

const LoginDebug: React.FC<LoginDebugProps> = ({ filter }) => {
  const { streams, loading } = useLogStreams({ filter });
  const [activeKey, setActiveKey] = useState<string>('');
  const [panes, setPanes] = useState<
    Array<{ key: string; label: string; url: string; podName?: string; containerName?: string; unitRouteEnv?: string }>
  >([]);
  const [collapsed, setCollapsed] = useState(false);

  const items = useMemo(() => {
    if (!streams || streams.length === 0) return [];

    const map = new Map<string, { count: number; params: any }>();

    streams.forEach((item: any) => {
      let streamStr = '';
      if (typeof item === 'object' && item !== null && 'value' in item) {
        streamStr = item.value;
      } else if (typeof item === 'string') {
        streamStr = item;
      } else {
        return;
      }

      const labels: Record<string, string> = {};
      const regex = /([a-zA-Z0-9_.-]+)="([^"]+)"/g;
      let match;
      while ((match = regex.exec(streamStr)) !== null) {
        labels[match[1]] = match[2];
      }

      const {
        'service.instance.id': instanceId,
        'mtke.tke_cluster_id': clusterId,
        'mtke.namespace': namespace,
        'mtke.pod_name': podName,
        'mtke.container_name': containerName,
        unit_route_env: unitRouteEnv,
      } = labels;

      if (instanceId && clusterId && namespace && podName && containerName) {
        if (!map.has(instanceId)) {
          map.set(instanceId, {
            count: item.hits || 0,
            params: { clusterId, namespace, podName, containerName, unitRouteEnv },
          });
        }
      }
    });

    return Array.from(map.entries()).map(([instanceId, { count, params }]) => {
      const { clusterId, namespace, podName, containerName, unitRouteEnv } = params;
      const url = `/grafana/explore?cluster=${clusterId}&namespace=${namespace}&pod=${podName}&container=${containerName}`;
      return {
        key: instanceId,
        label: instanceId,
        count,
        url,
        podName,
        containerName,
        unitRouteEnv,
      };
    });
  }, [streams]);

  // 默认选中第一个
  useEffect(() => {
    if (items.length && panes.length === 0) {
      const firstItem = items[0];
      setPanes([firstItem]);
      setActiveKey(firstItem.key);
    }
  }, [items]);

  const handleItemClick = (item: any) => {
    const exist = panes.find((p) => p.key === item.key);
    if (!exist) {
      setPanes([...panes, item]);
    }
    setActiveKey(item.key);
  };

  const onEdit = (targetKey: any, action: 'add' | 'remove') => {
    if (action === 'remove') {
      remove(targetKey);
    }
  };

  const handleOpenInNewWindow = (url: string) => {
    window.open(url, '_blank');
  };

  const remove = (targetKey: string) => {
    let newActiveKey = activeKey;
    let lastIndex = -1;
    panes.forEach((pane, i) => {
      if (pane.key === targetKey) {
        lastIndex = i - 1;
      }
    });
    const newPanes = panes.filter((pane) => pane.key !== targetKey);
    if (newPanes.length && newActiveKey === targetKey) {
      if (lastIndex >= 0) {
        newActiveKey = newPanes[lastIndex].key;
      } else {
        newActiveKey = newPanes[0].key;
      }
    }
    setPanes(newPanes);
    if (newPanes.length === 0) {
      newActiveKey = '';
    }
    setActiveKey(newActiveKey);
  };

  return (
    <div className={styles.container}>
      <div className={`${styles.sidebar} ${collapsed ? styles.collapsed : ''}`}>
        <div className={styles.header} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span style={{ whiteSpace: 'nowrap' }}>实例列表 ({items.length})</span>
          <MenuFoldOutlined onClick={() => setCollapsed(true)} style={{ cursor: 'pointer' }} />
        </div>
        <div className={styles.list}>
          {loading ? (
            <div style={{ padding: 20, textAlign: 'center' }}>
              <Spin />
            </div>
          ) : items.length > 0 ? (
            items.map((item) => (
              <div key={item.key} className={`${styles.item} ${activeKey === item.key ? styles.active : ''}`} onClick={() => handleItemClick(item)}>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                  <div className={styles.title} style={{ flex: 1, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {item.label}
                  </div>
                  <div onClick={(e) => e.stopPropagation()} style={{ flexShrink: 0, marginLeft: 4 }}>
                    <Tooltip title='在新窗口打开'>
                      <AppstoreAddOutlined className={styles.moreIcon} onClick={() => handleOpenInNewWindow(item.url)} />
                    </Tooltip>
                  </div>
                </div>
                {(item.podName || item.containerName || item.unitRouteEnv) && (
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 4, marginTop: 4 }}>
                    {item.podName && (
                      <span style={{ fontSize: 11, color: '#8c8c8c' }}>
                        <span className={styles.label}>pod:</span> {item.podName}
                      </span>
                    )}
                    {item.containerName && (
                      <span style={{ fontSize: 11, color: '#8c8c8c' }}>
                        <span className={styles.label}>container: </span>
                        {item.containerName}
                      </span>
                    )}
                    {item.unitRouteEnv && (
                      <span style={{ fontSize: 11, color: '#8c8c8c' }}>
                        <span className={styles.label}>route: </span>
                        {item.unitRouteEnv}
                      </span>
                    )}
                  </div>
                )}
              </div>
            ))
          ) : (
            <div className={styles.empty}>
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description='暂无实例数据' />
            </div>
          )}
        </div>
      </div>
      <div className={styles.content}>
        {panes.length > 0 ? (
          <>
            <div style={{ background: '#fff', borderBottom: '1px solid #f0f0f0', display: 'flex', alignItems: 'center' }}>
              <div className={`${styles.expandBtn} ${collapsed ? styles.visible : ''}`} onClick={() => setCollapsed(false)}>
                <MenuUnfoldOutlined />
              </div>
              <div style={{ flex: 1, minWidth: 0 }}>
                <Tabs
                  type='editable-card'
                  size='small'
                  hideAdd
                  activeKey={activeKey}
                  onChange={setActiveKey}
                  onEdit={onEdit}
                  items={panes.map((pane) => ({ label: pane.label, key: pane.key }))}
                  tabBarStyle={{ margin: 0 }}
                />
              </div>
            </div>
            <div style={{ flex: 1, position: 'relative', overflow: 'hidden' }}>
              {panes.map((pane) => (
                <div
                  key={pane.key}
                  style={{
                    width: '100%',
                    height: '100%',
                    display: activeKey === pane.key ? 'block' : 'none',
                  }}
                >
                  <iframe src={pane.url} title={pane.label} style={{ width: '100%', height: '100%', border: 'none' }} />
                </div>
              ))}
            </div>
          </>
        ) : (
          <div className={styles.placeholder}>
            <span className={`${styles.placeholderExpandBtn} ${collapsed ? styles.visible : ''}`} onClick={() => setCollapsed(false)}>
              <MenuUnfoldOutlined style={{ cursor: 'pointer' }} />
            </span>
            请选择左侧实例查看控制台
          </div>
        )}
      </div>
    </div>
  );
};

export default LoginDebug;
