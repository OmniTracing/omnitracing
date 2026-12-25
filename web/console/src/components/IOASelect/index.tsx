import { Select, SelectProps } from 'antd';
import React, { useMemo } from 'react';

type Props = Omit<SelectProps, 'value' | 'onChange'> & {
  value?: string | string[];
  onChange?: (val?: string | string[]) => void;
};

/**
 * Simple user selector replacing the internal corporate directory script.
 */
const IOASelect: React.FC<Props> = ({ value, onChange, ...props }) => {
  const val = useMemo(() => {
    if (props.mode && !value) return [];
    return value;
  }, [props.mode, value]);

  return (
    <Select
      {...props}
      mode={props.mode || 'tags'}
      value={val}
      showSearch
      onChange={(next) => onChange?.(next)}
      maxTagCount='responsive'
      notFoundContent={null}
    />
  );
};

export default IOASelect;
