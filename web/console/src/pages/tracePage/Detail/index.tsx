import React, { useState, useEffect, useMemo } from 'react';
import { ArrowLeftOutlined, CopyOutlined } from '@ant-design/icons';
import Search, { SearchTraceType } from '../Search';
import Detail from './Content';
import _ from 'lodash';
import { Trace, SearchTraceIDType } from '../type';
import { transformTraceData, traceIsFrontend, formatFrontendOps } from '../utils';
import { getTraceData, getFrontendTraceData } from '@/services/trace';
import { LLMConversation, LLMConversationTrace } from '@/pages/llm/Conversation/types';
import { spanMs, toNumber } from '@/pages/llm/Conversation/utils';
import { copy2ClipBoard, formateMs } from '@/utils';
import { Result } from 'antd';
import './index.less';

interface IProps {
  traceId: string;
  traceType?: string;
  namespace?: string;
  restoreLinkedTrace?: boolean;
  start_time?: number;
  end_time?: number;
  conversation?: LLMConversation;
  onBack?: () => void;
}

const getTurnPreviewText = (trace: LLMConversationTrace): string => {
  const userMsg = trace.msgs?.find((m) => m.role === 'user') || trace.msgs?.[0];
  return userMsg?.content || '-';
};

export default function TraceCpt(props: IProps) {
  const { traceId, traceType, namespace, restoreLinkedTrace, start_time, end_time, conversation, onBack } = props;
  const [search, setSearch] = useState<SearchTraceType | SearchTraceIDType>();
  const [curTrace, setCurTrace] = useState<any>();
  const [resultLoading, setResultLoading] = useState(false);
  const [loading, setLoading] = useState(false);
  const [hasData, setHasData] = useState(true);
  const isFrontend = traceType === 'frontend';

  const turns = useMemo(() => {
    if (!conversation?.traces?.length) return [];
    return [...conversation.traces].sort((a, b) => Number(a.start_time || 0) - Number(b.start_time || 0));
  }, [conversation]);

  const [activeTraceId, setActiveTraceId] = useState<string>(() => turns[0]?.id || traceId);

  useEffect(() => {
    setActiveTraceId(turns[0]?.id || traceId);
  }, [traceId, conversation?.id]);

  const hasTraceId = (search) => {
    return search.hasOwnProperty('traceID');
  };

  useEffect(() => {
    if (activeTraceId) {
      getData(activeTraceId);
    }
  }, [activeTraceId]);

  const getData = (targetId = activeTraceId) => {
    if (!targetId) return;
    setLoading(true);
    const requestApi = isFrontend ? getFrontendTraceData : getTraceData;
    requestApi(isFrontend ? { trace_id: targetId, namespace, start_time, end_time } : { traceId: targetId }).then((res: any) => {
      const data = isFrontend ? formatFrontendOps(res.data) : res.data;
      console.log('transformTraceData(data)', transformTraceData(data));
      setCurTrace(transformTraceData(data));
      setLoading(false);
      if (data) {
        setHasData(true);
      } else {
        setHasData(false);
      }
    });
  };

  const DetailComponent = useMemo(() => {
    // 区分前后端trace detail，前端增加定制功能
    return Detail;
  }, [curTrace]);

  const detailNode = hasData ? (
    <DetailComponent trace={curTrace} loading={loading} refresh={() => getData(activeTraceId)} traceType={traceType} restoreLinkedTrace={restoreLinkedTrace} />
  ) : (
    <Result style={{ marginTop: 100 }} status='404' title='404' subTitle='暂无数据，请确认traceId输入正确' />
  );

  if (conversation) {
    return (
      <div className='tracing tracing-conversation'>
        <div className='tracing-conversation-header'>
          {onBack && <ArrowLeftOutlined className='tracing-conversation-back' onClick={onBack} />}
          <span className='tracing-conversation-title'>会话ID：{conversation.id}</span>
          <CopyOutlined className='tracing-conversation-copy' onClick={() => copy2ClipBoard(conversation.id)} />
        </div>
        <div className='tracing-conversation-body'>
          <div className='tracing-conversation-sidebar'>
            <div className='tracing-conversation-sidebar-header'>
              <span className='tracing-conversation-sidebar-title'>会话列表</span>
              <span className='tracing-conversation-sidebar-count'>{turns.length} 轮</span>
            </div>
            <div className='tracing-conversation-sidebar-list'>
              {turns.map((item, idx) => {
                const active = item.id === activeTraceId;
                const totalTokens = toNumber(item.input_tokens) + toNumber(item.output_tokens);
                const durationText = item.duration || formateMs(spanMs(item.start_time, item.end_time));
                return (
                  <div
                    key={item.id}
                    className={`tracing-conversation-turn ${active ? 'active' : ''}`}
                    onClick={() => setActiveTraceId(item.id)}
                  >
                    <div className='tracing-conversation-turn-meta'>
                      第 {idx + 1} 轮 · {item.msgs?.length || 0} 条消息
                    </div>
                    <div className='tracing-conversation-turn-content' title={getTurnPreviewText(item)}>
                      {getTurnPreviewText(item)}
                    </div>
                    <div className='tracing-conversation-turn-footer'>
                      <span>{totalTokens.toLocaleString()} tokens</span>
                      <span>{durationText}</span>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
          <div className='tracing-conversation-detail'>{detailNode}</div>
        </div>
      </div>
    );
  }

  return <div className='tracing'>{detailNode}</div>;
}
