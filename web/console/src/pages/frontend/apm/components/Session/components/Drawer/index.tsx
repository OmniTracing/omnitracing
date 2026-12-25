import React, { useEffect } from 'react';
import { Drawer } from 'antd';
import TraceDetail from '@/pages/tracePage/Detail';

interface Props {
  open?: boolean;
  traceId: string;
  traceType?: string;
  namespace?: string;
  onClose: () => void;
  restoreLinkedTrace?: boolean;
  start_time?: number;
  end_time?: number;
}

function index({ open = false, traceId, traceType, namespace, onClose, restoreLinkedTrace, start_time, end_time }: Props) {
  return (
    <Drawer destroyOnClose title={false} closable={false} width='80%' placement='right' onClose={onClose} open={open}>
      <TraceDetail
        traceId={traceId}
        traceType={traceType}
        namespace={namespace}
        restoreLinkedTrace={restoreLinkedTrace}
        start_time={start_time}
        end_time={end_time}
      />
    </Drawer>
  );
}

export default index;
