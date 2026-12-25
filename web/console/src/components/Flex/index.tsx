import React from 'react';

interface Iprops {
  align: string;
  justify: string;
  style: any;
  children: React.ReactNode;
}

function index(props: Iprops) {
  const { align, justify, style, children } = props;

  const flexStyle = {
    display: 'flex',
    alignItems: align,
    justifyContent: justify,
    ...style,
  };

  return <div style={flexStyle}>{children}</div>;
}

export default index;
