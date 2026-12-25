import React from 'react';
import { Tag } from 'antd';
import { severity, severityColor } from '../enum';

interface Iprops {
  type: string;
}

function SeverityTag({ type }: Iprops) {
  return (
    <Tag style={{ marginRight: 0 }} color={severityColor[type]}>
      {severity[type]}
    </Tag>
  );
}

export default SeverityTag;
