import React, { useState, useEffect, useContext, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { useHistory, Link, useLocation } from 'react-router-dom';
import _, { initial } from 'lodash';
import moment from 'moment';
import { Table, Tag, Switch, Modal, Space, Button, Row, Col, message, Tooltip, Avatar } from 'antd';
import { LeftOutlined, RightOutlined } from '@ant-design/icons';
import { ColumnType } from 'antd/lib/table';
import RefreshIcon from '@/components/RefreshIcon';
import SearchInput from '@/components/BaseSearchInput';
import usePagination from '@/components/usePagination';
import { getBusiGroupsAlertRules, getWarningStrategy, updateAlertRules, deleteStrategy } from '@/services/warning';
import { CommonStateContext } from '@/App';
import { priorityColor, severityEnum } from '@/utils/constant';
import Tags from '@/components/Tags';
import { AlertRuleType, AlertRuleStatus } from '../types';
import MoreOperations from './MoreOperations';
import AddModal from './AddModal';
import RHAvatar from '@/components/Avatar';
import Sider from './Sider';
import Form from '@/pages/alertRules/Form';
import AssignmentRules from '@/pages/assignmentRules';
import styles from './index.module.less';

interface ListProps {
  bgid?: number;
  from?: 'apm' | 'alert';
  feType?: 'frontend' | 'backend';
  filter?: {
    serviceName?: string[];
    [key: string]: any;
  };
}

interface Filter {
  cate?: string;
  datasourceIds?: number[];
  search?: string;
  prod?: string;
  severities?: number[];
  serviceName?: string[];
}

export default function List(props: ListProps) {
  const { from, feType, filter: propsFilter } = props;
  const { businessGroup, busiGroups } = useContext(CommonStateContext);
  const { t } = useTranslation('alertRules');
  const history = useHistory();
  const location = useLocation();
  const urlParams = new URLSearchParams(location.search);
  const initialPage = Number(urlParams.get('page')) || 1;
  const initialSearch = urlParams.get('search') || '';
  const { datasourceList } = useContext(CommonStateContext);
  const pagination = usePagination({ PAGESIZE_KEY: 'alert-rules-pagesize' });
  const [filter, setFilter] = useState<Filter>({ search: initialSearch });
  const [selectRowKeys, setSelectRowKeys] = useState<React.Key[]>([]);
  const [selectedRows, setSelectedRows] = useState<AlertRuleType<any>[]>([]);
  const [data, setData] = useState<AlertRuleType<any>[]>([]);
  const [loading, setLoading] = useState(false);
  const [page, setPage] = useState(initialPage);
  const [total, setTotal] = useState(0);
  const [addVisible, setAddVisible] = useState(false);
  const [alertFormVisible, setAlertFormVisible] = useState(false);
  const [alertFormValues, setAlertFormValues] = useState<any>({});
  const [alertFormType, setAlertFormType] = useState<number | undefined>(undefined);
  const [siderCollapsed, setSiderCollapsed] = useState(false);
  const [assignmentVisible, setAssignmentVisible] = useState(false);

  const getRuleType = (values: any, type?: number): 1 | 2 | 3 | 4 => {
    if (type === 1) {
      // 编辑模式：参考 Edit.tsx 的逻辑，根据实际数据判断
      if (values.prom_ql_builder) return 2;
      if (values.metric_alert_rule) return 3;
      if (values.log_alert_rule) return 4;
      return 1;
    }
    // 新建模式
    return values.rule_type === 'promql_metric_group' ? 3 : 4;
  };

  const openAlertForm = (initialValues: any, type?: number) => {
    setAlertFormValues(initialValues);
    setAlertFormType(type);
    setAlertFormVisible(true);
  };

  const openAlertFormById = async (id: number, type?: number) => {
    const res = await getWarningStrategy(id);
    const data = res?.dat || {};
    // 兼容 <= v6.2.x 版本 loki prod
    if (data.prod === 'loki') {
      data.prod = 'logging';
    }
    openAlertForm(data, type);
  };
  const siderPrams = useRef({});
  const isFirstRender = useRef(true);

  const columns: ColumnType<AlertRuleType<any>>[] = _.concat(
    businessGroup?.isLeaf
      ? []
      : ([
          {
            title: t('common:business_group'),
            dataIndex: 'group_id',
            width: 100,
            render: (id) => {
              return _.find(busiGroups, { id })?.name;
            },
          },
        ] as any),
    [
      // {
      //   title: t('common:datasource.type'),
      //   dataIndex: 'cate',
      //   width: 100,
      // },
      // {
      //   title: t('common:datasource.name'),
      //   dataIndex: 'datasource_ids',
      //   width: 100,
      //   ellipsis: {
      //     showTitle: false,
      //   },
      //   render(value) {
      //     if (!value) return '-';
      //     return (
      //       <Tags
      //         width={70}
      //         data={_.compact(
      //           _.map(value, (item) => {
      //             if (item === 0) return '$all';
      //             const name = _.find(datasourceList, { id: item })?.name;
      //             if (!name) return '';
      //             return name;
      //           }),
      //         )}
      //       />
      //     );
      //   },
      // },
      {
        title: '告警ID',
        dataIndex: 'id',
        width: 65,
      },
      {
        title: '规则类型',
        dataIndex: 'rule_type',
        width: 100,
        render: (data, record) => {
          let text = '自定义告警';
          if (data === 'promql_template') {
            text = '告警模版';
          }
          if (data === 'promql_metric_group') {
            text = '指标组告警';
          }
          return <span style={{ color: record.disabled ? '#999' : '#262626' }}>{text}</span>;
        },
      },
      {
        title: '级别',
        dataIndex: 'severity',
        width: 100,
        render: (data, record) => {
          const severity = record.rule_config?.queries?.length
            ? record.rule_config.queries[0].severity
            : record.prom_ql_builder
            ? record.prom_ql_builder.severity
            : record.metric_alert_rule
            ? record.metric_alert_rule.severity
            : record.severity;
          return (
            <div
              style={{
                display: 'flex',
                flexWrap: 'wrap',
                gap: 4,
              }}
            >
              <Tag
                color={priorityColor[severity - 1]}
                style={{
                  marginRight: 0,
                }}
              >
                {severityEnum[severity]}
              </Tag>
              {/* {_.map(record.append_tags, (item) => {
            return (
              <Tooltip key={item} title={item}>
                <Tag style={{ maxWidth: '100%', marginRight: 0 }}>
                  <div
                    style={{
                      maxWidth: 'max-content',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                    }}
                  >
                    {item}
                  </div>
                </Tag>
              </Tooltip>
            );
          })} */}
            </div>
          );
        },
      },
      {
        title: '名称',
        dataIndex: 'name',
        render: (data, record) => {
          return (
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                gap: 2,
              }}
            >
              <div style={{ maxWidth: '520px' }}>
                {from === 'apm' ? (
                  <Button
                    type='link'
                    style={{ padding: 0, color: record.disabled ? '#999' : '#0052d9', height: 'auto' }}
                    onClick={() => openAlertFormById(record.id, 1)}
                  >
                    {data}
                  </Button>
                ) : (
                  <Link
                    className='table-text'
                    to={{
                      pathname: `/alert-rules/edit/${record.id}`,
                    }}
                    style={{ color: record.disabled ? '#999' : '#0052d9' }}
                  >
                    {data}
                  </Link>
                )}
              </div>
            </div>
          );
        },
      },
      {
        title: '检测条件',
        dataIndex: 'prom_ql_builder.',
        width: 200,
        render: (data, record) => {
          const metric = record.alert_condition_desc || [];
          return (
            <Tags
              width={260}
              data={_.map(metric, (item) => {
                return item;
              })}
            />
            // <div>
            //   {metric.map((item, index) => (
            //     <div key={index}>{item.desc}</div>
            //   ))}
            // </div>
          );
        },
      },
      {
        title: t('notify_groups'),
        dataIndex: 'notify_groups_obj',
        width: 140,
        render: (data) => {
          return (
            <Tags
              width={110}
              data={_.map(data, (user) => {
                return user.nickname || user.username || user.name;
              })}
            />
          );
        },
      },
      {
        title: '告警接收人',
        dataIndex: 'notify_users_obj',
        width: 100,
        render: (data) => {
          return (
            <Avatar.Group maxCount={2} size='small' maxStyle={{ color: '#f56a00', backgroundColor: '#fde3cf' }}>
              {data.map((e) => (
                <Tooltip key={e.username} title={e.username} placement='top'>
                  <RHAvatar id={e.username} showName={false} />
                </Tooltip>
              ))}
            </Avatar.Group>
          );
        },
      },
      {
        title: '服务',
        dataIndex: 'target_id',
        width: 100,
      },
      {
        title: t('common:table.update_at'),
        dataIndex: 'update_at',
        width: 90,
        render: (text: string) => {
          return <div className='table-text'>{moment.unix(Number(text)).format('YYYY-MM-DD HH:mm:ss')}</div>;
        },
      },
      {
        title: t('common:table.update_by'),
        dataIndex: 'update_by',
        width: 65,
      },
      {
        title: t('common:table.enabled'),
        dataIndex: 'disabled',
        width: 65,
        render: (disabled, record) => (
          <Switch
            checked={disabled === AlertRuleStatus.Enable}
            size='small'
            onChange={() => {
              const { id, disabled } = record;
              updateAlertRules(
                {
                  ids: [id],
                  fields: {
                    disabled: !disabled ? 1 : 0,
                  },
                },
                record.group_id,
              ).then(() => {
                fetchData();
              });
            }}
          />
        ),
      },
      {
        title: t('common:table.operations'),
        width: 200,
        fixed: 'right',
        render: (record: any) => {
          return (
            <Space>
              {from === 'apm' ? (
                <Button size='small' type='link' style={{ padding: 0 }} onClick={() => openAlertFormById(record.id, 2)}>
                  {t('common:btn.clone')}
                </Button>
              ) : (
                <Link
                  className='table-operator-area-normal'
                  to={{
                    pathname: `/alert-rules/edit/${record.id}?mode=clone`,
                  }}
                  target='_blank'
                >
                  {t('common:btn.clone')}
                </Link>
              )}
              {from === 'apm' ? (
                <Button size='small' type='link' style={{ padding: 0 }} onClick={() => openAlertFormById(record.id, 1)}>
                  {t('common:btn.edit')}
                </Button>
              ) : (
                <Link className='table-operator-area-normal' to={{ pathname: `/alert-rules/edit/${record.id}` }}>
                  {t('common:btn.edit')}
                </Link>
              )}
              <Button
                size='small'
                type='link'
                danger
                style={{
                  padding: 0,
                }}
                onClick={() => {
                  Modal.confirm({
                    title: t('common:confirm.delete'),
                    onOk: () => {
                      deleteStrategy([record.id], record.group_id).then(() => {
                        message.success(t('common:success.delete'));
                        fetchData();
                      });
                    },

                    onCancel() {},
                  });
                }}
              >
                {t('common:btn.delete')}
              </Button>
              {record.prod === 'anomaly' && (
                <div>
                  <Link to={{ pathname: `/alert-rules/brain/${record.id}` }}>{t('brain_result_btn')}</Link>
                </div>
              )}
              <Link to={{ pathname: `/alert-rules/alert-his-events`, search: `?id=${record.id}` }}>历史告警</Link>
            </Space>
          );
        },
      },
    ],
  );
  const fetchData = async () => {
    if (businessGroup.ids) {
      setLoading(true);
      if (from === 'apm' && !propsFilter?.service_name) {
        setLoading(false);
        return;
      }
      const { success, dat } = await getBusiGroupsAlertRules({
        gids: businessGroup.ids,
        pageSize: pagination.pageSize,
        pageNo: page,
        ...(filter.search ? { name: filter.search } : {}),
        ...siderPrams.current,
        ...(from === 'apm' && propsFilter?.service_name ? { targetIdList: propsFilter.service_name } : {}),
      });
      if (success) {
        setData(dat?.items || []);
        setTotal(dat?.total || 0);
        setLoading(false);
      }
    }
  };

  const onSiderChange = (value: any) => {
    console.log('onSiderChange', value);
    siderPrams.current = value;
    setPage(1);
    fetchData();
  };

  useEffect(() => {
    console.log('from', from);
    if (isFirstRender.current) {
      isFirstRender.current = false;
      return;
    }
    setPage(1);
  }, [businessGroup.ids, from === 'apm' ? JSON.stringify(propsFilter?.service_name) : null, filter.search]);

  useEffect(() => {
    fetchData();
  }, [page, pagination.pageSize, businessGroup.ids, from === 'apm' ? JSON.stringify(propsFilter?.service_name) : null, filter.search]);

  // 将 page 和 search 同步到 URL，以便从详情页返回时恢复状态
  useEffect(() => {
    const params = new URLSearchParams();
    if (page > 1) params.set('page', String(page));
    if (filter.search) params.set('search', filter.search);
    const searchStr = params.toString();
    history.replace({ search: searchStr ? `?${searchStr}` : '' });
  }, [page, filter.search]);

  if (!businessGroup.ids) return null;
  return (
    <div className='alert-rules-list-container' style={{ height: '100%', overflow: 'hidden', padding: from === 'apm' ? '0' : '10px' }}>
      <Row justify='space-between'>
        <Col span={12}>
          <Space>
            <RefreshIcon
              onClick={() => {
                fetchData();
              }}
            />
            <SearchInput
              placeholder={t('search_placeholder')}
              defaultValue={initialSearch}
              onSearch={(val) => {
                setPage(1);
                setFilter({
                  ...filter,
                  search: val,
                });
              }}
              allowClear
              style={{ width: 300 }}
            />
          </Space>
        </Col>
        <Col>
          <Space>
            <Button
              onClick={() => {
                setAssignmentVisible(true);
              }}
              className='strategy-table-search-right-create'
            >
              通知规则
            </Button>
            <Button
              type='primary'
              onClick={() => {
                // history.push(`/alert-rules/add/${businessGroup.id}`);
                setAddVisible(true);
              }}
              className='strategy-table-search-right-create'
            >
              {t('common:btn.add')}
            </Button>
            {businessGroup.id && (
              <MoreOperations bgid={businessGroup.id} selectRowKeys={selectRowKeys} selectedRows={selectedRows} getAlertRules={fetchData} />
            )}
          </Space>
        </Col>
      </Row>
      <div className={styles.content}>
        <div className={styles.siderWrapper}>
          <div className={`${styles.sider} ${siderCollapsed ? styles.siderCollapsed : ''}`}>
            <Sider groupId={businessGroup.id} onChange={onSiderChange} />
          </div>
          <div className={styles.collapseBtn} onClick={() => setSiderCollapsed((prev) => !prev)}>
            {siderCollapsed ? <RightOutlined className={styles.icon} /> : <LeftOutlined className={styles.icon} />}
          </div>
        </div>
        <div className={styles.list}>
          <Table
            tableLayout='fixed'
            size='small'
            rowKey='id'
            pagination={{
              ...pagination,
              current: page,
              total,
              onChange: (p, ps) => {
                if (ps !== pagination.pageSize) {
                  pagination.onShowSizeChange(p, ps);
                }
                setPage(p);
              },
            }}
            loading={loading}
            dataSource={data}
            rowSelection={{
              selectedRowKeys: selectedRows.map((item) => item.id),
              onChange: (selectedRowKeys: React.Key[], selectedRows: AlertRuleType<any>[]) => {
                setSelectRowKeys(selectedRowKeys);
                setSelectedRows(selectedRows);
              },
            }}
            columns={columns}
            scroll={{ x: 'max-content' }}
          />
        </div>
      </div>
      <AddModal
        visible={addVisible}
        groupId={businessGroup.id}
        from={from}
        onCancel={() => setAddVisible(false)}
        onOk={() => setAddVisible(false)}
        onOpenForm={(initialValues) => openAlertForm(initialValues)}
      />
      <Modal title='告警配置' width={'90%'} open={alertFormVisible} onCancel={() => setAlertFormVisible(false)} footer={null} destroyOnClose>
        <Form
          ruleType={getRuleType(alertFormValues, alertFormType)}
          type={alertFormType}
          initialValues={alertFormValues}
          from={from}
          feType={feType}
          onSuccess={() => {
            setAlertFormVisible(false);
            fetchData();
          }}
          onClose={() => setAlertFormVisible(false)}
        />
      </Modal>
      <Modal
        title='通知规则'
        width='90%'
        open={assignmentVisible}
        onCancel={() => setAssignmentVisible(false)}
        footer={null}
        destroyOnClose
        bodyStyle={{ minHeight: 700 }}
      >
        <AssignmentRules embedded />
      </Modal>
    </div>
  );
}
