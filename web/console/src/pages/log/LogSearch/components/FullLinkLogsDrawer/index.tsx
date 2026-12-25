import React, { useState, useMemo } from 'react';
import { Drawer, Radio, Space } from 'antd';
import { SortAscendingOutlined, SortDescendingOutlined } from '@ant-design/icons';
import TraceLogList from '@/pages/tracePage/Detail/Content/LogList';
import QueryBuilder from '../QueryBuilder';
import { buildFieldFilter } from '../../utils';
import styles from './index.module.less';

interface FullLinkLogsDrawerProps {
  open: boolean;
  traceId: string | null;
  /** 当前点击日志的时间，用于计算查询时间范围（前后半小时） */
  logTime?: string;
  onClose: () => void;
  /** 所有可用字段（用于 QueryBuilder 字段联想） */
  allFields?: import('../../types').FieldNameItem[];
  /** 异步获取字段值（用于 QueryBuilder 值补全） */
  getFieldValuesAsync?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
}

const FullLinkLogsDrawer: React.FC<FullLinkLogsDrawerProps> = ({ open, traceId, logTime, onClose, allFields, getFieldValuesAsync }) => {
  const [sortType, setSortType] = useState(1); // 1: 倒序, 0: 升序
  const [searchQuery, setSearchQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');

  // 根据当前日志时间计算前后半小时的时间范围（微秒）
  const timeRange = useMemo(() => {
    if (!logTime) return undefined;
    const HALF_HOUR_MS = 30 * 60 * 1000; // 半小时的毫秒数
    let timestamp: number;

    if (typeof logTime === 'string' && /^\d+$/.test(logTime)) {
      // 纯数字字符串，视为毫秒时间戳
      timestamp = Number(logTime);
    } else {
      // ISO 时间字符串
      timestamp = new Date(logTime).getTime();
    }

    if (isNaN(timestamp)) return undefined;

    return {
      start: (timestamp - HALF_HOUR_MS) * 1000, // 转为微秒
      end: (timestamp + HALF_HOUR_MS) * 1000,
    };
  }, [logTime]);

  const handleSearchChange = (value: string) => {
    setSearchQuery(value);
  };

  const handleSearch = () => {
    setDebouncedQuery(searchQuery.trim());
  };

  const handleAddFilter = (field: string, value: string) => {
    const newFilter = buildFieldFilter(field, value);
    const next = searchQuery ? `${searchQuery} AND ${newFilter}` : newFilter;
    setSearchQuery(next);
    setDebouncedQuery(next.trim());
  };

  return (
    <Drawer
      title={
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <span>全链路日志</span>
          <Space>
            <div style={{ width: 600 }}>
              <QueryBuilder
                query={searchQuery}
                onQueryChange={handleSearchChange}
                onSearch={handleSearch}
                placeholder='搜索日志内容'
                allFields={allFields}
                getFieldValuesAsync={getFieldValuesAsync}
              />
            </div>
            <Radio.Group value={sortType} onChange={(e) => setSortType(e.target.value)} size='small' buttonStyle='solid'>
              <Radio.Button value={1}>
                <SortDescendingOutlined /> 倒序
              </Radio.Button>
              <Radio.Button value={0}>
                <SortAscendingOutlined /> 升序
              </Radio.Button>
            </Radio.Group>
          </Space>
        </div>
      }
      headerStyle={{ padding: '10px 20px' }}
      width='80%'
      open={open}
      onClose={onClose}
      destroyOnClose
      afterOpenChange={(visible) => {
        if (!visible) {
          setSearchQuery('');
          setDebouncedQuery('');
        }
      }}
      className={styles.fullLinkLogsDrawer}
    >
      {traceId && (
        <TraceLogList
          traceID={traceId}
          traceStartTime={timeRange?.start}
          traceEndTime={timeRange?.end}
          query={debouncedQuery ? `trace_id:${traceId} AND ${debouncedQuery}` : `trace_id:${traceId}`}
          sortType={sortType}
          onSortChange={setSortType}
          showFieldControl
          onAddFilter={handleAddFilter}
        />
      )}
    </Drawer>
  );
};

export default FullLinkLogsDrawer;
