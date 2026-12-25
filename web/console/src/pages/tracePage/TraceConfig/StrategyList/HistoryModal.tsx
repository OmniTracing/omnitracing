import React, { useState } from 'react';
import { Modal, Tag, Empty, Collapse, Pagination } from 'antd';
import moment from 'moment';
import { TypeOption } from './index';
import styles from './HistoryModal.module.less';

interface IProps {
  visible: boolean;
  historyList: any[];
  historyTotal: number;
  historyPage: number;
  historyPageSize: number;
  typeOptions: TypeOption[];
  scope?: 'service' | 'default';
  onClose: () => void;
  onPageChange: (page: number) => void;
}

function HistoryModal(props: IProps) {
  const { visible, historyList, historyTotal, historyPage, historyPageSize, typeOptions, scope, onClose, onPageChange } = props;

  console.log('HistoryModal', scope);

  return (
    <Modal title='配置历史' open={visible} onCancel={onClose} footer={null} width={640} destroyOnClose className={styles.root}>
      {historyList.length === 0 ? (
        <Empty description='暂无历史记录' />
      ) : (
        <div className='flex flex-col gap-3 h-[500px] overflow-y-auto'>
          {historyList.map((record, index) => (
            <div key={index} className='border border-solid border-gray-200 rounded-lg p-4'>
              <div className='flex items-center justify-between mb-2'>
                <div className='flex items-center gap-4'>
                  <span className='font-medium'>版本 {record.version}</span>
                  <span className='text-gray-500 text-sm'>
                    {record.update_at ? moment(Number(record.update_at) * 1000).format('YYYY-MM-DD HH:mm:ss') : '-'}
                  </span>
                  <span className='text-gray-500 text-sm'>发布人：{record.updater || '-'}</span>
                  {scope === 'default' && <span className='text-gray-500 text-sm'>应用：{record.target_id || '-'}</span>}
                </div>
                <Tag color='blue'>{record.policies?.length ?? 0} 个策略</Tag>
              </div>
              {record.policies?.length > 0 && (
                <Collapse ghost>
                  <Collapse.Panel key='policies' header={<span className='text-gray-500 text-sm'>查看策略详情</span>}>
                    <div className='flex flex-col gap-1'>
                      {record.policies.map((policy: any, pIndex: number) => (
                        <div key={pIndex} className='flex items-center justify-between py-1 px-2 bg-gray-50 rounded'>
                          <span className='text-sm'>{policy.name}</span>
                          <Tag color='blue' className='m-0'>
                            {typeOptions.find((opt) => opt.value === policy.policy_type)?.label ?? policy.policy_type}
                          </Tag>
                        </div>
                      ))}
                    </div>
                  </Collapse.Panel>
                </Collapse>
              )}
            </div>
          ))}
        </div>
      )}
      {historyTotal > historyPageSize && (
        <div className='flex justify-end mt-4'>
          <Pagination current={historyPage} pageSize={historyPageSize} total={historyTotal} size='small' onChange={onPageChange} />
        </div>
      )}
    </Modal>
  );
}

export default HistoryModal;
