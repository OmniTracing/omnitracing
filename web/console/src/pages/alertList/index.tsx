import React from 'react';
import PageLayout from '@/components/pageLayout';
import { useEffect, useRef, useState } from 'react';
import { getAlertList } from '@/services/alert';
import styles from './index.module.less';
import List from './components/List';

export default function index() {
  const [params, setParams] = useState({});
  const formRef = useRef<any>();
  const actionRef = useRef<any>();

  useEffect(() => {
    actionRef.current?.reloadAndRest?.();
  }, [params]);

  const request = (_params: any) => {
    // 表单搜索项会从 params 传入，传递给后端接口。
    console.log('params', params);
    const param = {
      ..._params,
      pageNo: _params.current,
      pageSize: _params.pageSize,
    };

    return getAlertList(param).then((data) => {
      return {
        data: data?.items || [],
        success: true,
        total: data?.total || 0,
      };
    });
  };

  return (
    <PageLayout title='告警列表'>
      <div className={styles.container}>
        <List request={request} />
      </div>
    </PageLayout>
  );
}
