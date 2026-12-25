import React, { useEffect, useState, useMemo } from 'react';
import { Checkbox, Divider, Popover, Row, Select, Tag } from 'antd';
import styles from './labelItem.module.less';
import Ellipsis from '@/components/Ellipsis';
import { DownOutlined } from '@ant-design/icons';

// 独立的Content组件，避免每次重新渲染
const Content = ({ value, onChange, config, labelValueMap }: any) => {
  const [searchText, setSearchText] = useState('');

  // 根据搜索文本过滤选项
  const filteredOptions = useMemo(() => {
    if (!labelValueMap[value?.label_key]?.length) return [];

    if (!searchText.trim()) {
      return labelValueMap[value.label_key];
    }

    return labelValueMap[value.label_key].filter(
      (item) => item.label?.toLowerCase().includes(searchText.toLowerCase()) || item.value?.toLowerCase().includes(searchText.toLowerCase()),
    );
  }, [labelValueMap, value?.label_key, searchText]);

  return (
    <div style={{ minWidth: '242px' }}>
      <Select
        defaultValue='=~'
        value={value?.op}
        size='small'
        style={{ width: '120px' }}
        options={config?.option?.customMetricBoardOperator}
        fieldNames={{ label: 'name', value: 'code' }}
        onChange={(val) => {
          onChange({ ...value, op: val });
        }}
      />
      <Divider />
      {/* 搜索框 */}
      <div style={{ padding: '4px 0' }}>
        <input
          type='text'
          placeholder='搜索维度值...'
          value={searchText}
          onChange={(e) => setSearchText(e.target.value)}
          style={{
            width: '100%',
            padding: '4px 8px',
            border: '1px solid #d9d9d9',
            borderRadius: '4px',
            fontSize: '12px',
            outline: 'none',
          }}
          onKeyDown={(e) => {
            if (e.key === 'Escape') {
              setSearchText('');
            }
          }}
        />
      </div>
      <Divider style={{ margin: '8px 0' }} />
      <div className={styles.labelCheck}>
        {filteredOptions?.length ? (
          <Checkbox.Group
            value={value?.values}
            onChange={(val) => {
              onChange({ ...value, values: val });
            }}
          >
            {filteredOptions.map((item) => (
              <Row key={item.value}>
                <Checkbox value={item.value}>{item.label}</Checkbox>
              </Row>
            ))}
          </Checkbox.Group>
        ) : (
          <span style={{ padding: '8px 12px', color: '#999' }}>{searchText ? '未找到匹配的选项' : '没有维度子项'}</span>
        )}
      </div>
    </div>
  );
};

const LabelItem = ({ value, onChange, config, labelValueMap }: any) => {
  const TagContent = () => {
    if (!value?.values?.length) {
      return <></>;
    } else {
      return (
        <div className={styles.tagContent}>
          {value?.op === '!~' ? (
            <Tag
              closable
              onClose={() => {
                onChange({ ...value, values: [] });
              }}
            >
              不等于指定值
            </Tag>
          ) : value?.values?.length > 1 ? (
            <>
              <Tag
                closable
                onClose={() => {
                  let values = [...value.values];
                  console.log('onClose', values, values.slice(1));
                  onChange({ ...value, values: values.slice(1) });
                }}
                className='bg-[#f5f5f5] border border-[#f5f5f5] h-[24px]'
              >
                <Ellipsis max={8}>{value?.values?.[0]}</Ellipsis>
              </Tag>
              <Tag
                closable
                onClose={() => {
                  let values = [...value.values];
                  onChange({ ...value, values: [values[0]] });
                }}
                className='bg-[#f5f5f5] border border-[#f5f5f5] h-[24px]'
              >
                +{value?.values?.length - 1}
              </Tag>
            </>
          ) : (
            <Tag
              closable
              onClose={() => {
                onChange({ ...value, values: [] });
              }}
              className='bg-[#f5f5f5] border border-[#f5f5f5] h-[24px]'
            >
              <Ellipsis max={8}>{value?.values?.[0]}</Ellipsis>
            </Tag>
          )}
        </div>
      );
    }
  };

  return (
    <Popover
      overlayClassName='custom-monitor-pop'
      placement='bottomLeft'
      trigger='click'
      content={<Content value={value} onChange={onChange} config={config} labelValueMap={labelValueMap} />}
    >
      <div className={styles.label}>
        <span className={styles.labelName}>{value.label_alias}</span>
        <TagContent />
        <DownOutlined className={styles.icon} style={{ fontSize: 12 }} />
      </div>
    </Popover>
  );
};

export default LabelItem;
