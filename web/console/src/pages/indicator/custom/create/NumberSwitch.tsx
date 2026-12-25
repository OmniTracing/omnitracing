import { Switch } from 'antd';
import React from 'react';

const NumberSwitch = ({ value, onChange, ...props }: any) => {
  return <Switch {...props} checked={value === 1} onChange={(checked) => onChange(checked ? 1 : 0)} />;
};

export default NumberSwitch;
