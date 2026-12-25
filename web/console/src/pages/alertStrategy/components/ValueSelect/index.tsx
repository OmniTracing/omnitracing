import React, { useEffect, useContext, FC, useMemo } from 'react';
import { Select, Divider } from 'antd';
import { getLabelValue } from '@/services/common';
import { useRequest } from 'ahooks';
import styles from './index.module.less';

const ValueSelect: FC<{
  value?: string[];
  onChange?: (value?: string[]) => void;
  labelKey?: string;
}> = ({ value, onChange, labelKey }) => {
  const { data, run } = useRequest(
    (k) => {
      return getLabelValue(k);
    },
    {
      manual: true,
    },
  );

  const showInfo = useMemo(() => {
    if (labelKey?.startsWith('labels')) {
      return true;
    } else {
      return false;
    }
  }, [labelKey]);

  useEffect(() => {
    console.log('labelKey', labelKey);
    run(labelKey);
  }, [labelKey]);

  return (
    <Select
      className={styles.valueSelect}
      showSearch
      mode='tags'
      placeholder='请选择'
      suffixIcon={null}
      allowClear
      value={value}
      onChange={onChange}
      dropdownMatchSelectWidth={false}
      dropdownStyle={{ maxWidth: 600 }}
      dropdownRender={(menu) => (
        <>
          {menu}
          {showInfo ? (
            <>
              <Divider style={{ margin: '8px 0' }} />
              <div className='flex flex-col rounded bg-fc-300 p-2 m-2'>
                <span>标签值支持多匹配模式，</span>
                <span>1. 精确匹配: "cpu.idle&lt;10%"</span>
                <span>2. 通配匹配，支持*和?: "host * down"</span>
                <span>3. 正则匹配，须以'/'开始和结束: "/api-server-d+/"</span>
              </div>
            </>
          ) : (
            <></>
          )}
        </>
      )}
      options={data || []}
    ></Select>
  );
};

export default ValueSelect;
