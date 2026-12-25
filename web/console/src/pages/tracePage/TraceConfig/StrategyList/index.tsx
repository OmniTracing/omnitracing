import React, { useContext, useEffect, useState } from 'react';
import { Button, Tag, Tooltip, Popconfirm, Empty, message, Spin } from 'antd';
import StrategyModal from './StrategyModal';
import HistoryModal from './HistoryModal';
import {
  PauseOutlined,
  EditOutlined,
  DeleteOutlined,
  ClockCircleOutlined,
  HistoryOutlined,
  PlusOutlined,
  DeploymentUnitOutlined,
  CloseOutlined,
} from '@ant-design/icons';
import { getPolicyList, getPolicyOption, publishSamplingPolicy, getPolicyRecord, genPolicyDescribe } from '@/services/trace';
import moment from 'moment';
import { Prompt } from 'react-router-dom';

// 策略类型选项
export type TypeOption = { label: string; value: string };
import { CommonStateContext } from '@/App';
import styles from './index.module.less';

// 策略类型定义
export interface Strategy {
  id: number;
  name: string;
  type: string; // 采集类型，如"概率采集"
  status: 'active' | 'expired' | 'disabled' | 'pending' | 'unPublished'; // 状态
  description: string;
  scope?: string;
  start_date?: string;
  end_date?: string;
}

interface IProps {
  filter?: any;
  scope?: 'service' | 'default';
}

const statusConfig = {
  active: { color: 'success', text: '生效中' },
  expired: { color: 'error', text: '已过期' },
  disabled: { color: 'error', text: '已禁用' },
  pending: { color: 'default', text: '待生效' },
  unPublished: { color: 'default', text: '待发布' },
};

function StrategyList(props: IProps) {
  const [isEditing, setIsEditing] = useState(false);
  const [publishLoading, setPublishLoading] = useState(false);
  const [listLoading, setListLoading] = useState(false);
  const [hasUnsaved, setHasUnsaved] = useState(false);
  const [originalStrategies, setOriginalStrategies] = useState<Strategy[]>([]);
  const [historyVisible, setHistoryVisible] = useState(false);
  const [historyList, setHistoryList] = useState<any[]>([]);
  const [historyTotal, setHistoryTotal] = useState(0);
  const [historyPage, setHistoryPage] = useState(1);
  const historyPageSize = 10;
  const [strategies, setStrategies] = useState<Strategy[]>([]);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingStrategy, setEditingStrategy] = useState<Strategy | null>(null);
  const [editingIndex, setEditingIndex] = useState<number | null>(null);
  const [typeOptions, setTypeOptions] = useState<TypeOption[]>([]);
  const { commonHeader } = useContext(CommonStateContext);
  const { scope = 'service' } = props;

  // 获取策略类型选项
  useEffect(() => {
    getPolicyOption({}).then((res) => {
      setTypeOptions(res.map((item: any) => ({ label: item.name, value: item.code })));
    });
  }, []);

  const handleDelete = (index: number) => {
    setStrategies((prev) => prev?.filter((_, i) => i !== index));
    setHasUnsaved(true);
  };

  const handleOpenAdd = () => {
    setEditingStrategy(null);
    setEditingIndex(null);
    setModalOpen(true);
  };

  const handleOpenEdit = (strategy: Strategy, index: number) => {
    setEditingStrategy(strategy);
    setEditingIndex(index);
    setModalOpen(true);
  };

  const handleModalOk = async (values: Omit<Strategy, 'id'>) => {
    console.log(values);
    const { dat } = await genPolicyDescribe({
      scope: scope,
      target_id: commonHeader.service_name,
      namespace: commonHeader.namespace,
      config: [values],
    });
    const desc = dat?.[0] || '';
    let newStrategy = { ...values, description: desc, status: 'unPublished' as const };
    if (editingIndex !== null) {
      const updatedStrategies = strategies.map((s, i) => (i === editingIndex ? { ...s, ...newStrategy } : s));
      setStrategies(updatedStrategies);
    } else {
      const updatedStrategies = [{ ...newStrategy } as Strategy, ...strategies];
      setStrategies(updatedStrategies);
    }
    setHasUnsaved(true);
    setModalOpen(false);
  };

  const publish = () => {
    setPublishLoading(true);
    publishSamplingPolicy({
      scope: scope,
      target_id: commonHeader.service_name,
      namespace: commonHeader.namespace,
      config: scope === 'service' ? strategies.filter((s) => s.scope === 'service') : strategies,
    })
      .then((res) => {
        setHasUnsaved(false);
        setIsEditing(false);
        message.success('策略已发布');
        fetchStrategies();
      })
      .finally(() => {
        setPublishLoading(false);
      });
  };

  const fetchHistoryPage = (pageNo: number) => {
    const params: any = { scope, namespace: commonHeader.namespace, pageNo, pageSize: historyPageSize };
    if (scope !== 'default') params.targetId = commonHeader.service_name;
    getPolicyRecord(params).then((res) => {
      setHistoryList(res?.list || []);
      setHistoryTotal(res?.total || 0);
    });
  };

  const getPublishHistory = () => {
    setHistoryPage(1);
    const params: any = { scope, namespace: commonHeader.namespace, pageNo: 1, pageSize: historyPageSize };
    if (scope !== 'default') params.targetId = commonHeader.service_name;
    getPolicyRecord(params).then((res) => {
      setHistoryList(res?.list || []);
      setHistoryTotal(res?.total || 0);
      setHistoryVisible(true);
    });
  };

  const fetchStrategies = () => {
    setListLoading(true);
    getPolicyList({ scope, namespace: commonHeader.namespace, targetId: commonHeader.service_name })
      .then((res) => {
        setStrategies(res);
      })
      .finally(() => {
        setListLoading(false);
      });
  };

  useEffect(() => {
    fetchStrategies();
  }, [commonHeader.service_name]);

  return (
    <div className={styles.wrapper}>
      <Prompt when={hasUnsaved} message='策略有修改，但是未发布，确定离开当前页面？' />
      {/* 草稿状态提示 */}
      {isEditing && (
        <div className={styles.draftBanner}>
          <DeploymentUnitOutlined className={styles.draftIcon} />
          当前配置为草稿状态，点击"发布配置"后将应用到生产环境
        </div>
      )}

      {/* 顶部操作栏 */}
      <div className={styles.toolbar}>
        <span className={styles.title}>策略列表</span>
        <div className={styles.actions}>
          {isEditing ? (
            <>
              <Button
                icon={<CloseOutlined />}
                onClick={() => {
                  setStrategies(originalStrategies);
                  setHasUnsaved(false);
                  setIsEditing(false);
                }}
              >
                取消编辑
              </Button>
              <Button icon={<PlusOutlined />} type='default' onClick={handleOpenAdd}>
                添加策略
              </Button>
              <Button icon={<DeploymentUnitOutlined />} type='primary' loading={publishLoading} onClick={publish}>
                发布配置
              </Button>
            </>
          ) : (
            <>
              <Button icon={<HistoryOutlined />} onClick={() => getPublishHistory()}>
                配置历史
              </Button>
              <Button
                icon={<EditOutlined />}
                type='primary'
                onClick={() => {
                  setOriginalStrategies(strategies);
                  setIsEditing(true);
                }}
              >
                编辑配置
              </Button>
            </>
          )}
        </div>
      </div>

      {/* 策略卡片列表 */}
      <Spin spinning={listLoading}>
        <div className={`${styles.list} grid grid-cols-2 gap-4 2xl:grid-cols-3`}>
          {strategies.length === 0 ? (
            <Empty description='暂无策略' />
          ) : (
            strategies.map((strategy, index) => {
              const statusCfg = statusConfig[strategy.status || 'unPublished'];
              return (
                <div key={strategy.id} className={`${styles.card} ${strategy.scope === 'default' && scope === 'service' ? styles.cardDisabled : ''}`}>
                  {/* 卡片头部 */}
                  <div className={styles.cardHeader}>
                    <span className={styles.cardTitle}>{strategy.name}</span>
                    {isEditing && ((strategy.scope !== 'default' && scope === 'service') || scope === 'default') && (
                      <div className={styles.cardActions}>
                        <Tooltip title='编辑'>
                          <EditOutlined className={styles.actionIcon} onClick={() => handleOpenEdit(strategy, strategies.indexOf(strategy))} />
                        </Tooltip>
                        <Popconfirm title='确认删除该策略？' onConfirm={() => handleDelete(index)} okText='确认' cancelText='取消'>
                          <Tooltip title='删除'>
                            <DeleteOutlined className={`${styles.actionIcon} ${styles.deleteIcon}`} />
                          </Tooltip>
                        </Popconfirm>
                      </div>
                    )}
                  </div>

                  {/* 标签行 */}
                  <div className={styles.cardTags}>
                    <Tag color='blue'>{typeOptions.find((opt) => opt.value === strategy.type)?.label ?? strategy.type}</Tag>
                    {strategy.scope === 'default' && <Tag color='default'>默认策略</Tag>}
                    <Tag color={statusCfg.color} icon={statusCfg.color === 'error' ? <ClockCircleOutlined /> : undefined}>
                      {statusCfg.text}
                    </Tag>
                  </div>

                  {/* 描述 */}
                  <div className={styles.cardDesc}>{strategy.description}</div>

                  {/* 时间范围 */}
                  <div className={styles.cardTime}>
                    <ClockCircleOutlined className={styles.timeIcon} />
                    {strategy.scope === 'default' ? (
                      <span>永久生效</span>
                    ) : (
                      <span>
                        {strategy.start_date ? moment(Number(strategy.start_date) * 1000).format('YYYY-MM-DD HH:mm') : '-'} –{' '}
                        {strategy.end_date ? moment(Number(strategy.end_date) * 1000).format('YYYY-MM-DD HH:mm') : '-'}
                      </span>
                    )}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </Spin>
      <StrategyModal
        open={modalOpen}
        editData={editingStrategy}
        onOk={handleModalOk}
        onCancel={() => setModalOpen(false)}
        typeOptions={typeOptions}
        scope={scope}
      />

      {/* 配置历史弹窗 */}
      <HistoryModal
        visible={historyVisible}
        historyList={historyList}
        historyTotal={historyTotal}
        historyPage={historyPage}
        historyPageSize={historyPageSize}
        typeOptions={typeOptions}
        scope={scope}
        onClose={() => setHistoryVisible(false)}
        onPageChange={(page) => {
          setHistoryPage(page);
          fetchHistoryPage(page);
        }}
      />
    </div>
  );
}

export default StrategyList;
