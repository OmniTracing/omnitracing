import React, { useState, useEffect, useRef } from 'react';
import { Radio, Button, message, Modal, Table } from 'antd';
import type { RadioChangeEvent } from 'antd';
import { getCollectorConfig, geConfigRecordApi, setTraceConfig } from '@/services/trace';
import { getMenuPerm } from '@/services/common';
import type { ColumnsType } from 'antd/es/table';
import Editor from '../components/Editor';
import StrategyList from './StrategyList';
import StrategyDefault from './StrategyDefault';
import styles from './index.module.less';
import moment from 'moment';

interface Iprops {
  filter: any;
}

function index(props: Iprops) {
  const { filter } = props;
  const [configType, setConfigType] = useState('strategyList');
  const [content, setContent] = useState('');
  const editorRef = useRef<any>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [data, setData] = useState([]);
  const [contentModalOpen, setContentModalOpen] = useState(false);
  const [operateContent, setOperateContent] = useState('');
  const [hasPermission, setHasPermission] = useState(false);

  const onChange = (e: RadioChangeEvent) => {
    setConfigType(e.target.value);
  };

  const getChangeHistory = () => {
    geConfigRecordApi({
      service_name: filter.service_name,
      namespace: filter.namespace,
      type: configType,
    }).then((res) => {
      console.log(res);
      setData(res);
      setModalOpen(true);
    });
  };

  const update = () => {
    const val = editorRef.current?.getValue();
    setTraceConfig({
      service_name: filter.service_name,
      namespace: filter.namespace,
      config_type: configType,
      config_content: val,
    })
      .then((res) => {
        if (res.err) {
          message.error(res.err);
        } else {
          message.success('更新成功');
        }
      })
      .catch((err) => {
        message.error(err);
      });
  };

  const handleOk = () => {
    setModalOpen(false);
  };

  const handleCancel = () => {
    setModalOpen(false);
  };

  const check = (text) => {
    console.log(text);
    setOperateContent(text);
    setContentModalOpen(true);
  };

  const columns: ColumnsType<any> = [
    {
      title: '变更版本号',
      dataIndex: 'version',
      key: 'version',
    },
    {
      title: '变更时间',
      dataIndex: 'update_at',
      key: 'update_at',
      render: (text) => <span>{moment(text).format('YYYY-MM-DD HH:mm:ss')}</span>,
    },
    {
      title: '变更人',
      dataIndex: 'modifier',
      key: 'modifier',
    },
    {
      title: '操作',
      dataIndex: 'config_content',
      key: 'config_content',
      render: (text) => <a onClick={() => check(text)}>查看</a>,
    },
  ];

  useEffect(() => {
    getCollectorConfig({ service_name: filter.service_name, type: configType, namespace: filter.namespace }).then((res) => {
      setContent(res.config_content);
    });
  }, [configType, filter]);

  useEffect(() => {
    getMenuPerm().then((res) => {
      const { dat } = res;
      if (dat.includes('/trace/config/static')) {
        setHasPermission(true);
      }
    });
  }, []);

  return (
    <div className={styles.wrapper}>
      <div className={styles.header}>
        <Radio.Group onChange={onChange} value={configType}>
          <Radio.Button value='strategyList'>策略列表</Radio.Button>
          {hasPermission && <Radio.Button value='static'>静态配置</Radio.Button>}
          {hasPermission && <Radio.Button value='defaultStrategy'>默认策略</Radio.Button>}
        </Radio.Group>
        {configType === 'static' && <Button onClick={getChangeHistory}>变更记录</Button>}
      </div>
      {configType === 'strategyList' ? (
        <StrategyList filter={filter} />
      ) : configType === 'defaultStrategy' ? (
        <StrategyDefault />
      ) : (
        <>
          <Editor content={content} ref={editorRef} className={styles.editor} />
          <div className='mt-[20px]'>
            <Button type='primary' onClick={update}>
              更新
            </Button>
          </div>
        </>
      )}
      <Modal title='变更记录' width={1000} open={modalOpen} onOk={handleOk} onCancel={handleCancel}>
        <Table columns={columns} dataSource={data} pagination={false} />
      </Modal>
      <Modal title='操作内容' footer={null} open={contentModalOpen} onCancel={() => setContentModalOpen(false)}>
        <div
          style={{
            whiteSpace: 'pre-wrap', // 关键：保留换行符并自动换行
            wordWrap: 'break-word', // 可选：长单词自动换行
            padding: '16px',
          }}
        >
          {operateContent}
        </div>
      </Modal>
    </div>
  );
}

export default index;
