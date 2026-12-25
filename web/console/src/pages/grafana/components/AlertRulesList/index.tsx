import React from 'react';
import AlertRulesList from '@/pages/alertRules/List';

interface IProps {
  filter: any;
  from: string;
}

function index({ filter, from }: IProps) {
  return (
    <div style={{ height: 'calc(100vh - 194px)' }}>
      <AlertRulesList from='apm' filter={filter} />
    </div>
  );
}

export default index;
