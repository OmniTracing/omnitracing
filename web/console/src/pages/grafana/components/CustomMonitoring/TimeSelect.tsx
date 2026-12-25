import React from 'react';
import styles from './index.module.less';
import Ellipsis from '@/components/Ellipsis';
import { Checkbox, DatePicker, Popover, Tag } from 'antd';
import moment from 'moment';
import { DownOutlined } from '@ant-design/icons';

const TimeSelect = ({ value, onChange }: any) => {
  const map = {
    day: '1天前',
    week: '1周前',
    custom: '自定义时间',
  };
  console.log('value', value);

  const disabledDate = (current: moment.Moment) => {
    // current 是日历上正在被判断的那一天

    // 1. 获取今天的日期，并设置时间为 00:00:00
    const today = moment().endOf('day');

    // 2. 计算 14 天前的日期，并设置时间为 00:00:00
    const fourteenDaysAgo = moment().subtract(14, 'days').startOf('day');

    // 3. 禁用条件：
    //    - 当前日期在今天之后
    //    - 当前日期在 14 天前之前
    return current.isBefore(fourteenDaysAgo) || current.isAfter(today);
  };

  const TagContent = () => {
    if (!value?.checked?.length) {
      return <></>;
    } else {
      return (
        <div className={styles.tagContent}>
          {value?.checked?.length > 1 ? (
            <>
              <Tag className='bg-[#f5f5f5] border border-[#f5f5f5] h-[24px]'>
                <Ellipsis max={8}>{value?.checked[0] === 'custom' ? value.customValue : map[value?.checked[0]]}</Ellipsis>
              </Tag>
              <Tag className='bg-[#f5f5f5] border border-[#f5f5f5] h-[24px]'>+{value?.checked?.length - 1}</Tag>
            </>
          ) : (
            <Tag className='bg-[#f5f5f5] border border-[#f5f5f5] h-[24px]'>
              <Ellipsis max={8}>{value?.checked[0] === 'custom' ? value.customValue : map[value?.checked[0]]}</Ellipsis>
            </Tag>
          )}
        </div>
      );
    }
  };

  const Content = () => {
    return (
      <div className={styles.labelCheck}>
        <Checkbox.Group
          style={{ width: '100%' }}
          onChange={(val) => {
            onChange({ ...value, checked: val });
          }}
          value={value.checked}
        >
          <div className='p-[8px]'>
            <Checkbox value='day'>同比(一天前)</Checkbox>
          </div>
          <div className='p-[8px]'>
            <Checkbox value='week'>同比(一周前)</Checkbox>
          </div>
          <div className='flex items-center p-[8px]'>
            <Checkbox value='custom'>自定义时间</Checkbox>
            <DatePicker
              value={moment(value?.customValue)}
              disabledDate={disabledDate}
              onChange={(val) => {
                onChange({ ...value, customValue: moment(val).format('YYYY-MM-DD') });
              }}
            />
          </div>
        </Checkbox.Group>
      </div>
    );
  };

  return (
    <Popover overlayClassName='custom-monitor-pop' placement='bottomLeft' trigger='click' content={<Content />}>
      <div className={styles.timeSelect}>
        <TagContent />
        <DownOutlined className={styles.icon} style={{ fontSize: 12 }} />
      </div>
    </Popover>
  );
};

export default TimeSelect;
