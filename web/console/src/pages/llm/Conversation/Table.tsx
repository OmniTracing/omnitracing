import React from 'react';
import { Table, Tooltip, Spin } from 'antd';
import { CopyOutlined } from '@ant-design/icons';
import { ColumnsType } from 'antd/lib/table';
import moment from 'moment';
import { copy2ClipBoard, formateMs } from '@/utils';
import styles from '@/pages/tracePage/List/Table/index.module.less';
import { ConversationRow, LLMConversation, LLMConversationTrace } from './types';
import { extractMessageText, formatCount, isConversationError, spanMs, sumTokens, uniqueValues, usToMs } from './utils';

interface Props {
  rows: ConversationRow[];
  loading: boolean;
  onOpenConversation: (conv: LLMConversation) => void;
}

const formatTime = (us?: string) => (us ? moment(usToMs(us)).format('YYYY-MM-DD HH:mm:ss') : '-');

const ellipsisText = (text?: string) => {
  const raw = text?.trim() || '';
  if (!raw) return '-';
  const singleLine = raw.replace(/\s+/g, ' ');
  return (
    <Tooltip
      placement='topLeft'
      overlayStyle={{ maxWidth: 560 }}
      title={<div style={{ maxHeight: 400, overflow: 'auto', whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>{raw}</div>}
    >
      <div style={{ overflow: 'hidden', whiteSpace: 'nowrap', textOverflow: 'ellipsis', width: '100%' }}>{singleLine}</div>
    </Tooltip>
  );
};

const msgText = (trace: LLMConversationTrace, role: string) =>
  trace.msgs
    ?.filter((m) => m.role === role)
    .map((m) => extractMessageText(m.content))
    .join('\n') || '';

const CopyId = ({ id }: { id: string }) => (
  <CopyOutlined
    className={styles.logIcon}
    style={{ flexShrink: 0 }}
    onClick={(e) => {
      e.stopPropagation();
      copy2ClipBoard(id);
    }}
  />
);

export default function ConversationTable({ rows, loading, onOpenConversation }: Props) {
  const columns: ColumnsType<ConversationRow> = [
    {
      title: '首轮输入',
      key: 'first_input',
      ellipsis: { showTitle: false },
      render: (_, row) => {
        const conv = row.detail;
        const statusCls = conv ? (isConversationError(conv) ? styles.error : styles.success) : '';
        const first = conv?.traces.find((t) => t.msgs?.some((m) => m.role === 'user')) || conv?.traces[0];
        const text = first ? msgText(first, 'user') || extractMessageText(first.msgs?.[0]?.content) : '';
        return (
          <div className={`${styles.column1} ${statusCls}`} style={{ overflow: 'hidden' }}>
            <div>{conv ? ellipsisText(text) : row.loaded ? '-' : <Spin size='small' />}</div>
            <div className={styles.time} style={{ overflow: 'hidden', whiteSpace: 'nowrap', textOverflow: 'ellipsis' }}>
              {conv ? `${formatTime(conv.start_time)} - ${formatTime(conv.end_time)}` : '-'}
            </div>
          </div>
        );
      },
    },
    {
      title: '开始时间',
      key: 'start_time',
      width: 156,
      ellipsis: { showTitle: false },
      render: (_, row) => (row.detail ? formatTime(row.detail.start_time) : '-'),
    },
    {
      title: '耗时',
      key: 'duration',
      width: 88,
      ellipsis: { showTitle: false },
      render: (_, row) => (row.detail ? formateMs(spanMs(row.detail.start_time, row.detail.end_time)) : row.loaded ? '-' : <Spin size='small' />),
    },
    {
      title: '会话 ID',
      dataIndex: 'id',
      key: 'id',
      width: '16%',
      ellipsis: { showTitle: false },
      render: (id, row) => (
        <div style={{ display: 'flex', alignItems: 'center', width: '100%', minWidth: 0 }}>
          <Tooltip placement='topLeft' title={id}>
            <a
              style={{ overflow: 'hidden', whiteSpace: 'nowrap', textOverflow: 'ellipsis', flex: '0 1 auto', minWidth: 0 }}
              onClick={(e) => {
                e.stopPropagation();
                if (row.detail) onOpenConversation(row.detail);
              }}
            >
              {id}
            </a>
          </Tooltip>
          <CopyId id={id} />
        </div>
      ),
    },
    {
      title: 'Agent ID',
      key: 'agent_id',
      width: '10%',
      ellipsis: { showTitle: false },
      render: (_, row) =>
        ellipsisText(uniqueValues(row.detail?.traces.map((t) => t.agent_id || t.tags?.['gen_ai.agent.id'] || t.agent_name) || []).join(', ')),
    },
    {
      title: '用户名',
      key: 'user_id',
      width: '8%',
      ellipsis: { showTitle: false },
      render: (_, row) => ellipsisText(uniqueValues(row.detail?.traces.map((t) => t.user_id || t.tags?.['gen_ai.user.id']) || []).join(', ')),
    },
    {
      title: '对话轮次',
      key: 'turns',
      width: 80,
      ellipsis: { showTitle: false },
      render: (_, row) => {
        if (!row.detail) return '-';
        const n = row.detail.traces.length;
        const content = row.detail.truncated ? <Tooltip title='会话 Trace 过多，仅展示部分'>{`${n}+`}</Tooltip> : n;
        return (
          <a
            onClick={(e) => {
              e.stopPropagation();
              if (row.detail) onOpenConversation(row.detail);
            }}
          >
            {content}
          </a>
        );
      },
    },
    {
      title: 'Tokens（In/Out）',
      key: 'tokens',
      width: 126,
      ellipsis: { showTitle: false },
      render: (_, row) => {
        if (!row.detail) return '-';
        const { input, output } = sumTokens(row.detail);
        return `${formatCount(input)} / ${formatCount(output)}`;
      },
    },
  ];

  return (
    <Table
      className='trace-table'
      tableLayout='fixed'
      rowKey='id'
      loading={loading}
      columns={columns}
      dataSource={rows}
      pagination={false}
      onRow={(row) => ({
        onClick: () => {
          if (row.detail) onOpenConversation(row.detail);
        },
        style: { cursor: row.detail ? 'pointer' : 'default' },
      })}
    />
  );
}
