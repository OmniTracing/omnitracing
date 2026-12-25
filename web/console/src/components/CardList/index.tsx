import React, { useEffect, useState, FC, useRef, useContext } from 'react';
import { getDispatcherList, getBaseConfig, updateStatus, getStrategyDetail } from '@/services/strategy';
import { getLabelKeys } from '@/services/common';
import type { ActionType } from '@ant-design/pro-components';
import { useTranslation } from 'react-i18next';
import { message, Space, Tooltip } from 'antd';
import { CommonStateContext } from '@/App';
import { CheckCircleFilled, DeleteOutlined, PlusOutlined, PoweroffOutlined, StopOutlined } from '@ant-design/icons';

interface Iprops {
  list: [];
  itemClick: (item: any) => void;
}

const CardList: FC = (props: Iprops) => {
  const { list, itemClick } = props;
  return (
    <div>
      <div className='grid grid-cols-2 gap-4 2xl:grid-cols-3'>
        {(list || []).map((item: any) => {
          return (
            <div
              onClick={() => itemClick(item)}
              className='group relative flex cursor-pointer flex-col justify-between rounded border border-solid border-fc-300 p-4 transition hover:border-primary hover:shadow bg-fc-100 undefined'
            >
              <div>
                <div className='flex items-center justify-between'>
                  <div className='flex items-center text-l1'>
                    <CheckCircleFilled className=' mr-1 h-4 w-4 text-success' />
                    {item.strategyName}
                  </div>
                  {/* <DeleteOutlined /> */}
                  {item.status === 1 ? (
                    <div className='flex shrink-0 items-center space-x-2 opacity-0 transition group-hover:opacity-100'>
                      <Tooltip title='删除'>
                        <DeleteOutlined
                          onClick={async (e) => {
                            e.stopPropagation();
                          }}
                        />
                      </Tooltip>
                      <Tooltip title='开启'>
                        <PoweroffOutlined
                          onClick={async (e) => {
                            e.stopPropagation();
                          }}
                        />
                      </Tooltip>
                    </div>
                  ) : (
                    <div
                      className='flex shrink-0 items-center space-x-2 opacity-0 transition group-hover:opacity-100'
                      onClick={async (e) => {
                        e.stopPropagation();
                      }}
                    >
                      <Tooltip title='关闭'>
                        <StopOutlined className='iconpark-icon h-4 w-4 hover:text-primary' />
                      </Tooltip>
                    </div>
                  )}
                </div>
                <div className='ml-5 mt-2 line-clamp-2 text-hint'>{item.strategyRemark || '-'} </div>
              </div>
              <div className='ml-5 mt-3 flex items-center justify-between'>
                <div className='flex'>
                  <div className='mr-4 text-hint'>上次修改</div>
                  <div className='flex items-center'>
                    <div className='flex mr-2'>
                      上次修改 {item.updateAt}
                      <div
                        style={{
                          fontWeight: 'bolder',
                          marginLeft: '10px',
                        }}
                      >
                        {item.updateBy}
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          );
        })}

        <div
          onClick={() => {}}
          className='group relative flex min-h-[64px] cursor-pointer items-center justify-center overflow-hidden rounded border border-dashed border-fc-400 px-4 py-2 text-l1 text-hint transition hover:border-primary hover:shadow'
        >
          <Space>
            <PlusOutlined />
            <span style={{ fontSize: '14px' }}>新增一条规则</span>
          </Space>
        </div>
      </div>
    </div>
  );
};

export default CardList;
