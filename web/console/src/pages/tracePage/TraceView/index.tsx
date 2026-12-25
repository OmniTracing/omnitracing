import React from 'react';
import Detail from '../Detail';
import { useLocation } from 'react-router-dom';
import queryString from 'query-string';
import PageLayout from '@/components/pageLayout';

function index() {
  const location = useLocation();
  const id: any = queryString.parse(location.search)?.id || '';

  return (
    <PageLayout title='Trace 链路'>
      <div>
        <div style={{ padding: 10, height: '100%' }}>
          <Detail traceId={id} />
        </div>
      </div>
    </PageLayout>
  );
}

export default index;
