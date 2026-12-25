import { useSortable } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import React from 'react';
import {
  CheckCircleFilled,
  MinusCircleOutlined,
  DeleteOutlined,
  PlusOutlined,
  PoweroffOutlined,
  StopOutlined,
  UnorderedListOutlined,
} from '@ant-design/icons';
import { Tooltip, Tag } from 'antd';
import RHAvatar from '@/components/Avatar';

const Drag = (props: any) => {
  const { id, children, item, updateStrategyStatus, onClick, index } = props;
  const { attributes, listeners, setNodeRef, transform, transition } = useSortable({
    id: id,
    transition: {
      duration: 500,
      easing: 'cubic-bezier(0.25, 1, 0.5, 1)',
    },
  });
  const style = {
    transform: CSS.Transform.toString(transform),
    transition,
  };

  return (
    <div
      className='group relative flex cursor-pointer flex-col justify-between rounded border border-solid border-fc-300 p-4 transition hover:border-primary hover:shadow bg-fc-100'
      ref={setNodeRef}
      style={style}
      {...attributes}
      onClick={onClick}
    >
      <div>
        <div className='flex items-center justify-between'>
          <div className='flex items-center text-l1'>
            {item.status === 1 ? (
              <Tooltip title='已关闭'>
                <MinusCircleOutlined className='mr-1 h-4 w-4 text-warning' />
              </Tooltip>
            ) : (
              <Tooltip title='已开启'>
                <CheckCircleFilled className='mr-1 h-4 w-4 text-success' />
              </Tooltip>
            )}
            {item.strategyName}
          </div>
          <div className='flex items-center '>
            <div
              className='pointer-events-none absolute right-4 top-4 rounded bg-fc-300 px-1.5 opacity-100 transition-opacity group-hover:opacity-0'
              color='default'
            >
              分派顺序{index + 1}
            </div>
            <div className='flex tems-center transition opacity-0 group-hover:opacity-100'>
              <div className='mr-2'>
                <Tooltip title='拖动'>
                  <UnorderedListOutlined {...listeners} />
                </Tooltip>
              </div>
              {item.status === 1 ? (
                <div className='flex shrink-0 items-center space-x-2'>
                  <Tooltip title='删除'>
                    <DeleteOutlined
                      onClick={async (e) => {
                        e.stopPropagation();
                        updateStrategyStatus(item.strategyId, 0);
                      }}
                    />
                  </Tooltip>
                  <Tooltip title='开启'>
                    <PoweroffOutlined
                      onClick={async (e) => {
                        e.stopPropagation();
                        updateStrategyStatus(item.strategyId, 2);
                      }}
                    />
                  </Tooltip>
                </div>
              ) : (
                <div
                  className='space-x-2'
                  onClick={async (e) => {
                    e.stopPropagation();
                    updateStrategyStatus(item.strategyId, 1);
                  }}
                >
                  <Tooltip title='关闭'>
                    <StopOutlined className='iconpark-icon h-4 w-4 hover:text-primary' />
                  </Tooltip>
                </div>
              )}
            </div>
          </div>
        </div>
        <div className='ml-5 mt-2 line-clamp-2 text-hint'>{item.strategyRemark || '-'} </div>
      </div>
      <div className='ml-5 mt-3 flex items-center justify-between'>
        <div className='flex'>
          <div className='mr-4 text-hint'>上次修改</div>
          <div className='flex items-center'>
            <div className='flex mr-2'>
              {item.updateAt}
              <div
                style={{
                  fontWeight: 'bolder',
                  marginLeft: '10px',
                }}
              >
                <RHAvatar size={16} className='mr-1' id={item.updateBy} showName={false} />
                {item.updateBy}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Drag;
