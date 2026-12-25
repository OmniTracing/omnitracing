import React from 'react';

interface Iprops {
  max: number;
  children: React.ReactNode;
}

function index({ children, max }: Iprops) {
  const text = children?.toString() || '';
  const ellipsis = '...';
  if (text.length <= max) {
    return <>{text}</>;
  }

  // 截断字符串并添加省略号
  return <>{text.slice(0, max) + ellipsis}</>;
}

export default index;
