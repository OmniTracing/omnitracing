import { Button, Modal } from 'antd';
import React, { useState, useEffect } from 'react';
import { EditOutlined } from '@ant-design/icons';
import { getTemplateList } from '@/services/warning';
import { useHistory } from 'react-router-dom';
import styles from './AddModal.module.less';

interface Iprops {
  visible: boolean;
  onOk: () => void;
  onCancel: () => void;
  groupId: number | undefined;
  from?: 'apm' | 'alert';
  onOpenForm?: (initialValues: any) => void;
}

function AddModal(props: Iprops) {
  const { visible, from, onOk, groupId, onCancel, onOpenForm } = props;
  const history = useHistory();
  const [data, setData] = useState({
    template_top: [],
    template_more: [],
  });

  const addRule = (type: '1' | '2' | '3') => {
    if (from === 'apm') {
      let initialValues: any = {};
      if (type === '1') {
        initialValues = { rule_type: 'promql_graph', simple: '1' };
      } else if (type === '2') {
        initialValues = { rule_type: 'promql_custom' };
      } else if (type === '3') {
        initialValues = { rule_type: 'promql_metric_group' };
      }
      onCancel();
      onOpenForm?.(initialValues);
    } else {
      if (type === '1') {
        history.push(`/alert-rules/add/${groupId}?simple=1&rule_type=promql_graph&from=${from}`);
      } else if (type === '2') {
        history.push(`/alert-rules/add/${groupId}?rule_type=promql_custom&from=${from}`);
      } else if (type === '3') {
        history.push(`/alert-rules/add/${groupId}?rule_type=promql_metric_group&from=${from}`);
      }
    }
  };

  const addRuleByTemplate = (item: any) => {
    if (from === 'apm') {
      onCancel();
      onOpenForm?.({ rule_type: item.rule_type, templateId: item.id });
    } else {
      history.push(`/alert-rules/add/${groupId}?templateId=${item.id}&rule_type=${item.rule_type}`);
    }
  };

  useEffect(() => {
    getTemplateList().then((res) => {
      setData(res);
    });
  }, []);

  return (
    <Modal width={850} title='新建告警规则' footer={null} onCancel={onCancel} open={visible}>
      <div className={styles.panel}>
        <div className={styles.content}>
          <div className={styles.list1}>
            {data.template_top
              .filter((item: any) => from === 'apm' || !item.rule_type?.includes('vlogs'))
              .map((item: any, i) => {
                return (
                  <div key={i} className={styles.card} onClick={() => addRuleByTemplate(item)}>
                    <div>
                      <img className={styles.icon} src={item?.icon} alt='' />
                    </div>
                    <div className={styles.name}>{item.name}</div>
                    <div className={styles.sub}>{item.description}</div>
                  </div>
                );
              })}
          </div>
        </div>
        <div className={styles.content}>
          <p className={styles.title}>
            <span className={styles.left}>快捷创建</span>
            <span className={styles.right}>平台方推荐的常用配置，创建时可根据自己的业务需要修改配置参数</span>
          </p>
          <div className={styles.list2}>
            {data?.template_more
              .filter((item: any) => from === 'apm' || !item.rule_type?.includes('log'))
              .map((item: any, i) => {
                return (
                  <div key={i} className={styles.card} onClick={() => addRuleByTemplate(item)}>
                    {item.name}
                  </div>
                );
              })}
          </div>
        </div>
        <div className={styles.content}>
          <p className={styles.title}>
            <span className={styles.left}>新手模式</span>
            <span className={styles.right}>业务方可自行选择各类指标，配置各种指标阈值，相比于快速创建更灵活些，适合有多个指标聚合条件的场景</span>
          </p>
          <div className={styles.container}>
            <Button type='primary' shape='round' icon={<EditOutlined />} onClick={() => addRule('3')}>
              自定义指标组告警
            </Button>
          </div>
        </div>
        {from !== 'apm' && (
          <div className={styles.content}>
            <p className={styles.title}>
              <span className={styles.left}>高级模式</span>
              <span className={styles.right}>业务方可自定义PromQL，可灵活实现各种业务方需求，但是学习、配置成本较高</span>
            </p>
            <div className={styles.container}>
              <Button type='primary' shape='round' icon={<EditOutlined />} onClick={() => addRule('2')}>
                自定义PromQL
              </Button>
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
}

export default AddModal;
