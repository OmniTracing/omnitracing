import React, { useState, useEffect, useContext } from 'react';
import { Button, Modal, Transfer, Table, message } from 'antd';
import RHAvatar from '@/components/Avatar';
import styles from './index.module.less';
import difference from 'lodash/difference';
import { getUserList } from '@/services/common';
import { CheckOutlined } from '@ant-design/icons';
import { changeFollower } from '@/services/alert';
import { CommonStateContext } from '@/App';

interface Iprops {
  open: boolean;
  incidentId: string;
  onOk?: any;
  onCancel?: any;
  originSelect?: any;
}

const TableTransfer = ({ leftColumns, rightColumns, ...restProps }: any) => (
  <Transfer {...restProps}>
    {({ direction, filteredItems, onItemSelectAll, onItemSelect, selectedKeys: listSelectedKeys, disabled: listDisabled }) => {
      const columns = direction === 'left' ? leftColumns : rightColumns;

      const rowSelection: any = {
        getCheckboxProps: (item) => ({ disabled: listDisabled || item.disabled }),
        onSelectAll(selected, selectedRows) {
          const treeSelectedKeys = selectedRows.filter((item) => !item.disabled).map(({ key }) => key);
          const diffKeys = selected ? difference(treeSelectedKeys, listSelectedKeys) : difference(listSelectedKeys, treeSelectedKeys);
          onItemSelectAll(diffKeys as string[], selected);
        },
        onSelect({ key }, selected) {
          onItemSelect(key as string, selected);
        },
        selectedRowKeys: listSelectedKeys,
      };

      return (
        <Table
          rowSelection={rowSelection}
          columns={columns}
          dataSource={filteredItems}
          size='small'
          className={styles.table}
          scroll={{ y: 500 }}
          style={{ pointerEvents: listDisabled ? 'none' : undefined }}
          onRow={({ key, disabled: itemDisabled }) => ({
            onClick: () => {
              if (itemDisabled || listDisabled) return;
              onItemSelect(key as string, !listSelectedKeys.includes(key as string));
            },
          })}
          pagination={{
            pageSize: 1000,
          }}
        />
      );
    }}
  </Transfer>
);

const leftTableColumns: any = [
  {
    dataIndex: 'username',
    title: 'Name',
    render: (e: any) => (
      <div>
        <RHAvatar id={e} showName={false} />
        <span className={styles.user}>{e}</span>
      </div>
    ),
  },
  {
    dataIndex: 'email',
    title: 'email',
  },
];

const rightTableColumns: any = [
  {
    dataIndex: 'username',
    title: 'Name',
    render: (e: any) => (
      <div className={styles.checkedItem}>
        <div>
          <RHAvatar id={e} showName={false} />
          <span className={styles.user}>{e}</span>
        </div>
        <CheckOutlined />
      </div>
    ),
  },
];

function index(props: Iprops) {
  const { open, onOk, onCancel, originSelect, incidentId } = props;
  const [data, setData] = useState<any>([]);
  const [targetKeys, setTargetKeys] = useState<any[]>([]);
  const { userList } = useContext(CommonStateContext);

  useEffect(() => {
    const arr = originSelect.map((e) => {
      return e.responderId;
    });
    console.log(arr);
    setTargetKeys(arr);
  }, [originSelect]);

  const handleClaimOk = () => {
    changeFollower({
      incidentId: incidentId,
      followers: targetKeys,
    }).then(() => {
      message.success('操作成功');
      onOk();
    });
  };

  const cancelClick = () => {
    onCancel();
  };

  const onChange = (nextTargetKeys: any[]) => {
    console.log(nextTargetKeys);
    setTargetKeys(nextTargetKeys);
  };

  useEffect(() => {
    setData(userList);
  }, [userList]);

  return (
    <Modal width={850} bodyStyle={{ minHeight: 500 }} title='重新分派' okText='确定分派' open={open} onOk={handleClaimOk} onCancel={cancelClick}>
      <TableTransfer
        dataSource={data}
        titles={['选择人员', '当前分派人员']}
        targetKeys={targetKeys}
        showSearch={true}
        onChange={onChange}
        filterOption={(inputValue, item) => item.username!.indexOf(inputValue) !== -1}
        leftColumns={leftTableColumns}
        rightColumns={rightTableColumns}
      />
    </Modal>
  );
}

export default index;
