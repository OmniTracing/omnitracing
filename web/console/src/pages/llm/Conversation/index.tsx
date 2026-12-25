import React, { useEffect, useRef, useState } from 'react';
import { Button, Empty, message } from 'antd';
import moment from 'moment';
import { parseRange } from '@/components/TimeRangePicker';
import { findConversationIds, listLLMConversations } from '@/services/trace';
import { getParamsFromUrl, updateCurrentUrlWithParams } from '@/utils';
import Drawer from '@/pages/tracePage/components/Drawer';
import listStyles from '@/pages/tracePage/List/index.module.less';
import LeftSearch, { initialSearchValues, LeftSearchRef } from './LeftSearch';
import ConversationTable from './Table';
import { ConversationRow, ConversationScope, ConversationSearchValues, LLMConversation } from './types';
import { buildSearchParams } from './utils';

interface Props {
  filter: { namespace?: string; service_name?: string; range?: any };
}

const PAGE_SIZE = 10;
const URL_KEY = 'conv';

const toScope = (filter: Props['filter']): ConversationScope | undefined => {
  if (!filter?.namespace || !filter?.range) return undefined;
  const parsed = parseRange(filter.range);
  return {
    namespace: filter.namespace,
    service_name: filter.service_name || '',
    start_time: moment(parsed.start).valueOf(),
    end_time: moment(parsed.end).valueOf(),
  };
};

/** 两段式加载：会话检索拿到 id 与游标，再按 id 批量拉取会话详情补全行数据 */
export default function ConversationList({ filter }: Props) {
  const searchRef = useRef<LeftSearchRef>(null);
  const [searchValues, setSearchValues] = useState<ConversationSearchValues>(() => ({ ...initialSearchValues, ...(getParamsFromUrl() as any)[URL_KEY] }));
  const [rows, setRows] = useState<ConversationRow[]>([]);
  const [cursor, setCursor] = useState<string>('');
  const [truncated, setTruncated] = useState(false);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [openConversation, setOpenConversation] = useState<LLMConversation | undefined>();
  // 丢弃过期请求的结果，避免快速切换筛选时旧数据覆盖新数据
  const reqSeq = useRef(0);

  const loadDetails = async (scope: ConversationScope, ids: string[], seq: number) => {
    if (!ids.length) return;
    try {
      const res = await listLLMConversations({ ...scope, conversation_ids: ids });
      if (seq !== reqSeq.current) return;
      if (res?.code !== 0) throw new Error(res?.msg);
      const byId = new Map<string, LLMConversation>((res.data?.conversations || []).map((c: LLMConversation) => [c.id, c]));
      setRows((prev) => prev.map((r) => (ids.includes(r.id) ? { id: r.id, loaded: true, detail: byId.get(r.id) } : r)));
    } catch (e: any) {
      if (seq !== reqSeq.current) return;
      setRows((prev) => prev.map((r) => (ids.includes(r.id) ? { ...r, loaded: true } : r)));
      message.error(`加载会话详情失败${e?.message ? `: ${e.message}` : ''}`);
    }
  };

  const fetchPage = async (values: ConversationSearchValues, nextCursor: string) => {
    const scope = toScope(filter);
    if (!scope) return;
    const append = !!nextCursor;
    const seq = append ? reqSeq.current : ++reqSeq.current;
    append ? setLoadingMore(true) : setLoading(true);
    try {
      const res = await findConversationIds({ ...scope, ...buildSearchParams(values), limit: PAGE_SIZE, cursor: nextCursor || undefined });
      if (seq !== reqSeq.current) return;
      if (res?.code !== 0) throw new Error(res?.msg);
      const ids: string[] = res.data?.conversation_ids || [];
      const newRows = ids.map((id) => ({ id, loaded: false }));
      setRows((prev) => (append ? [...prev, ...newRows] : newRows));
      setCursor(res.data?.cursor || '');
      setTruncated(!!res.data?.truncated);
      loadDetails(scope, ids, seq);
    } catch (e: any) {
      if (seq !== reqSeq.current) return;
      if (!append) setRows([]);
      setCursor('');
      message.error(`查询会话失败${e?.message ? `: ${e.message}` : ''}`);
    } finally {
      if (seq === reqSeq.current) append ? setLoadingMore(false) : setLoading(false);
    }
  };

  useEffect(() => {
    searchRef.current?.setFields(searchValues);
  }, []);

  useEffect(() => {
    fetchPage(searchValues, '');
  }, [filter?.namespace, filter?.service_name, JSON.stringify(filter?.range), JSON.stringify(searchValues)]);

  const onSearch = (values: ConversationSearchValues) => {
    setSearchValues(values);
    updateCurrentUrlWithParams({ [URL_KEY]: values });
  };

  const onOpenConversation = (conv: LLMConversation) => setOpenConversation(conv);

  return (
    <div style={{ height: 'calc(100vh - 215px)' }}>
      <div className={listStyles.container}>
        <div className={listStyles.content}>
          <div className={listStyles.flex}>
            <div className={listStyles.wrapper}>
              <div className={listStyles.left}>
                <LeftSearch ref={searchRef} filter={filter} rows={rows} onSearch={onSearch} />
              </div>
              <div className={listStyles.right} style={{ minWidth: 0, overflowX: 'hidden' }}>
                {rows.length || loading ? (
                  <>
                    <ConversationTable rows={rows} loading={loading} onOpenConversation={onOpenConversation} />
                    <div style={{ textAlign: 'center', padding: '12px 0' }}>
                      {cursor ? (
                        <Button loading={loadingMore} onClick={() => fetchPage(searchValues, cursor)}>
                          加载更多
                        </Button>
                      ) : rows.length ? (
                        <span style={{ color: '#7b889c' }}>{truncated ? '命中会话过多，已截断，请缩小时间范围或增加筛选条件' : '没有更多了'}</span>
                      ) : null}
                    </div>
                  </>
                ) : (
                  <Empty style={{ marginTop: 80 }} description='暂无会话数据' />
                )}
              </div>
            </div>
          </div>
        </div>
      </div>
      <Drawer
        traceId={openConversation?.traces?.[0]?.id || ''}
        conversation={openConversation}
        open={!!openConversation}
        onClose={() => setOpenConversation(undefined)}
        traceType='llm'
      />
    </div>
  );
}
