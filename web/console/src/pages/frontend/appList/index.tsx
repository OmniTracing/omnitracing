import { Input, Empty, Card, Tooltip, Button, Pagination, Modal, Form, Select, message } from 'antd';
import { GlobalOutlined, PlusOutlined, EditOutlined } from '@ant-design/icons';
import React, { useEffect, useState, useRef, FC, useContext } from 'react';
import PageLayout from '@/components/pageLayout';
import { useTranslation } from 'react-i18next';
import { useHistory } from 'react-router-dom';
import { CommonStateContext } from '@/App';
import { fetchMetrics, buildMetricsDisplay, FeMetrics, EMPTY_FE_METRICS } from '@/pages/frontend/services/metrics';
import { getAppListApi, updateApmApplication } from '@/services/alert';
import { getUvStats } from '@/services/trace';
import { getUserProjects } from '@/services/common';
import { timeRangeUnix } from '@/components/TimeRangePicker';
import styles from './index.module.less';

// ======================== 类型定义 ========================

/**
 * 单个应用的基础信息
 */
interface AppItem {
  /** 应用 ID（target_id） */
  target_id: string;
  /** 应用别名 */
  alias?: string;
  /** 项目名（如 "前端项目"） */
  project_name?: string;
  /** 分组名（如 "默认分组"） */
  group_name?: string;
  /** Git 仓库地址 */
  git_url?: string;
  /** 归属组别 ID */
  project_id?: number;
}

// ======================== 应用卡片 ========================

const AppCard: FC<{ item: AppItem; namespace: string; range: any; onClick: (id: string) => void; onEdit: (item: AppItem) => void }> = ({
  item,
  namespace,
  range,
  onClick,
  onEdit,
}) => {
  const subtitle = item.alias;
  const [metrics, setMetrics] = useState<FeMetrics>(EMPTY_FE_METRICS);
  const [uv, setUv] = useState<number | null>(null);

  useEffect(() => {
    if (!item.target_id || !namespace || !range) return;
    fetchMetrics(item.target_id, namespace, range).then(setMetrics);
  }, [item.target_id, namespace, JSON.stringify(range)]);

  // UV 数据单独通过 uv-stats 接口获取（不再依赖 prometheus 指标 fe_pv_uv_cnt_1d）
  useEffect(() => {
    if (!item.target_id || !namespace || !range) return;
    const { start, end } = timeRangeUnix(range);
    getUvStats({
      namespace,
      start_time: start * 1000,
      end_time: end * 1000,
      service_name: item.target_id,
    })
      .then((res) => {
        // 返回结构：{ code: 0, data: 85, msg: "success" }，data 即 UV 数值
        const val = res?.data;
        setUv(val != null && Number.isFinite(Number(val)) ? Number(val) : null);
      })
      .catch(() => setUv(null));
  }, [item.target_id, namespace, JSON.stringify(range)]);

  const display = buildMetricsDisplay(metrics);
  // 优先使用 uv-stats 接口返回值，失败时回退到 metrics 中的 uv
  const uvValue = uv ?? display.uv;

  return (
    <Card className={styles.appCard} bordered={false} bodyStyle={{ padding: 0 }} onClick={() => onClick(item.target_id)}>
      {/* 卡片头部 */}
      <div className={styles.cardHeader}>
        <GlobalOutlined className={styles.cardIcon} />
        <Tooltip title={item.target_id}>
          <span className={styles.cardTitle}>{item.target_id}</span>
        </Tooltip>
        {item.alias && <span className={styles.cardSubtitle}>({subtitle})</span>}
        <div className={styles.cardHeaderRight}>
          <Tooltip title='编辑'>
            <EditOutlined
              className={styles.cardHeaderIcon}
              onClick={(e) => {
                e.stopPropagation();
                onEdit(item);
              }}
            />
          </Tooltip>
        </div>
      </div>

      {/* 卡片主体：数据指标 */}
      <div className={styles.cardBody}>
        <div className={styles.metricsGrid}>
          <div className={styles.metricItem}>
            <div className={styles.metricRow}>
              <div className={styles.metricTitle}>PV / UV</div>
              <div className={styles.metricValue}>
                {Math.round(display.pv).toLocaleString()} / {Math.round(uvValue).toLocaleString()}
              </div>
            </div>
            <div className={styles.metricDetailList}>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>首屏耗时</span>
                <span className={styles.metricDetailValue}>{display.firstScreen.toFixed(1)} ms</span>
              </div>
            </div>
          </div>
          <div className={styles.metricItem}>
            <div className={styles.metricRow}>
              <div className={styles.metricTitle}>JS错误</div>
              <div className={styles.metricValue}>{Math.round(display.jsError).toLocaleString()}</div>
            </div>
            <div className={styles.metricDetailList}>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>错误率</span>
                <span className={`${styles.metricDetailValue} ${display.jsErrorRate > 0 ? styles.metricError : ''}`}>
                  {display.jsErrorRate.toFixed(2)}%
                </span>
              </div>
            </div>
          </div>
          <div className={styles.metricItem}>
            <div className={styles.metricRow}>
              <div className={styles.metricTitle}>API</div>
              <div className={styles.metricValue}>{Math.round(display.apiCount).toLocaleString()}</div>
            </div>
            <div className={styles.metricDetailList}>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>成功率</span>
                <span className={styles.metricDetailValue}>{display.apiSuccessRate.toFixed(2)}%</span>
              </div>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>失败</span>
                <span className={`${styles.metricDetailValue} ${display.apiFailCount > 0 ? styles.metricError : ''}`}>
                  {Math.round(display.apiFailCount).toLocaleString()}
                </span>
              </div>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>请求耗时</span>
                <span className={styles.metricDetailValue}>{display.apiDuration.toFixed(1)} ms</span>
              </div>
            </div>
          </div>
          <div className={styles.metricItem}>
            <div className={styles.metricRow}>
              <div className={styles.metricTitle}>静态资源</div>
              <div className={styles.metricValue}>{Math.round(display.staticCount).toLocaleString()}</div>
            </div>
            <div className={styles.metricDetailList}>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>成功率</span>
                <span className={styles.metricDetailValue}>{display.staticSuccessRate.toFixed(2)}%</span>
              </div>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>失败</span>
                <span className={`${styles.metricDetailValue} ${display.staticFailCount > 0 ? styles.metricError : ''}`}>
                  {Math.round(display.staticFailCount).toLocaleString()}
                </span>
              </div>
              <div className={styles.metricDetail}>
                <span className={styles.metricDetailKey}>请求耗时</span>
                <span className={styles.metricDetailValue}>{display.staticDuration.toFixed(1)} ms</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </Card>
  );
};

// ======================== 加载占位 ========================

const DashboardSkeleton: FC<{ count?: number }> = ({ count = 6 }) => (
  <div className={styles.cardGrid}>
    {Array.from({ length: count }).map((_, i) => (
      <Card key={i} className={styles.appCard} loading />
    ))}
  </div>
);

// ======================== 主页面 ========================

const Index: FC = () => {
  const { t } = useTranslation('');
  const history = useHistory();
  const [dataSource, setDataSource] = useState<AppItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [inputVal, setInputVal] = useState('');
  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(12);
  const [total, setTotal] = useState(0);
  const [editVisible, setEditVisible] = useState(false);
  const [editingRecord, setEditingRecord] = useState<AppItem | null>(null);
  const [groupOptions, setGroupOptions] = useState<{ label: string; value: number }[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [editForm] = Form.useForm();
  const { businessGroup, commonHeader, setCommonHeader } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const { namespace, range } = commonHeader;
  // 请求竞态保护：记录最新一次请求的序号，避免切换项目时旧请求响应覆盖新项目数据
  const fetchIdRef = useRef(0);

  const toDetail = (id?: string) => {
    setCommonHeader({
      ...commonHeader,
      fe_service_name: id,
    });
    history.push(`/frontend-monitor/apm?fe_service_name=${id}`);
  };

  const openEditModal = (record: AppItem) => {
    setEditingRecord(record);
    editForm.setFieldsValue({
      target_id: record.target_id,
      alias: record.alias,
      git_url: record.git_url,
      project_id: record.project_id || groupId,
    });
    setEditVisible(true);
  };

  const fetchGroupOptions = (query?: string) => {
    getUserProjects().then((res) => {
      const list = res?.data || [];
      const filtered = query ? list.filter((item) => item?.name?.includes(query)) : list;
      setGroupOptions(filtered.map((item) => ({ label: item.name, value: item.id })));
    });
  };

  const handleEditSubmit = async () => {
    if (!editingRecord) return;
    const values = await editForm.validateFields();
    setSubmitting(true);
    updateApmApplication({
      target_id: editingRecord.target_id,
      target_type: 'frontend',
      alias: values.alias,
      git_url: values.git_url,
      project_id: values.project_id,
    })
      .then(() => {
        message.success('修改成功');
        setEditVisible(false);
        setEditingRecord(null);
        fetchData();
      })
      .finally(() => {
        setSubmitting(false);
      });
  };

  const fetchData = (page = pageNo, size = pageSize) => {
    const fetchId = ++fetchIdRef.current;
    setLoading(true);
    getAppListApi({
      target_id: inputVal || '',
      project_id: groupId,
      target_types: 'frontend',
      namespace,
      pageNo: page,
      limit: size,
    })
      .then((data) => {
        // 竞态保护：响应返回时若已发起新请求，则丢弃本次旧数据
        if (fetchId !== fetchIdRef.current) return;
        const list = data?.data?.list || [];
        setDataSource(list);
        setTotal(data?.data?.total || 0);
      })
      .finally(() => {
        // 仅最新一次请求才结束 loading，避免旧请求提前关闭加载态
        if (fetchId === fetchIdRef.current) {
          setLoading(false);
        }
      });
  };

  useEffect(() => {
    // 切换项目或 namespace 变化时，无条件清空旧数据，避免上一个项目的应用残留
    setDataSource([]);
    setTotal(0);
    setPageNo(1);
    if (groupId && namespace) {
      fetchData(1, pageSize);
    }
  }, [groupId, namespace]);

  useEffect(() => {
    fetchGroupOptions('');
  }, []);

  const handleSearch = () => {
    setPageNo(1);
    fetchData(1, pageSize);
  };

  const handlePageChange = (page: number, size: number) => {
    setPageNo(page);
    setPageSize(size);
    fetchData(page, size);
  };

  return (
    <PageLayout title={t('应用列表')}>
      <div className={styles.container}>
        {(dataSource.length > 0 || inputVal) && (
          <div className={styles.searchBar}>
            <Input.Search
              placeholder='搜索应用名'
              value={inputVal}
              onChange={(e) => setInputVal(e.target.value)}
              onSearch={handleSearch}
              style={{ width: 320 }}
              allowClear
            />
            <Button type='primary' icon={<PlusOutlined />} onClick={() => history.push('/access?returnTo=/frontend-monitor/appList')}>
              新应用接入
            </Button>
          </div>
        )}
        {loading ? (
          <DashboardSkeleton />
        ) : dataSource.length > 0 ? (
          <>
            <div className={styles.cardGrid}>
              {dataSource.map((item) => (
                <AppCard
                  key={item.target_id}
                  item={item}
                  namespace={namespace}
                  range={range}
                  onClick={() => toDetail(item.target_id)}
                  onEdit={openEditModal}
                />
              ))}
            </div>
            {total > pageSize && (
              <div className={styles.paginationBar}>
                <Pagination
                  current={pageNo}
                  pageSize={pageSize}
                  total={total}
                  showSizeChanger
                  showQuickJumper
                  pageSizeOptions={['12', '24', '48', '96']}
                  showTotal={(t) => `共 ${t} 条`}
                  onChange={handlePageChange}
                />
              </div>
            )}
          </>
        ) : (
          <Empty
            style={{ marginTop: 100 }}
            description={
              <div>
                <div style={{ marginBottom: 4 }}>暂无应用数据</div>
                <div style={{ color: 'rgba(0, 0, 0, 0.45)', fontSize: 12 }}>还没有接入任何前端应用，快去接入一个吧</div>
              </div>
            }
          >
            <Button type='primary' icon={<PlusOutlined />} onClick={() => history.push('/access?returnTo=/frontend-monitor/appList')}>
              新应用接入
            </Button>
          </Empty>
        )}

        <Modal
          title='编辑应用'
          visible={editVisible}
          confirmLoading={submitting}
          onCancel={() => {
            setEditVisible(false);
            setEditingRecord(null);
          }}
          onOk={handleEditSubmit}
          destroyOnClose
        >
          <Form form={editForm} layout='vertical'>
            <Form.Item label='应用名' name='target_id'>
              <Input disabled />
            </Form.Item>
            <Form.Item label='应用别名' name='alias'>
              <Input placeholder='请输入应用别名' />
            </Form.Item>
            <Form.Item label='Git仓库地址' name='git_url'>
              <Input placeholder='请输入 Git 仓库地址' />
            </Form.Item>
            <Form.Item label='归属组别' name='project_id' rules={[{ required: true, message: '请选择归属组别' }]}>
              <Select
                showSearch
                placeholder='请选择归属组别'
                options={groupOptions}
                filterOption={false}
                onSearch={(val) => fetchGroupOptions(val)}
                onFocus={() => fetchGroupOptions('')}
              />
            </Form.Item>
          </Form>
        </Modal>
      </div>
    </PageLayout>
  );
};

export default Index;
