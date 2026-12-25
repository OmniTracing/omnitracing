import React, { useEffect, useState } from 'react';
import { Collapse, Checkbox } from 'antd';
import { getAlertRuleField } from '@/services/warning';
import styles from './Sider.module.less';

const { Panel } = Collapse;

interface SiderProps {
  groupId: number | undefined;
  onChange: (filter: any) => void;
}

function Sider(props: SiderProps) {
  const { groupId, onChange } = props;
  const [sider, setSider] = useState([]);
  const [filter, setFilter] = useState({});
  const [activeKey, setActiveKey] = useState([]);

  useEffect(() => {
    if (groupId) {
      getAlertRuleField(groupId).then((res) => {
        console.log(res);
        const arr: any = [];
        res.forEach((item) => arr.push(item.field));
        setActiveKey(arr);
        setSider(res);
      });
    }
  }, [groupId]);

  const checkChange = (item, checkedValues: any) => {
    const params = {
      ...filter,
      [item.field]: checkedValues?.join(','),
    };
    setFilter(params);
    onChange(params);
  };

  const onColChange = (key: any) => {
    setActiveKey(key);
  };

  return (
    <div className={styles.sider}>
      <Collapse activeKey={activeKey} onChange={onColChange} ghost>
        {sider.map((item: any) => (
          <Panel header={item.name} key={item.field}>
            <Checkbox.Group onChange={(value) => checkChange(item, value)}>
              {item.query_fields?.map((field: any, i) => (
                <div className={styles.checkItem} key={i}>
                  <Checkbox value={field.values}>{field.name}</Checkbox>
                </div>
              ))}
            </Checkbox.Group>
          </Panel>
        ))}
      </Collapse>
    </div>
  );
}

export default Sider;
