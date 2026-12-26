import React, { useEffect, useMemo, useState } from 'react';
import { Table, Tabs } from 'antd';
import { useHistory } from 'react-router-dom';
import { fetchInstantVector } from '@/pages/frontend/services/metrics';
import { getTimeRange } from '@/utils';
import styles from './ApiUrlStatsCard.module.less';

interface ApiUrlStatsCardProps {
  filter: any;
  search: any;
  baseMetricName?: string;
  title?: string;
  groupOptions?: ApiGroupOption[];
  defaultGroupBy?: string;
  pvOnly?: boolean;
}

interface ApiUrlRow {
  groupValue: string;
  total: number;
  retcodeErr: number;
  httpStatusErr: number;
  successRate: number;
}

interface ApiGroupOption {
  label: string;
  value: string;
  metricLabelKey: string;
}

const DEFAULT_API_GROUP_OPTIONS: ApiGroupOption[] = [
  { label: 'status', value: 'status', metricLabelKey: 'status' },
  { label: 'ret', value: 'ret', metricLabelKey: 'ret' },
  { label: 'apiURL', value: 'url', metricLabelKey: 'url' },
  { label: 'OS平台', value: 'platform', metricLabelKey: 'platform' },
  { label: '品牌', value: 'brand', metricLabelKey: 'brand' },
  { label: '机型', value: 'device', metricLabelKey: 'device' },
  { label: '浏览器', value: 'browser', metricLabelKey: 'browser' },
];

function ApiUrlStatsCard(props: ApiUrlStatsCardProps) {
  const { filter, search, baseMetricName = 'fe_api_log_cnt', title = 'API URL 统计', groupOptions, defaultGroupBy, pvOnly = false } = props;
  const history = useHistory();
  const currentGroupOptions = useMemo(() => (groupOptions && groupOptions.length ? groupOptions : DEFAULT_API_GROUP_OPTIONS), [groupOptions]);
  const [apiGroupBy, setApiGroupBy] = useState<string>(defaultGroupBy || currentGroupOptions?.[0]?.value || 'url');
  const [tableData, setTableData] = useState<ApiUrlRow[]>([]);
  const [tableLoading, setTableLoading] = useState(false);

  useEffect(() => {
    if (!currentGroupOptions.length) return;
    if (currentGroupOptions.some((item) => item.value === apiGroupBy)) return;

    if (defaultGroupBy && currentGroupOptions.some((item) => item.value === defaultGroupBy)) {
      setApiGroupBy(defaultGroupBy);
      return;
    }

    setApiGroupBy(currentGroupOptions[0].value);
  }, [apiGroupBy, currentGroupOptions, defaultGroupBy]);

  const buildPromLabel = () => {
    const labels = [`service_name=~"${filter.fe_service_name || ''}"`, `service_namespace=~"${filter.namespace || ''}"`];
    (search.left?.labels || []).forEach((label: any) => {
      if (!label || label.label_key === 'service_name') return;
      const values = (label.values || []).filter((v: any) => v !== undefined && v !== null && v !== '');
      if (!values.length) return;
      labels.push(`${label.label_key}=~"${values.join('|')}"`);
    });
    return labels.join(', ');
  };

  useEffect(() => {
    if (!filter.fe_service_name || !filter.namespace || !filter.range) {
      setTableData([]);
      return;
    }

    const groupOption = currentGroupOptions.find((item) => item.value === apiGroupBy) || currentGroupOptions[0] || DEFAULT_API_GROUP_OPTIONS[0];
    const groupKey = groupOption.metricLabelKey;

    const [start, end] = getTimeRange(filter.range);
    const rangeStr = `${end - start}s`;
    const label = buildPromLabel();

    const totalQl = `sum by (${groupKey}) (increase(${baseMetricName}{${label}}[${rangeStr}]))`;
    const retErrQl = `sum by (${groupKey}) (increase(fe_api_retcode_err_cnt{${label}}[${rangeStr}]))`;
    const statusErrQl = `sum by (${groupKey}) (increase(fe_api_status_err_cnt{${label}}[${rangeStr}]))`;
    const successQl = `1 - ((sum by (${groupKey}) (increase(fe_api_status_err_cnt{${label}}[${rangeStr}])) or on(${groupKey}) sum by (${groupKey}) (increase(${baseMetricName}{${label}}[${rangeStr}])) * 0) / clamp_min(sum by (${groupKey}) (increase(${baseMetricName}{${label}}[${rangeStr}])), 1))`;

    setTableLoading(true);
    const requests = pvOnly
      ? [fetchInstantVector(totalQl, start, end)]
      : [
          fetchInstantVector(totalQl, start, end),
          fetchInstantVector(retErrQl, start, end),
          fetchInstantVector(statusErrQl, start, end),
          fetchInstantVector(successQl, start, end),
        ];

    Promise.all(requests)
      .then((resList) => {
        const totals = (resList[0] || []) as any[];
        const retErrs = pvOnly ? [] : ((resList[1] || []) as any[]);
        const statusErrs = pvOnly ? [] : ((resList[2] || []) as any[]);
        const rates = pvOnly ? [] : ((resList[3] || []) as any[]);
        const map = new Map<string, ApiUrlRow>();
        const ensure = (groupValue: string) => {
          if (!map.has(groupValue)) {
            map.set(groupValue, { groupValue, total: 0, retcodeErr: 0, httpStatusErr: 0, successRate: 0 });
          }
          return map.get(groupValue)!;
        };

        totals.forEach((item) => {
          const groupValue = item.labels?.[groupKey];
          if (!groupValue) return;
          ensure(groupValue).total = item.value;
        });
        retErrs.forEach((item) => {
          const groupValue = item.labels?.[groupKey];
          if (!groupValue) return;
          ensure(groupValue).retcodeErr = item.value;
        });
        statusErrs.forEach((item) => {
          const groupValue = item.labels?.[groupKey];
          if (!groupValue) return;
          ensure(groupValue).httpStatusErr = item.value;
        });

        if (groupKey === 'status') {
          map.forEach((row, status) => {
            if (status !== '200') {
              row.total = row.httpStatusErr;
            }
          });
        }

        rates.forEach((item) => {
          const groupValue = item.labels?.[groupKey];
          if (!groupValue) return;
          ensure(groupValue).successRate = item.value;
        });

        setTableData(Array.from(map.values()).sort((a, b) => b.total - a.total));
      })
      .catch((err) => {
        console.error('获取 API URL 表格失败:', err);
        setTableData([]);
      })
      .finally(() => {
        setTableLoading(false);
      });
  }, [apiGroupBy, baseMetricName, filter.fe_service_name, filter.namespace, filter.range, search, currentGroupOptions]);

  const jumpToLogsByGroup = (groupValue: string) => {
    const groupOption = currentGroupOptions.find((item) => item.value === apiGroupBy) || currentGroupOptions[0] || DEFAULT_API_GROUP_OPTIONS[0];
    const groupKey = groupOption.metricLabelKey;
    const safeValue = String(groupValue || '').replace(/"/g, '\\"');

    const fieldMap = {
      url: 'url.path',
      from: 'url.path',
      status: 'http.response.status_code',
      ret: 'http.response.retcode',
      netType: 'network.connection.type',
      platform: 'browser.platform',
      brand: 'device.brand',
      device: 'device.type',
      browser: 'browser.name',
      osVersion: 'os.type',
      uid: 'user.id',
    } as Record<string, string>;

    const logField = fieldMap[groupKey] || groupKey;
    const query = `event.name:browser.http AND ${logField}:"${safeValue}"`;
    const to = `/frontend-monitor/apm?type=log&logQuery=${encodeURIComponent(query)}`;
    history.push(to);
  };

  const currentApiGroup = currentGroupOptions.find((item) => item.value === apiGroupBy) || currentGroupOptions[0] || DEFAULT_API_GROUP_OPTIONS[0];

  const columns = useMemo(() => {
    const baseColumns = [
      {
        title: currentApiGroup.label,
        dataIndex: 'groupValue',
        key: 'groupValue',
        ellipsis: true,
        render: (text: string) => (
          <a
            onClick={(e) => {
              e.preventDefault();
              jumpToLogsByGroup(text);
            }}
          >
            {text}
          </a>
        ),
      },
      {
        title: pvOnly ? 'PV' : '总请求',
        dataIndex: 'total',
        key: 'total',
        width: 120,
        sorter: (a: ApiUrlRow, b: ApiUrlRow) => a.total - b.total,
        defaultSortOrder: 'descend' as const,
        render: (v: number) => Math.round(v).toLocaleString(),
      },
    ];

    if (pvOnly) {
      return baseColumns;
    }

    return [
      ...baseColumns,
      {
        title: 'retcode异常',
        dataIndex: 'retcodeErr',
        key: 'retcodeErr',
        width: 130,
        sorter: (a: ApiUrlRow, b: ApiUrlRow) => a.retcodeErr - b.retcodeErr,
        render: (v: number) => {
          const val = Math.round(v);
          return <span className={val > 0 ? styles.failCount : ''}>{val.toLocaleString()}</span>;
        },
      },
      {
        title: 'http status异常',
        dataIndex: 'httpStatusErr',
        key: 'httpStatusErr',
        width: 150,
        sorter: (a: ApiUrlRow, b: ApiUrlRow) => a.httpStatusErr - b.httpStatusErr,
        render: (v: number) => {
          const val = Math.round(v);
          return <span className={val > 0 ? styles.failCount : ''}>{val.toLocaleString()}</span>;
        },
      },
      {
        title: '成功率',
        dataIndex: 'successRate',
        key: 'successRate',
        width: 130,
        sorter: (a: ApiUrlRow, b: ApiUrlRow) => a.successRate - b.successRate,
        render: (v: number) => `${(Math.max(0, Math.min(1, Number(v) || 0)) * 100).toFixed(3)}%`,
      },
    ];
  }, [currentApiGroup.label, pvOnly]);

  return (
    <div className={styles.apiUrlSection}>
      <div className={styles.apiUrlHeader}>
        <span className={styles.apiUrlTitle}>{title}</span>
      </div>

      <Tabs
        className={styles.groupTabs}
        size='small'
        activeKey={apiGroupBy}
        onChange={setApiGroupBy}
        items={currentGroupOptions.map((item) => ({ key: item.value, label: item.label }))}
      />
      <Table
        size='small'
        rowKey='groupValue'
        columns={columns}
        dataSource={tableData}
        loading={tableLoading}
        pagination={{ pageSize: 10, showSizeChanger: false }}
        scroll={{ x: 980, y: 360 }}
      />
    </div>
  );
}

export default ApiUrlStatsCard;
