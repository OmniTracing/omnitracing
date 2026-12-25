import { Button, Modal } from 'antd';
import React from 'react';
import { EditOutlined } from '@ant-design/icons';
import { useHistory } from 'react-router-dom';
import styles from './AddModal.module.less';

interface Iprops {
  visible: boolean;
  onOk: () => void;
  onCancel: () => void;
}

function AddModal(props: Iprops) {
  const { visible, onOk, onCancel } = props;
  const history = useHistory();

  const addTemplate = (type: '0' | '1') => {
    history.push(`alert-template/add?type=${type}`);
  };

  return (
    <Modal width={850} title='新建通知模版' footer={null} onCancel={onCancel} open={visible}>
      <div className={styles.panel}>
        <div className={styles.content}>
          <p className={styles.title}>
            <span className={styles.left}>新手模式</span>
            <span className={styles.right}>业务方可以基于下拉框可视化配置告警模版</span>
          </p>
          <div className={styles.container}>
            <Button type='primary' shape='round' icon={<EditOutlined />} onClick={() => addTemplate('1')}>
              可视化模版配置
            </Button>
          </div>
        </div>
        <div className={styles.content}>
          <p className={styles.title}>
            <span className={styles.left}>高级模式</span>
            <span className={styles.right}>使用原生脚本方式配置告警模版</span>
          </p>
          <div className={styles.container}>
            <Button type='primary' shape='round' icon={<EditOutlined />} onClick={() => addTemplate('0')}>
              自定义模版配置
            </Button>
          </div>
        </div>
      </div>
    </Modal>
  );
}

export default AddModal;
