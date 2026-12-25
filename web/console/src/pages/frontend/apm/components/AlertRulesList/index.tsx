import React, { useMemo } from 'react';
import AlertRulesList from '@/pages/alertRules/List';

interface IProps {
  filter: any;
  from: string;
}

function index({ filter, from }: IProps) {
  // 前端 APM 传入的是 fe_service_name，需要映射为 service_name 给内层 AlertRulesList 使用
  const normalizedFilter = useMemo(() => {
    return {
      ...filter,
      service_name: filter.fe_service_name || filter.service_name || '',
    };
  }, [filter]);

  return (
    <div style={{ height: 'calc(100vh - 194px)' }}>
      <AlertRulesList from='apm' feType='frontend' filter={normalizedFilter} />
    </div>
  );
}

export default index;
