import React, { useState, useCallback, useRef, useEffect, useMemo } from 'react';
import { Select, Button, Table, Typography, Space, Tooltip, Drawer, Popover, Spin, Tag } from 'antd';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import SearchBar from '../LogSearch/components/SearchBar';
import { useFieldConfig } from '../LogSearch/hooks/useFieldConfig';
import { buildLogQuery } from '../LogSearch/utils';
import TraceLogList from '@/pages/tracePage/Detail/Content/LogList';
import { getLogSessionKey, getLogSessionTotal, getLogSessionQuery, LogClusterItem, getLogTemplateField } from '@/services/log';
import type { LogFilter } from '../LogSearch/types';
import styles from './index.module.less';
import { InfoCircleOutlined } from '@ant-design/icons';

interface LogClusterProps {
  filter: LogFilter;
  active?: boolean;
  /** 前端/后端日志区分：frontend 取 fe_service_name，backend 取 service_name */
  feType?: 'frontend' | 'backend';
  /** 固定聚类查询条件；设置后不受输入状态影响 */
  fixedQuery?: string;
  /** 是否显示查询栏 */
  showSearchBar?: boolean;
}

/** 模板详情日志样本强制展示的字段 */
const CLUSTER_LOG_VISIBLE_FIELDS = ['severity_text', 'event.name'];

/** 占位符 Popover 内容：点击时调用接口获取字段值分布 */
const PlaceholderPopoverContent: React.FC<{
  query: string;
  start: number;
  end: number;
  placeHolderIndex: number;
  template: string;
}> = ({ query, start, end, placeHolderIndex, template }) => {
  const [loading, setLoading] = useState(true);
  const [values, setValues] = useState<string[]>([]);

  useEffect(() => {
    if (!query) {
      setLoading(false);
      setValues([]);
      return;
    }
    let cancelled = false;
    setLoading(true);
    getLogTemplateField({ query, start, end, placeHolderIndex, template })
      .then((res) => {
        if (!cancelled) {
          setValues(res?.dat || []);
        }
      })
      .catch(() => {
        if (!cancelled) setValues([]);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [query, start, end, placeHolderIndex]);

  const stopPropagation = (e: React.MouseEvent) => e.stopPropagation();

  if (loading) {
    return (
      <div style={{ textAlign: 'center', padding: '12px 24px' }} onClick={stopPropagation}>
        <Spin size='small' />
      </div>
    );
  }

  if (values.length === 0) {
    return (
      <div style={{ color: 'rgba(0,0,0,0.45)', padding: '4px 0' }} onClick={stopPropagation}>
        暂无数据
      </div>
    );
  }

  return (
    <div style={{ maxHeight: 300, overflowY: 'auto', overflowX: 'auto', minWidth: 200, maxWidth: 400 }} onClick={stopPropagation}>
      <table style={{ width: '100%', borderCollapse: 'collapse' }}>
        <tbody>
          {values.map((v: any, i) => (
            <tr key={i} style={{ borderBottom: i < values.length - 1 ? '1px solid #f0f0f0' : 'none' }}>
              <td style={{ whiteSpace: 'nowrap', padding: '4px 12px 4px 0', fontSize: 13 }}>{v.matchValue}</td>
              <td style={{ whiteSpace: 'nowrap', padding: '4px 0', textAlign: 'right', position: 'sticky', right: 0, background: '#fff' }}>
                <Tag color='blue' style={{ margin: 0 }}>
                  {v.count}
                </Tag>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
};

/** 将模板文本中 <...> 包裹的部分用橙色渲染，hover 时整体变蓝；占位符可点击弹出字段值分布 */
const TemplateText: React.FC<{
  val: string;
  query: string;
  start: number;
  end: number;
  template: string;
}> = ({ val, query, start, end, template }) => {
  const [hovered, setHovered] = React.useState(false);

  const parts = val.split(/(<[^>]*>)/g);

  // 计算每个 part 对应的占位符索引
  let placeholderIdx = 0;

  return (
    <span style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-all' }} onMouseEnter={() => setHovered(true)} onMouseLeave={() => setHovered(false)}>
      {parts.map((part, i) => {
        if (/^<[^>]*>$/.test(part)) {
          const currentIdx = placeholderIdx++;
          return (
            <span key={i} onClick={(e) => e.stopPropagation()}>
              <Popover
                trigger='click'
                title={<span onClick={(e) => e.stopPropagation()}>字段值分布</span>}
                destroyTooltipOnHide
                getPopupContainer={() => document.body}
                content={<PlaceholderPopoverContent query={query} start={start} end={end} placeHolderIndex={currentIdx} template={template} />}
              >
                <span style={{ color: '#f57e22', cursor: 'pointer', textDecoration: 'underline', textDecorationStyle: 'dashed' }}>{part}</span>
              </Popover>
            </span>
          );
        }
        return (
          <span key={i} style={{ color: hovered ? '#1890ff' : undefined }}>
            {part}
          </span>
        );
      })}
    </span>
  );
};

const LogCluster: React.FC<LogClusterProps> = ({ filter, active = true, feType = 'backend', fixedQuery, showSearchBar = true }) => {
  const [query, setQuery] = useState(fixedQuery ?? '');
  const executedQueryRef = useRef(fixedQuery ?? '');

  useEffect(() => {
    if (fixedQuery === undefined) return;
    setQuery(fixedQuery);
    executedQueryRef.current = fixedQuery;
  }, [fixedQuery]);

  // 前端日志取 fe_service_name，后端日志取 service_name（参考 LogSearch）
  const serviceName = useMemo(() => {
    return feType === 'frontend' ? filter.fe_service_name || '' : filter.service_name;
  }, [feType, filter.fe_service_name, filter.service_name]);

  // 归一化 filter：保证传给子 hooks 的 service_name 字段是正确值
  const normalizedFilter = useMemo(
    () => ({
      ...filter,
      service_name: serviceName,
    }),
    [filter, serviceName],
  );

  const { allFields, getFieldValuesAsync } = useFieldConfig({ filter: normalizedFilter, active, executedQueryRef, feType });

  const [drillTags, setDrillTags] = useState<string[]>([]);
  const [order, setOrder] = useState<'asc' | 'desc'>('desc');
  const [loading, setLoading] = useState(false);
  const [data, setData] = useState<LogClusterItem[]>([]);
  const [total, setTotal] = useState(0);
  const [logTotal, setLogTotal] = useState(0);
  const [isEnd, setIsEnd] = useState(false);
  const [pageSize, setPageSize] = useState(20);

  // 保存上次 sessionKey，供分页和继续分析复用
  const sessionKeyRef = useRef<string>('');

  // 模板详情 Drawer 状态
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [selectedCluster, setSelectedCluster] = useState<LogClusterItem | null>(null);

  /** 情况一：初始化 / 点击查询 —— 调用全部 3 个接口 */
  const fetchCluster = useCallback(async () => {
    const { service_name, namespace, range } = normalizedFilter;
    if (!service_name || !namespace || !range) return;

    const { start, end } = parseRange({
      start: range.start as any,
      end: range.end as any,
    });

    setLoading(true);
    try {
      const fullQuery = buildLogQuery(normalizedFilter, fixedQuery ?? executedQueryRef.current);
      const { dat: sessionKey } = await getLogSessionKey({
        query: fullQuery,
        start: moment(start).valueOf(),
        end: moment(end).valueOf(),
      });
      sessionKeyRef.current = String(sessionKey);

      const totalData = await getLogSessionTotal({ sessionKey: sessionKeyRef.current });
      setLogTotal(totalData.dat.offset);
      setIsEnd(totalData.dat.isEnd);

      const pageData = await getLogSessionQuery({ sessionKey: sessionKeyRef.current, page: 1, pageSize });
      setData(pageData.dat.list);
      setTotal(pageData.dat.total);
    } catch (e) {
      setData([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }, [normalizedFilter, pageSize, fixedQuery]);

  /** 情况二：分页 —— 只调用 getLogSessionQuery，复用已有 sessionKey */
  const handlePageChange = useCallback(async (page: number, ps: number) => {
    if (!sessionKeyRef.current) return;
    setPageSize(ps);
    setLoading(true);
    try {
      const pageData = await getLogSessionQuery({ sessionKey: sessionKeyRef.current, page, pageSize: ps });
      setData(pageData.dat.list);
      setTotal(pageData.dat.total);
    } catch (e) {
      setData([]);
    } finally {
      setLoading(false);
    }
  }, []);

  /** 情况三：继续分析 —— 调用 getLogSessionTotal，再刷新第一页数据 */
  const handleLoadMore = useCallback(async () => {
    if (!sessionKeyRef.current) return;
    setLoading(true);
    try {
      const totalData = await getLogSessionTotal({ sessionKey: sessionKeyRef.current });
      setLogTotal(totalData.dat.offset);
      setIsEnd(totalData.dat.isEnd);

      const pageData = await getLogSessionQuery({ sessionKey: sessionKeyRef.current, page: 1, pageSize });
      setData(pageData.dat.list);
      setTotal(pageData.dat.total);
    } catch (e) {
      // ignore
    } finally {
      setLoading(false);
    }
  }, [pageSize]);

  const handleSearch = useCallback(() => {
    executedQueryRef.current = query;
    fetchCluster();
  }, [query, fetchCluster]);

  // filter 变化时自动查询
  useEffect(() => {
    if (!active) return;
    const { service_name, namespace, range } = normalizedFilter;
    if (!service_name || !namespace || !range) return;
    fetchCluster();
  }, [normalizedFilter.service_name, normalizedFilter.namespace, normalizedFilter.range, active]);

  // 排序变化时重新查询
  useEffect(() => {
    if (!active) return;
    fetchCluster();
  }, [order]);

  const tagOptions = allFields.map((f) => ({ label: f.value, value: f.value }));

  const handleViewLogs = useCallback((record: LogClusterItem) => {
    setSelectedCluster(record);
    setDrawerOpen(true);
  }, []);

  const columns = [
    {
      title: '日志条数',
      dataIndex: 'count',
      key: 'count',
      width: 120,
      sorter: false,
    },
    {
      title: '日志模板',
      dataIndex: 'template',
      key: 'template',
      render: (val: string, record: LogClusterItem) => {
        // 计算时间范围
        const { range } = normalizedFilter;
        let startMs = 0;
        let endMs = 0;
        if (range) {
          const { start: s, end: e } = parseRange({ start: range.start as any, end: range.end as any });
          startMs = moment(s).valueOf();
          endMs = moment(e).valueOf();
        }
        // 构建完整 query（与 clusterLogQuery 逻辑一致）
        const baseQuery = buildLogQuery(normalizedFilter, fixedQuery ?? executedQueryRef.current);
        const templateQuery = record.logQl ? (baseQuery ? `${baseQuery} | ${record.logQl}` : record.logQl) : '';

        return (
          <div
            style={{ cursor: 'pointer' }}
            onClick={() => {
              handleViewLogs(record);
            }}
          >
            <TemplateText val={val} query={templateQuery} start={startMs} end={endMs} template={val} />
          </div>
        );
      },
    },
    {
      title: '操作',
      key: 'action',
      width: 100,
      align: 'right' as const,
      render: (_: unknown, record: LogClusterItem) => (
        <Button type='link' size='small' onClick={() => handleViewLogs(record)}>
          查看日志
        </Button>
      ),
    },
  ];

  // 构建 Drawer 中 TraceLogList 的 query，logQl 作为 _msg 内容处理
  const clusterLogQuery = useMemo(() => {
    if (!selectedCluster?.logQl) return '';
    const baseQuery = buildLogQuery(normalizedFilter, fixedQuery ?? executedQueryRef.current);
    return baseQuery ? `${baseQuery} | ${selectedCluster.logQl}` : selectedCluster.logQl;
  }, [selectedCluster, normalizedFilter, fixedQuery]);

  return (
    <div className={styles.logCluster}>
      {/* 搜索栏 */}
      {showSearchBar && (
        <SearchBar
          query={query}
          onQueryChange={setQuery}
          onSearch={handleSearch}
          loading={loading}
          allFields={allFields}
          getFieldValuesAsync={getFieldValuesAsync}
        />
      )}

      {/* 下钻 tags + 统计 + 排序 */}
      <div className={styles.toolbar}>
        <Space size={8} align='center'>
          {/* <span className={styles.label}>下钻tags</span>
          <Select
            mode='multiple'
            allowClear
            placeholder='请选择下钻tags'
            options={tagOptions}
            value={drillTags}
            onChange={(val) => {
              setDrillTags(val);
              setPage(1);
              setTimeout(() => fetchCluster(1, pageSize), 0);
            }}
            style={{ minWidth: 200 }}
            maxTagCount='responsive'
          /> */}
          {logTotal > 0 && <span className={styles.stat}>共分析{logTotal}条日志</span>}
          {loading ? (
            <span style={{ color: '#1890ff', fontSize: 14 }}>分析中...</span>
          ) : (
            <Tooltip title='由于当前日志量较大，先对前1000条进行分析，可点击按钮摄入更多日志样本继续分析'>
              <Button type='link' icon={<InfoCircleOutlined />} onClick={handleLoadMore} disabled={isEnd}>
                继续分析
              </Button>
            </Tooltip>
          )}
        </Space>
      </div>

      {/* 说明文字 */}
      <div className={styles.desc}>
        对日志正文进行聚类分析，相同结构的日志会合并为一个模板，并可查看各参数的分布情况，有助于分析是否有异常日志出现，或分析哪类日志占用过多成本
      </div>

      {/* 表格 */}
      <div className={styles.tableWrapper}>
        <Table
          rowKey={(_, idx) => String(idx)}
          columns={columns}
          dataSource={data}
          loading={loading}
          pagination={{
            total,
            pageSize,
            showTotal: (t) => `共 ${t} 条`,
            showSizeChanger: true,
            pageSizeOptions: ['10', '20', '50', '100'],
            onChange: handlePageChange,
          }}
          size='middle'
          scroll={{ y: 'calc(100vh - 450px)' }}
        />
      </div>

      {/* 模板详情 Drawer */}
      <Drawer
        title='模板详情'
        width='80%'
        open={drawerOpen}
        onClose={() => {
          setDrawerOpen(false);
          setSelectedCluster(null);
        }}
        destroyOnClose
      >
        {selectedCluster && (
          <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
            {/* 日志模板 */}
            <div style={{ marginBottom: 16 }}>
              <Typography.Title level={5} style={{ marginBottom: 8 }}>
                日志模板
              </Typography.Title>
              <div
                style={{
                  background: '#f5f5f5',
                  padding: '12px 16px',
                  borderRadius: 6,
                  whiteSpace: 'pre-wrap',
                  wordBreak: 'break-all',
                  fontSize: 13,
                  lineHeight: '20px',
                }}
              >
                {selectedCluster.template}
              </div>
            </div>

            {/* 日志样本 */}
            <div style={{ flex: 1, overflow: 'hidden' }}>
              <Typography.Title level={5} style={{ marginBottom: 8 }}>
                日志样本
              </Typography.Title>
              <div style={{ height: 'calc(100% - 32px)' }}>
                <TraceLogList
                  query={clusterLogQuery}
                  sortType={1}
                  showFieldControl
                  showOperation={false}
                  feType={feType}
                  additionalVisibleFields={CLUSTER_LOG_VISIBLE_FIELDS}
                />
              </div>
            </div>
          </div>
        )}
      </Drawer>
    </div>
  );
};

export default LogCluster;
