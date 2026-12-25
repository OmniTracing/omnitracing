import React from 'react';
import { Drawer } from 'antd';
import { LLMConversation } from '@/pages/llm/Conversation/types';
import TraceDetail from '../../Detail';

interface Props {
  open?: boolean;
  traceId: string;
  traceType?: string;
  conversation?: LLMConversation;
  onClose: () => void;
  zIndex?: number;
}

function index({ open = false, traceId, traceType, conversation, onClose, zIndex }: Props) {
  const hasContent = !!(traceId || conversation?.traces?.length);
  return (
    <Drawer
      destroyOnClose
      title={false}
      closable={false}
      width={conversation ? '88%' : '80%'}
      bodyStyle={conversation ? { padding: 0, overflow: 'hidden' } : undefined}
      placement='right'
      onClose={onClose}
      visible={open}
      zIndex={zIndex}
      push={false}
    >
      {hasContent ? <TraceDetail traceId={traceId} traceType={traceType} conversation={conversation} onBack={onClose} /> : null}
    </Drawer>
  );
}

export default index;
