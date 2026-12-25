import React, { useState, useCallback } from 'react';
import { Button, Tooltip } from 'antd';
import { SearchOutlined } from '@ant-design/icons';
import QueryBuilder, { IQuickFilterGroup } from '../QueryBuilder';
import type { FieldNameItem } from '../../types';
import styles from './index.module.less';

/** 历史搜索记录存储 key */
const HISTORY_KEY = 'log_search_history';
/** 最多保留的历史条数 */
const MAX_HISTORY = 10;

function loadHistory(): string[] {
  try {
    const raw = localStorage.getItem(HISTORY_KEY);
    const list = raw ? JSON.parse(raw) : [];
    return Array.isArray(list) ? list.filter((item): item is string => typeof item === 'string' && !!item.trim()) : [];
  } catch {
    return [];
  }
}

function saveHistory(list: string[]): void {
  try {
    localStorage.setItem(HISTORY_KEY, JSON.stringify(list.slice(0, MAX_HISTORY)));
  } catch {
    // ignore
  }
}

interface SearchBarProps {
  query: string;
  onQueryChange: (query: string) => void;
  onSearch: () => void;
  onTail?: () => void;
  loading?: boolean;
  tailDisabled?: boolean;
  /** 所有可用字段（来自 useFieldConfig） */
  allFields?: FieldNameItem[];
  /** 异步获取字段值（来自 useFieldConfig） */
  getFieldValuesAsync?: (fieldName: string, filterText?: string) => Promise<{ value: string; hits: number }[]>;
  /** 前端监控快捷筛选配置（feType=frontend 时传入，在 QueryBuilder 面板中展示） */
  quickFilters?: IQuickFilterGroup[];
}

const SearchBar: React.FC<SearchBarProps> = ({
  query,
  onQueryChange,
  onSearch,
  loading = false,
  allFields = [],
  getFieldValuesAsync,
  quickFilters,
}) => {
  const [history, setHistory] = useState<string[]>(() => loadHistory());

  // 搜索时记录历史（去重、最新在前、最多保留 MAX_HISTORY 条）
  const handleSearch = useCallback(() => {
    const trimmed = query.trim();
    if (trimmed) {
      const next = [trimmed, ...history.filter((item) => item !== trimmed)].slice(0, MAX_HISTORY);
      setHistory(next);
      saveHistory(next);
    }
    onSearch();
  }, [query, onSearch, history]);

  // 点击历史记录：仅回填输入框，由用户再确认查询，避免与父组件异步 state 冲突
  const handleHistorySelect = useCallback(
    (h: string) => {
      onQueryChange(h);
    },
    [onQueryChange],
  );

  return (
    <div className={styles.searchBar}>
      <div className={styles.inputWrapper}>
        <QueryBuilder
          query={query}
          onQueryChange={onQueryChange}
          onSearch={handleSearch}
          allFields={allFields}
          getFieldValuesAsync={getFieldValuesAsync}
          quickFilters={quickFilters}
          history={history}
          onHistorySelect={handleHistorySelect}
        />
      </div>

      <div className={styles.actions}>
        <Tooltip title='Enter'>
          <Button type='primary' icon={<SearchOutlined />} onClick={handleSearch} loading={loading}>
            查询
          </Button>
        </Tooltip>
      </div>
    </div>
  );
};

export default SearchBar;
