import { useState, useEffect, useCallback, useRef, useMemo, MutableRefObject } from 'react';
import { message } from 'antd';
import { timeRangeUnix, IRawTimeRange } from '@/components/TimeRangePicker';
import { getFieldNames, getFieldValues } from '@/services/log';
import type { LogFilter, FieldNameItem } from '../types';
import { DEFAULT_VISIBLE_FIELDS, FRONTEND_DEFAULT_VISIBLE_FIELDS } from '../constants';

/** 缓存数据结构 */
interface FieldConfigCache {
  selectedFields: string[];
  updatedAt: number;
}

/** 字段配置缓存键前缀 */
const FIELD_CONFIG_CACHE_KEY_PREFIX = 'log_field_config';
/** 字段配置变更事件名 */
const FIELD_CONFIG_CHANGE_EVENT = 'log_field_config_change';

interface FieldConfigChangeDetail {
  key: string;
  fields: string[];
}

const getFieldConfigCacheKey = (serviceName: string, namespace: string, feType: 'frontend' | 'backend'): string => {
  return `${FIELD_CONFIG_CACHE_KEY_PREFIX}_${feType}_${serviceName}_${namespace}`;
};

/**
 * 从 localStorage 加载字段配置
 */
const loadFromCache = (cacheKey: string): string[] | null => {
  try {
    const cached = localStorage.getItem(cacheKey);
    if (cached) {
      const data: FieldConfigCache = JSON.parse(cached);
      return data.selectedFields;
    }
  } catch (error) {
    console.warn('加载字段配置缓存失败:', error);
  }
  return null;
};

/**
 * 保存字段配置到 localStorage
 */
const saveToCache = (cacheKey: string, fields: string[]): void => {
  try {
    const data: FieldConfigCache = {
      selectedFields: fields,
      updatedAt: Date.now(),
    };
    localStorage.setItem(cacheKey, JSON.stringify(data));

    // 派发自定义事件通知其他组件
    const event = new CustomEvent<FieldConfigChangeDetail>(FIELD_CONFIG_CHANGE_EVENT, { detail: { key: cacheKey, fields } });
    window.dispatchEvent(event);
  } catch (error) {
    console.warn('保存字段配置缓存失败:', error);
  }
};

interface UseFieldConfigOptions {
  filter: LogFilter;
  active?: boolean;
  /** 已执行的搜索语句的 ref，用于字段值查询时拼接搜索条件（通过 ref 避免闭包问题） */
  executedQueryRef?: MutableRefObject<string>;
  /** 已执行的搜索语句（用于根据条件动态补充展示字段） */
  executedQuery?: string;
  /** 前端/后端日志区分：前端日志默认选中 tags.type */
  feType?: 'frontend' | 'backend';
}

interface UseFieldConfigResult {
  /** 所有可用字段（带 hits） */
  allFields: FieldNameItem[];
  /** 已选字段名列表（有序） */
  selectedFields: string[];
  /** 更新已选字段 */
  updateSelectedFields: (fields: string[]) => void;
  /** 加载状态 */
  loading: boolean;
  /** 重新加载字段列表 */
  reload: () => Promise<void>;
  /** 获取字段值枚举，filterText 会拼入 query 参数进行接口过滤，withExecutedQuery 控制是否拼接已执行的搜索语句（默认 true） */
  getFieldValuesAsync: (fieldName: string, filterText?: string, withExecutedQuery?: boolean) => Promise<{ value: string; hits: number }[]>;
}

const API_TYPE_FILTER_RE = /(^|\s|\||\()(?:event\.name\s*:\s*"?browser\.http"?|tags\.type\s*:\s*"?api"?)(?=$|\s|\)|\||AND|OR)/i;

const insertAfterKey = (list: string[], anchor: string, item: string): string[] => {
  const rest = list.filter((f) => f !== item);
  const idx = rest.indexOf(anchor);
  return idx !== -1 ? [...rest.slice(0, idx + 1), item, ...rest.slice(idx + 1)] : [...rest, item];
};

const pickPreferredKey = (fieldNames: string[], primary: string, fallback: string): string =>
  fieldNames.includes(primary) ? primary : fallback;

const arraysEqual = (a: string[], b: string[]): boolean => a.length === b.length && a.every((v, i) => v === b[i]);

function resolveFrontendApiSelectedFields(
  selectedFields: string[],
  fieldNames: string[],
  executedQuery = '',
): { next: string[]; persistDefault?: boolean } | null {
  const statusKey = pickPreferredKey(fieldNames, 'http.response.status_code', 'tags.status');
  if (!fieldNames.includes(statusKey) || selectedFields.length === 0) return null;

  const visible = selectedFields.filter((f) => f !== '_time');
  if (visible.length === 1 && visible[0] === statusKey) {
    const defaults = FRONTEND_DEFAULT_VISIBLE_FIELDS.filter((f) => fieldNames.includes(f));
    return { next: defaults.length ? defaults : fieldNames.slice(0, 3), persistDefault: true };
  }
  if (!API_TYPE_FILTER_RE.test(executedQuery)) return null;

  const urlKey = pickPreferredKey(fieldNames, 'url.path', 'tags.url');
  const next = insertAfterKey(selectedFields, urlKey, statusKey);
  return arraysEqual(next, selectedFields) ? null : { next };
}

/**
 * 字段配置管理 Hook
 *
 * 功能：
 * 1. 从接口加载可用字段列表
 * 2. 管理已选字段（支持缓存）
 * 3. 预留字段值枚举接口
 */
export const useFieldConfig = ({
  filter,
  active = true,
  executedQueryRef,
  executedQuery = '',
  feType = 'backend',
}: UseFieldConfigOptions): UseFieldConfigResult => {
  const [allFields, setAllFields] = useState<FieldNameItem[]>([]);
  const [selectedFields, setSelectedFields] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);

  // 防止重复请求
  const loadingRef = useRef(false);

  // 内部备用 ref，当外部未传入 executedQueryRef 时使用
  const internalExecutedQueryRef = useRef('');
  // 取实际使用的 ref
  const activeExecutedQueryRef = executedQueryRef ?? internalExecutedQueryRef;

  const cacheKey = useMemo(() => {
    const { service_name, namespace } = filter;
    if (!service_name || !namespace) return '';
    return getFieldConfigCacheKey(service_name, namespace, feType);
  }, [filter.service_name, filter.namespace, feType]);

  // 监听本地缓存变化（用于多组件同步）
  useEffect(() => {
    if (!cacheKey) return;

    const handleConfigChange = (e: CustomEvent<FieldConfigChangeDetail>) => {
      const detail = e.detail;
      if (!detail || detail.key !== cacheKey || !Array.isArray(detail.fields)) {
        return;
      }

      const newFields = detail.fields;
      setSelectedFields((prev) => {
        // 简单的浅比较，如果相同则不更新
        if (prev.length === newFields.length && prev.every((f, i) => f === newFields[i])) {
          return prev;
        }
        return newFields;
      });
    };

    window.addEventListener(FIELD_CONFIG_CHANGE_EVENT, handleConfigChange as EventListener);
    return () => {
      window.removeEventListener(FIELD_CONFIG_CHANGE_EVENT, handleConfigChange as EventListener);
    };
  }, [cacheKey]);

  /**
   * 加载可用字段列表
   */
  const loadFields = useCallback(async () => {
    const { service_name, namespace, range } = filter;

    // 必须有 service_name、namespace 和 range
    if (!service_name || !namespace || !range) {
      return;
    }

    // 转换时间范围，提前检查有效性（timeRangeUnix 返回秒，接口需要毫秒）
    const { start: startSec, end: endSec } = timeRangeUnix(range as IRawTimeRange);
    if (!startSec || !endSec) {
      return;
    }

    // 防止重复请求
    if (loadingRef.current) {
      return;
    }
    loadingRef.current = true;
    setLoading(true);

    try {
      // 构建查询条件：只需要 service.name 和 service.namespace
      const query = `service.name:"${service_name}" service.namespace:"${namespace}"`;

      // 转换为毫秒时间戳
      const res = await getFieldNames({
        query,
        start: startSec * 1000,
        end: endSec * 1000,
      });

      // 接口返回格式: { data: { values: [...] } }
      const values = res?.data?.values;
      if (values && values.length > 0) {
        setAllFields(values);

        // 提取字段名列表
        const fieldNames = values.map((f) => f.value);

        const defaultFields = feType === 'frontend' ? FRONTEND_DEFAULT_VISIBLE_FIELDS : DEFAULT_VISIBLE_FIELDS;
        const defaultSelected = defaultFields.filter((f) => fieldNames.includes(f));
        const fallbackSelected = defaultSelected.length > 0 ? defaultSelected : fieldNames.slice(0, 3);

        // 尝试从缓存加载已选字段
        const cached = cacheKey ? loadFromCache(cacheKey) : null;
        if (cached && cached.length > 0) {
          // 过滤掉不存在的字段
          let validCached = cached.filter((f) => fieldNames.includes(f));
          // 前端日志：缓存中缺少 event.name 时自动追加（放在 _msg 之前）
          if (feType === 'frontend' && !validCached.includes('event.name') && fieldNames.includes('event.name')) {
            const msgIndex = validCached.indexOf('_msg');
            if (msgIndex !== -1) {
              validCached = [...validCached.slice(0, msgIndex), 'event.name', ...validCached.slice(msgIndex)];
            } else {
              validCached = [...validCached, 'event.name'];
            }
          }

          // 历史异常缓存兜底：忽略隐藏的 _time 后仅剩 tags.status 时，回退默认字段
          const visibleCached = validCached.filter((field) => field !== '_time');
          const isFrontendStatusOnly = feType === 'frontend' && visibleCached.length === 1 && visibleCached[0] === 'tags.status';
          if (validCached.length > 0 && !isFrontendStatusOnly) {
            setSelectedFields(validCached);
            return;
          }

          setSelectedFields(fallbackSelected);
          if (isFrontendStatusOnly && cacheKey) {
            saveToCache(cacheKey, fallbackSelected);
          }
          return;
        }

        // 缓存不存在时，使用默认字段
        setSelectedFields(fallbackSelected);
      } else {
        setAllFields([]);
        setSelectedFields([]);
      }
    } catch (error) {
      console.error('加载字段列表失败:', error);
      message.error('加载字段列表失败');
    } finally {
      setLoading(false);
      loadingRef.current = false;
    }
  }, [filter.service_name, filter.namespace, filter.range, feType, cacheKey]);

  /**
   * 更新已选字段
   */
  const updateSelectedFields = useCallback(
    (fields: string[]) => {
      setSelectedFields(fields);

      // 保存到缓存（仅用户手动操作时）
      if (cacheKey) {
        saveToCache(cacheKey, fields);
      }
    },
    [cacheKey],
  );

  /**
   * 获取字段值枚举
   * @param fieldName 字段名
   * @param filterText 过滤关键词，会拼入 query 参数中
   */
  const getFieldValuesAsync = useCallback(
    async (fieldName: string, filterText?: string, withExecutedQuery = true): Promise<{ value: string; hits: number }[]> => {
      const { service_name, namespace, range } = filter;

      if (!service_name || !namespace || !range) {
        return [];
      }

      try {
        // timeRangeUnix 返回秒，接口需要毫秒
        const { start: startSec, end: endSec } = timeRangeUnix(range as IRawTimeRange);
        if (!startSec || !endSec) {
          return [];
        }

        // 基础条件：service.name + namespace 过滤
        let query = `{service.name="${service_name}",service.namespace="${namespace}"}`;
        // 拼接已执行的搜索语句（可选）
        const currentExecutedQuery = withExecutedQuery ? activeExecutedQueryRef.current : '';
        if (currentExecutedQuery && currentExecutedQuery.trim()) {
          query += ` | ${currentExecutedQuery.trim()}`;
        }
        // 若有 filterText 则追加字段值模糊匹配
        if (filterText && filterText.trim()) {
          query += `${currentExecutedQuery && currentExecutedQuery.trim() ? ' AND' : ' |'} ${fieldName}: *\`${filterText.trim()}\`*`;
        }

        console.log('query', query);

        const res = await getFieldValues({
          query,
          start: startSec * 1000,
          end: endSec * 1000,
          field: fieldName,
          limit: 600,
        });

        // 接口返回格式: { data: { values: [...] } }，过滤掉 value 为空的项
        const values = res?.data?.values;
        if (values) {
          return values
            .filter((v) => v.value !== null && v.value !== undefined && v.value !== '')
            .map((v) => ({ value: v.value, hits: v.hits ?? 0 }));
        }
      } catch (error) {
        console.error('获取字段值失败:', error);
      }

      return [];
    },
    [filter.service_name, filter.namespace, filter.range],
  );

  // 服务名、环境或时间范围变更时重新加载
  useEffect(() => {
    if (active) {
      loadFields();
    }
  }, [loadFields, active]);

  // 前端日志：当查询包含 event.name:browser.http 时，确保展示 http.response.status_code
  useEffect(() => {
    if (feType !== 'frontend') return;
    const fieldNames = allFields.map((field) => field.value);
    const resolved = resolveFrontendApiSelectedFields(selectedFields, fieldNames, executedQuery);
    if (!resolved) return;
    setSelectedFields(resolved.next);
    if (resolved.persistDefault && cacheKey) saveToCache(cacheKey, resolved.next);
  }, [feType, allFields, selectedFields, executedQuery, cacheKey]);

  return {
    allFields,
    selectedFields,
    updateSelectedFields,
    loading,
    reload: loadFields,
    getFieldValuesAsync,
  };
};
