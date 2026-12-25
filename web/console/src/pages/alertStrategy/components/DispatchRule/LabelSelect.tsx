import React, { useState, useEffect, useRef } from 'react';
import { AutoComplete } from 'antd';

interface Iprops {
  options: any;
  value?: any;
  onChange?: any;
}

const LabelSelect = ({ options, value, onChange }: Iprops) => {
  const [optionsCopy, setOptionsCopy] = useState([]);
  const count = useRef(0);

  useEffect(() => {
    if (count.current > 0) {
      return;
    }
    count.current += 1;
    setOptionsCopy(options);
  }, [options]);

  const onSearch = (searchText: string) => {
    console.log('searchText', searchText);
    if (searchText) {
      let arr = options.filter((item) => item.label.includes(searchText));
      console.log('array', arr);
      setOptionsCopy(arr);
    } else {
      setOptionsCopy(options);
    }
  };

  return <AutoComplete options={optionsCopy} value={value} style={{ width: 200 }} onSelect={onChange} onChange={onChange} onSearch={onSearch} placeholder='严重程度' />;
};

export default LabelSelect;
