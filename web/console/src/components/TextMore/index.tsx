import React, { useState, useEffect, useRef } from 'react';
import { Typography } from 'antd';
import { DownOutlined, UpOutlined } from '@ant-design/icons';
import { useSize } from 'ahooks';

interface TextProps {
  text?: string;
  rows?: number;
  children?: any;
}
const { Paragraph } = Typography;
const TextMore: React.FC<TextProps> = ({ text, children, rows = 3 }) => {
  const [visible, setVisible] = useState(false);
  const [counter, setCounter] = useState(0);
  const ref = useRef(null);
  const size = useSize(ref);

  const onFold = () => {
    setVisible(false);
    setCounter(counter + 1);
  };
  const onExpand = () => {
    setVisible(true);
    setCounter(counter + 0);
  };

  return (
    <div style={{ position: 'relative', marginRight: 48 }}>
      <Paragraph
        key={counter}
        style={{ whiteSpace: 'pre-wrap' }}
        ellipsis={
          visible
            ? false
            : {
                rows: rows,
                expandable: true,
                symbol: (
                  <a>
                    <DownOutlined />
                    展开
                  </a>
                ),
                onExpand,
              }
        }
        ref={ref}
      >
        {children ? children : text}
        {visible && (
          <a onClick={onFold} style={{ marginLeft: 2 }}>
            <UpOutlined />
            收起
          </a>
        )}
      </Paragraph>
    </div>
  );
};

export default TextMore;
