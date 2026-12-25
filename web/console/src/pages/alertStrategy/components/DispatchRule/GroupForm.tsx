import React, { useState } from 'react';
import { Input, Switch, Select, message } from 'antd';
import _ from 'lodash';
import { CloseCircleOutlined } from '@ant-design/icons';
import styles from './GroupForm.module.less';

interface GroupFormProps {
  value?: any;
  onChange?: (value: any) => void;
  baseConfig: any;
}

function GroupForm(props: GroupFormProps) {
  const { value, onChange, baseConfig } = props;
  const safeValue = Array.isArray(value) ? value : [{ channelType: 11 }];
  const cloneValue = _.cloneDeep(safeValue);
  const [slectVal, setSlectVal] = useState('');
  const [currentIndex, setCurrentIndex] = useState(0);
  const currentItem = safeValue[currentIndex] || safeValue[0] || { channelType: 11 };

  const onHookChange = (e: any, index) => {
    const inputValue = e.target.value;
    cloneValue[index].webhookOrToken = inputValue;
    onChange?.(cloneValue);
  };

  const onAliasChange = (e: any, index) => {
    const inputValue = e.target.value;
    cloneValue[index].alias = inputValue;
    onChange?.(cloneValue);
  };

  const onAtChange = (e: any, index) => {
    const inputValue = e;
    cloneValue[index].enableAt = inputValue;
    onChange?.(cloneValue);
  };

  const selectChange = (val) => {
    if (!cloneValue[currentIndex]?.webhookOrToken) {
      message.error('新增渠道失败，请先完善当前渠道');
      return;
    }
    cloneValue.push({ channelType: 11 });
    onChange?.(cloneValue);
    setSlectVal('');
    setCurrentIndex(cloneValue.length - 1);
  };

  const changeCurrent = (index) => {
    if (index === currentIndex) {
      return;
    }
    if (!cloneValue[currentIndex]?.webhookOrToken) {
      message.error('切换渠道失败，请先完善当前渠道');
      return;
    }
    setCurrentIndex(index);
  };

  const remove = (index) => {
    setCurrentIndex(index > 0 ? index - 1 : 0);
    cloneValue.splice(index, 1);
    onChange?.(cloneValue);
  };

  return (
    <div className={styles.group}>
      <div className='mb-4 mt-2 flex h-8 w-full items-center rounded border border-solid border-fc-300'>
        <div className='lh h-full w-[118px] border-0 border-r border-solid border-fc-300 text-center leading-[30px]'>将通知发送至</div>
        <div className='flex-1'>
          <Select placeholder='请选择通知方式' value={slectVal} options={baseConfig?.groupChannelList} onChange={selectChange} />
        </div>
      </div>
      <div className='mb-4 mt-2 flex w-full items-stretch rounded border border-solid border-fc-300'>
        <div className={`w-[176px] space-y-4 border-0 border-r border-solid border-fc-300 p-4`}>
          {safeValue.map((item, index) => (
            <div className={`${styles.label} ${currentIndex === index ? styles.active : ''}`} key={index} onClick={() => changeCurrent(index)}>
              企微机器人
              {safeValue.length > 1 && (
                <div
                  onClick={(e) => {
                    e.stopPropagation();
                    remove(index);
                  }}
                  className='cursor-pointer p-1 ml-4'
                >
                  <CloseCircleOutlined className='iconpark-icon h-4 w-4' />
                </div>
              )}
            </div>
          ))}
        </div>

        <div className='relative flex-1 p-4'>
          <div className='mb-2'>Webhook 通知地址或 Token</div>
          <div>
            <div>
              <Input
                value={currentItem.webhookOrToken}
                onChange={(e) => onHookChange(e, currentIndex)}
                placeholder='请输入 Webhook 通知地址或 Token'
              />
            </div>
            <div className='mb-2 mt-4'>别名</div>
            <div className={styles.alias}>
              <Input value={currentItem.alias} onChange={(e) => onAliasChange(e, currentIndex)} placeholder='您可输入别名辅助记忆' />
            </div>
            <div className='mb-2 mt-4 flex items-center gap-2'>
              <Switch checked={Boolean(currentItem.enableAt)} onChange={(e) => onAtChange(e, currentIndex)} /> 开启 @ 提醒
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default GroupForm;
