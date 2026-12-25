import React, { useContext } from 'react';
import { Select, SelectProps } from 'antd';
import _ from 'lodash';
import { Cate } from '@/components/AdvancedWrap';
import { CommonStateContext } from '@/App';

interface IProps extends SelectProps {
  scene: 'graph' | 'alert';
  filterCates?: (cates: Cate[]) => Cate[];
  disabled?: boolean;
}

export const ProSvg = ({ type = 'normal' }) => (
  <div
    style={{
      border: `1px solid ${type === 'selected' ? '#fff' : '#0052d9'}`,
      color: '#fff',
      background: '#0052d9',
      display: 'inline-block',
      borderRadius: 2,
      padding: '2px 6px',
      fontSize: 12,
      fontWeight: 'bolder',
      fontFamily: 'PingFangSC-Regular',
      lineHeight: 1,
      transform: 'scale(0.8)',
    }}
  >
    Pro
  </div>
);

/**
 *
 * @description 选择数据源空间
 * 总共四类："prometheus" | "elasticsearch" | "tdengine" | "loki"
 */
export default function DatasourceCateSelect({ filterCates, scene, disabled, ...props }: IProps) {
  const { datasourceCateOptions } = useContext(CommonStateContext);
  const cates = filterCates ? filterCates(datasourceCateOptions) : datasourceCateOptions;
  console.log('cates=====>: ', cates);

  return (
    <Select {...props} optionLabelProp='label' disabled={disabled}>
      {_.map(
        cates.filter((cate) => cate.value === 'elasticsearch'),
        (item) => {
          return (
            <Select.Option value={item.value} key={item.value} label={item.label}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                {item.label}
                {item[`${scene}Pro`] ? <ProSvg /> : null}
              </div>
            </Select.Option>
          );
        },
      )}
    </Select>
  );
}
