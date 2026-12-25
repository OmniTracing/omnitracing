import { useMemo, useState, useRef, useLayoutEffect } from 'react';
import Style from './index.module.less';
import React from 'react';
import { DownOutlined, UpOutlined } from '@ant-design/icons';

export default function TextClamp({ children, rows = 3 }) {
  const [isExpand, setIsExpand] = useState(true);
  const [showExpand, setShowExpand] = useState(false);
  const ref = useRef(null);

  const style = useMemo(() => {
    return {
      display: '-webkit-box',
      '-webkit-line-clamp': rows + '',
      '-webkit-box-orient': 'vertical',
      'text-overflow': 'ellipsis',
      overflow: 'hidden',
    };
  }, [rows]);

  // const style = {
  //   display: '-webkit-box',
  //   '-webkit-line-clamp': rows + '',
  //   '-webkit-box-orient': 'vertical',
  //   'text-overflow': 'ellipsis',
  //   overflow: 'hidden',
  // };

  useLayoutEffect(() => {
    if (ref?.current) {
      const cur: any = ref?.current!;
      setShowExpand(cur?.scrollHeight > cur?.clientHeight);
    }
  }, []);

  const onFold = () => {
    setIsExpand((val) => !val);
  };

  return (
    <div className={Style['text-clamp-inner']}>
      <div ref={ref} className={Style['text-inner']} style={isExpand ? style : {}}>
        {showExpand ? (
          isExpand ? (
            <a onClick={onFold} className={Style['btn']}>
              <DownOutlined />
              展开
            </a>
          ) : (
            <a onClick={onFold} className={Style['btn']}>
              <UpOutlined />
              收起
            </a>
          )
        ) : (
          <></>
        )}
        {children}
      </div>
    </div>
  );
}
