import React, { useState, useEffect, useContext, useMemo } from 'react';
import { Tabs, Select } from 'antd';
import PageLayout from '@/components/pageLayout';
import ConversationList from './Conversation';
import Header from '@/pages/grafana/components/Header';
import { parseRange } from '@/components/TimeRangePicker';
import moment from 'moment';
import styles from './index.module.less';
import { CommonStateContext } from '@/App';
import { GetMetricLabel } from '@/services/metric';

import { getParamsFromUrl, updateCurrentUrlWithParams } from '@/utils';

const GRAFANA_URLS = {
  performance: '/grafana/d/afuchxvclvhmof/llm?kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
  tokens: '/grafana/d/efupyi7ry5gcgd/llm-tokens?kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
  tools: '/grafana/d/afuq3uaugs83kf/llm-tool?kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
};

/** 单个 dashboard 筛选变量的定义：key 为 Grafana 变量名（即 iframe URL 中的 var-{key}），label 为中文展示名 */
interface VarDef {
  key: string;
  label: string;
  /** PromQL 指标名，用于 count(metric{...}) by (labelKey) 查询 */
  metric: string;
  /** 查询结果中用于提取标签值的标签名 */
  labelKey: string;
}

/** 每个 Tab（2=性能分析 / 3=Tokens分析 / 4=Tools分析）对应的筛选变量 */
const TAB_VARS: Record<string, VarDef[]> = {
  // LLM & LLM Tokens Dashboard Vars
  '2': [
    { key: 'agent_name', label: 'Agent 名称', metric: 'gen_ai_request_cnt', labelKey: 'gen_ai_agent_name' },
    { key: 'ai_system', label: 'AI 系统', metric: 'gen_ai_usage_input_tokens_count', labelKey: 'gen_ai_system' },
    { key: 'user_id', label: '用户 ID', metric: 'gen_ai_usage_input_tokens_count', labelKey: 'gen_ai_user_id' },
  ],
  '3': [
    { key: 'agent_name', label: 'Agent 名称', metric: 'gen_ai_request_cnt', labelKey: 'gen_ai_agent_name' },
    { key: 'ai_system', label: 'AI 系统', metric: 'gen_ai_usage_input_tokens_count', labelKey: 'gen_ai_system' },
    { key: 'user_id', label: '用户 ID', metric: 'gen_ai_usage_input_tokens_count', labelKey: 'gen_ai_user_id' },
  ],
  // LLM Tools Dash Vars
  '4': [
    { key: 'agent_name', label: 'Agent 名称', metric: 'gen_ai_request_cnt', labelKey: 'gen_ai_agent_name' },
    { key: 'tool_name', label: '工具名称', metric: 'gen_ai_client_operation_duration_count', labelKey: 'gen_ai_tool_name' },
    { key: 'user_id', label: '用户 ID', metric: 'gen_ai_client_operation_duration_count', labelKey: 'gen_ai_user_id' },
  ],
};

const buildGrafanaUrl = (baseUrl: string, filter: any, varKeys: string[] = []): string => {
  const params = new URLSearchParams();
  params.set('theme', 'light');
  if (filter.minstep) params.set('var-minstep', filter.minstep);
  if (filter.service_name) params.set('var-service', filter.service_name);
  if (filter.namespace) params.set('var-namespace', filter.namespace);
  varKeys.forEach((key) => {
    const val = filter[key];
    if (val !== undefined && val !== null && val !== '') {
      params.set(`var-${key}`, val);
    }
  });
  if (filter.range) {
    const parsed = parseRange(filter.range);
    params.set('from', moment(parsed.start).toISOString());
    params.set('to', moment(parsed.end).toISOString());
  }
  const qs = params.toString();
  if (!qs) return baseUrl;
  const separator = baseUrl.includes('?') ? '&' : '?';
  return `${baseUrl}${separator}${qs}`;
};

function index() {
  const [filter, setFilter] = useState<any>({});
  const [activeKey, setActiveKey] = useState('1');
  const [varOptions, setVarOptions] = useState<Record<string, { label: string; value: string }[]>>({});
  const { commonHeader, setCommonHeader } = useContext(CommonStateContext);

  const filterChange = (val) => {
    console.log('filterChange', val);
    setFilter(val);
    setCommonHeader(val);
  };

  const handleTabChange = (key: string) => {
    setActiveKey(key);
    updateCurrentUrlWithParams({ tab: key });
  };

  useEffect(() => {
    if (Object.keys(commonHeader).length) {
      setFilter({ ...filter, ...commonHeader });
    }
  }, [commonHeader]);

  useEffect(() => {
    let json: any = getParamsFromUrl();
    if (json.tab) {
      setActiveKey(String(json.tab));
    }
  }, []);

  // 根据当前 Tab 的变量定义，通过 GetMetricLabel 拉取各筛选变量的可选值
  useEffect(() => {
    const defs = TAB_VARS[activeKey];
    if (!defs?.length || !filter?.service_name || !filter?.namespace || !filter?.range) {
      setVarOptions({});
      return;
    }
    const parsed = parseRange(filter.range);
    const start = moment(parsed.start).unix();
    const end = moment(parsed.end).unix();
    let cancelled = false;
    Promise.all(
      defs.map(async (def) => {
        try {
          const res = await GetMetricLabel({
            query: `count(${def.metric}{service_name="${filter.service_name}", service_namespace="${filter.namespace}"}) by (${def.labelKey})`,
            start,
            end,
          });
          const list = (res?.data?.result || [])
            .map((item) => item?.metric?.[def.labelKey])
            .filter((v) => v !== undefined && v !== null && v !== '')
            .map((v) => ({ label: String(v), value: String(v) }));
          return { key: def.key, list };
        } catch (err) {
          console.error('获取筛选条件失败:', def.key, err);
          return { key: def.key, list: [] };
        }
      }),
    ).then((results) => {
      if (cancelled) return;
      const map: Record<string, { label: string; value: string }[]> = {};
      results.forEach(({ key, list }) => {
        map[key] = list;
      });
      setVarOptions(map);
    });
    return () => {
      cancelled = true;
    };
  }, [activeKey, filter?.service_name, filter?.namespace, filter?.range]);

  const performanceUrl = useMemo(
    () =>
      buildGrafanaUrl(
        GRAFANA_URLS.performance,
        filter,
        TAB_VARS['2'].map((v) => v.key),
      ),
    [filter],
  );
  const tokensUrl = useMemo(
    () =>
      buildGrafanaUrl(
        GRAFANA_URLS.tokens,
        filter,
        TAB_VARS['3'].map((v) => v.key),
      ),
    [filter],
  );
  const toolsUrl = useMemo(
    () =>
      buildGrafanaUrl(
        GRAFANA_URLS.tools,
        filter,
        TAB_VARS['4'].map((v) => v.key),
      ),
    [filter],
  );

  // 渲染指定 tab 的筛选条件下拉框（放在 tab 内容区顶部）
  const renderVarFilters = (tabKey: string) => {
    const defs = TAB_VARS[tabKey];
    if (!defs?.length) return null;
    return (
      <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center', marginBottom: 12 }}>
        {defs.map((def) => (
          <div key={def.key} style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <span style={{ color: '#333', fontSize: 13, whiteSpace: 'nowrap' }}>{def.label}:</span>
            <Select
              allowClear
              showSearch
              placeholder={`请选择${def.label}`}
              style={{ minWidth: 160 }}
              value={filter?.[def.key]}
              options={varOptions[def.key] || []}
              filterOption={(inputValue, option: any) => option!.value.toUpperCase().indexOf(inputValue.toUpperCase()) !== -1}
              onChange={(val) => filterChange({ ...filter, [def.key]: val })}
            />
          </div>
        ))}
      </div>
    );
  };

  return (
    <PageLayout title='链路追踪'>
      <div>
        <div style={{ padding: '20px 20px 0' }}>
          <div className={styles.header}>
            <Header filter={filter} onChange={(val) => filterChange(val)} needMinStep needRefresh={false} needIp={false} />
          </div>
          <Tabs
            activeKey={activeKey}
            onChange={handleTabChange}
            items={[
              {
                label: `会话查询`,
                key: '1',
                children: <ConversationList filter={filter} />,
              },
              {
                label: `性能分析`,
                key: '2',
                children: (
                  <div>
                    {renderVarFilters('2')}
                    <iframe src={performanceUrl} style={{ width: '100%', height: 'calc(100vh - 215px)', border: 'none' }} title='性能分析' />
                  </div>
                ),
              },
              {
                label: `Tokens分析`,
                key: '3',
                children: (
                  <div>
                    {renderVarFilters('3')}
                    <iframe src={tokensUrl} style={{ width: '100%', height: 'calc(100vh - 215px)', border: 'none' }} title='Tokens分析' />
                  </div>
                ),
              },
              {
                label: `Tools分析`,
                key: '4',
                children: (
                  <div>
                    {renderVarFilters('4')}
                    <iframe src={toolsUrl} style={{ width: '100%', height: 'calc(100vh - 215px)', border: 'none' }} title='Tools分析' />
                  </div>
                ),
              },
            ]}
          />
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
