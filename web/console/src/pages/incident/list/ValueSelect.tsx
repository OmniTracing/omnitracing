import React, { useState, useContext } from 'react';
import { Select, AutoComplete, Space } from 'antd';
import { CommonStateContext } from '@/App';
import { getLabelValue } from '@/services/common';

function ValueSelect(props: any) {
  const { value, onChange, ...rest } = props;
  const { labelKeys } = useContext(CommonStateContext);
  const [valList, setValList] = useState([]);
  const [reqList, setReqList] = useState([]);

  const handleChange = (value: string) => {
    console.log(`selected ${value}`);
    triggerChange({ key: value });
    getLabelValue(value).then((res) => {
      setValList(res);
      setReqList(res);
    });
  };

  const valueChange = (value: string) => {
    const arr = reqList.filter((e: any) => e.label.toLowerCase().includes(value?.toLowerCase()));
    setValList(arr);
    triggerChange({ value: value });
  };

  const triggerChange = (changedValue: { key?: any; value?: any }) => {
    onChange?.({ ...value, ...changedValue });
  };

  return (
    <Space.Compact>
      <Select style={{ minWidth: '220px' }} showSearch allowClear placeholder='请选择key' options={labelKeys?.labels} onChange={handleChange} />
      {/* <Select style={{ maxWidth: '240px', minWidth: '120px' }} mode='tags' showSearch placeholder='请选择或输入value' options={valList} onChange={valueChange} /> */}
      <AutoComplete allowClear style={{ minWidth: '220px' }} placeholder='请选择或输入value' onChange={valueChange} options={valList}></AutoComplete>
    </Space.Compact>
  );
}

export default ValueSelect;
