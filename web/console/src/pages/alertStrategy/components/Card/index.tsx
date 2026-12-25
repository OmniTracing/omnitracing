import {
  CheckCircleFilled,
  CheckCircleOutlined,
  DeleteOutlined,
  PlusOutlined,
  PoweroffOutlined,
  StopOutlined,
  MinusCircleOutlined,
} from '@ant-design/icons';
import { Space, Tooltip } from 'antd';
import React, { FC, useContext, useState } from 'react';
import RHAvatar from '@/components/Avatar';
import { useRequest } from 'ahooks';
import { CommonStateContext } from '@/App';
import { secondToDate } from '@/utils';

interface Iprops {
  data: any;
  disableFc: any;
  deleteFc: any;
  rowClick: any;
  enableFc: any;
  addFc: any;
  showEffective?: boolean;
}

const Card = (props: Iprops) => {
  const { data, disableFc, deleteFc, rowClick, enableFc, addFc, showEffective = false } = props;
  const [drawerVisible, setDrawerVisible] = React.useState(false);
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const [ruleRow, setRuleRow] = useState(null);

  return (
    <div>
      <div className='grid grid-cols-2 gap-4 2xl:grid-cols-3'>
        {(data || []).map((item) => {
          return (
            <div
              key={item.id}
              onClick={(e) => rowClick(item)}
              className='group relative flex cursor-pointer flex-col justify-between rounded border border-solid border-fc-300 p-4 transition hover:border-primary hover:shadow
      bg-fc-100
      undefined'
            >
              <div>
                <div className='flex items-center justify-between'>
                  <div className='flex items-center text-l1'>
                    {item.status === 0 ? (
                      <Tooltip title='已关闭'>
                        <MinusCircleOutlined className='mr-1 h-4 w-4 text-warning' />
                      </Tooltip>
                    ) : (
                      <Tooltip title='已开启'>
                        <CheckCircleFilled className='mr-1 h-4 w-4 text-success' />
                      </Tooltip>
                    )}
                    {item.ruleName}
                  </div>
                  {item.status === 1 ? (
                    <div
                      className='flex shrink-0 items-center space-x-2 opacity-0 transition group-hover:opacity-100'
                      onClick={async (e) => {
                        e.stopPropagation();
                        await disableFc(item.id);
                      }}
                    >
                      <Tooltip title='关闭'>
                        <StopOutlined className='iconpark-icon h-4 w-4 hover:text-primary' />
                      </Tooltip>
                    </div>
                  ) : (
                    <div className='flex shrink-0 items-center space-x-2 opacity-0 transition group-hover:opacity-100'>
                      <Tooltip title='删除'>
                        <DeleteOutlined
                          onClick={async (e) => {
                            e.stopPropagation();
                            await deleteFc(item.id);
                          }}
                        />
                      </Tooltip>
                      <Tooltip title='启动'>
                        <PoweroffOutlined
                          onClick={async (e) => {
                            e.stopPropagation();
                            await enableFc(item.id);
                          }}
                        />
                      </Tooltip>
                    </div>
                  )}
                </div>
                <div className='ml-5 mt-2 line-clamp-2 text-hint'>{item.description || '-'} </div>
              </div>
              <div className='ml-5 mt-3 flex items-center justify-between'>
                <div className='flex'>
                  <div className='mr-4 text-hint'>上次修改</div>
                  <div className='flex items-center'>
                    <div className='flex mr-2'>
                      {secondToDate(item.lastUpdateTime)}
                      <div
                        style={{
                          fontWeight: 'bolder',
                          marginLeft: '10px',
                        }}
                      >
                        <RHAvatar size={16} className='mr-1' id={item.lastUpdateUser} showName={false} />
                        {item.lastUpdateUser}
                      </div>
                    </div>
                  </div>
                </div>
                {showEffective && !item.effective ? (
                  <Tooltip title='规则在当前时间未生效'>
                    <div className='rounded bg-warning/40 px-2 py-0.5 text-hint opacity-100 transition group-hover:opacity-100'>当前时间未生效</div>
                  </Tooltip>
                ) : (
                  <></>
                )}
              </div>
            </div>
          );
        })}

        <div
          onClick={() => addFc()}
          className='group relative flex min-h-[113px] cursor-pointer items-center justify-center overflow-hidden rounded border border-dashed border-fc-400 px-4 py-2 text-l1 text-hint transition hover:border-primary hover:shadow'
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

export default Card;
