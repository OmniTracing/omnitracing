import { useState, useEffect } from 'react';
import { Drawer } from 'antd';
import { getIncidentDetail, operateList } from '@/services/alert';
import React from 'react';
import Content from '../components/Content';

interface Iprops {
  open?: any;
  incidentId: string;
  onClose: () => void;
}

const Index = (props: Iprops) => {
  const { open, onClose, incidentId } = props;

  return (
    <Drawer title='故障详情' placement='right' width={1000} onClose={onClose} destroyOnClose={true} open={open}>
      <Content incidentId={incidentId} />
    </Drawer>
  );
};

export default Index;
