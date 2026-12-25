import React, { useContext } from 'react';
import PageLayout from '@/components/pageLayout';
import { Form, Button, Space, Avatar, Tooltip, Popconfirm, message, Typography, Tag } from 'antd';
import type { MenuProps } from 'antd';
import { ProTable, QueryFilter, ProFormSelect, ProFormText, ProFormDateTimeRangePicker } from '@ant-design/pro-components';
import { useEffect, useMemo, useRef, useState } from 'react';
import { getIncidentst, claimIncident, closeIncident, snoozeIncident } from '@/services/alert';
import { statusEnum, statusImg, severityColor } from '../enum';
import { formatTime, formateDate } from '@/utils';
import { UserAddOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import Drawer from '../components/Drawer';
import styles from './index.module.less';
import '../locale';
import _ from 'lodash';
import moment from 'moment';
import ValueSelect from './ValueSelect';
import { MinusCircleOutlined, PlusOutlined } from '@ant-design/icons';
import { CommonStateContext } from '@/App';
import RHAvatar from '@/components/Avatar';
import SnoozedBtn from '../components/SnoozedBtn';
import TimeRangePicker, { parseRange } from '@/components/TimeRangePicker';
import { useHistory } from 'react-router-dom';
import { useQuery } from '@/utils';

export default function index() {
  const [params, setParams] = useState<any>({});
  const [open, setOpen] = useState(false);
  const [currentId, setCurrentId] = useState('');
  const [userEnum, setUserEnum] = useState<any>([]);
  const formRef = useRef<any>();
  const actionRef = useRef<any>();
  const { businessGroup, userList } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const init = useRef<boolean>(false);
  const { t } = useTranslation('incident');
  const initialTime = { start: 'now-7d', end: 'now' };
  const [selectedRowKeys, setSelectedRowKeys] = useState<React.Key[]>([]);
  const history = useHistory();
  const urlQuery = useQuery();

  const columns = [
    {
      dataIndex: 'severity',
      title: '',
      hideInSearch: true,
      width: 8,
      render: (_, record) => <div className={styles.sider} style={{ background: severityColor[record.severity] }}></div>,
    },
    {
      title: '',
      dataIndex: 'alertCnt',
      hideInSearch: true,
      render: (_, record) => {
        return (
          <div className={styles.content}>
            <div>
              <span style={{ wordBreak: 'break-all' }}>{record.title}</span>
              {record.hasAnalysisSummary ? (
                <Tag color='purple' style={{ marginLeft: 8 }}>
                  AI诊断报告
                </Tag>
              ) : null}
            </div>
            <div className={styles.bottom}>
              <img className={styles.statusImg} src={statusImg[record.progress]} alt='' />
              <span className={styles.mr_20}>{statusEnum[record.progress]}</span>
              <span className={styles.w70}>{record.alertCnt}个告警</span>
              <span>故障已持续{formatTime(record)}</span>
            </div>
          </div>
        );
      },
    },
    {
      title: '',
      dataIndex: 'responders',
      width: 110,
      hideInSearch: true,
      render: (_, record) => (
        <div className={styles.responders}>
          <Avatar.Group maxCount={2} size='small' maxStyle={{ color: '#f56a00', backgroundColor: '#fde3cf' }}>
            {record.responders.map((e) => (
              <Tooltip key={e} title={e.responderId} placement='top'>
                <RHAvatar id={e.responderId} showName={false} />
              </Tooltip>
            ))}
          </Avatar.Group>
        </div>
      ),
    },
    {
      title: '',
      dataIndex: 'groupName',
      width: 180,
      hideInSearch: true,
      render: (_, record) => (
        <div className={styles.groupName}>
          <UserAddOutlined />
          <span className={styles.name}>{record.groupName}</span>
        </div>
      ),
    },
    {
      title: '',
      dataIndex: 'startTime',
      width: 140,
      hideInSearch: true,
      render: (_, record) => <div>{formateDate(record.startTime)}</div>,
    },
  ];

  const rowSelection = {
    selectedRowKeys,
    onChange: (newSelectedRowKeys: React.Key[]) => {
      console.log('selectedRowKeys changed: ', newSelectedRowKeys);
      setSelectedRowKeys(newSelectedRowKeys);
    },
  };

  const shieldItems: MenuProps['items'] = [
    {
      key: '1',
      label: '1天',
    },
    {
      key: '2',
      label: '3天',
    },
    {
      key: '3',
      label: '7天',
    },
  ];

  useEffect(() => {
    actionRef.current?.reloadAndRest?.();
  }, [params]);

  useEffect(() => {
    formRef.current.setFieldValue('groupIds', groupId);
    setParams((val) => {
      return {
        ...val,
        groupIds: groupId,
      };
    });
  }, [groupId]);

  useEffect(() => {
    const obj = {};
    if (userList) {
      userList.forEach((e) => {
        obj[e.username] = e.username;
      });
      setUserEnum(obj);
    }
  }, [userList]);

  useEffect(() => {
    formRef.current.setFieldValue('time', initialTime);
    setParams((val) => {
      return {
        ...val,
        time: initialTime,
      };
    });
  }, []);

  useEffect(() => {
    const incidentId = urlQuery.get('incidentId');
    if (incidentId) {
      setOpen(true);
      setCurrentId(incidentId);
    }
  }, [urlQuery]);

  const request = (_params: any) => {
    // 表单搜索项会从 params 传入，传递给后端接口。
    console.log('_params', _params, params);
    let transParam: any = {};
    if (params.time) {
      const parsedRange = parseRange(params.time);
      transParam.startTime = moment(parsedRange.start).unix();
      transParam.endTime = moment(parsedRange.end).unix();
    }
    if (params?.labels) {
      transParam.labels = {};
      for (let index = 0; index < params?.labels.length; index++) {
        transParam.labels[params.labels[index].key] = params.labels[index].value;
      }
    }
    if (params.progress) {
      transParam.progress = [params.progress];
    }
    transParam.groupIds = [groupId];
    if (params.responderIds) {
      transParam.responderIds = [params.responderIds];
    }
    if (params.ackerIds) {
      transParam.ackerIds = [params.ackerIds];
    }
    if (params.severity) {
      transParam.severity = [params.severity];
    }
    transParam.title = params.title;
    transParam.incidentId = params.incidentId;
    transParam.responderIds = params.responderIds;
    const param = {
      ...transParam,
      pageNo: _params.current,
      pageSize: _params.pageSize,
    };

    return getIncidentst(param).then((data) => {
      init.current = true;
      return {
        data: data?.items || [],
        success: true,
        total: data?.total || 0,
      };
    });
  };

  const claim = () => {
    claimIncident({ incidentIds: selectedRowKeys }).then(() => {
      message.success('认领成功');
      setTimeout(() => {
        actionRef.current?.reload();
      }, 1000);
    });
  };

  const close = () => {
    closeIncident({ incidentIds: selectedRowKeys }).then(() => {
      message.success('关闭成功');
      setTimeout(() => {
        actionRef.current?.reload();
      }, 1000);
    });
  };

  const shield = () => {
    setTimeout(() => {
      actionRef.current?.reload();
    }, 1000);
  };

  return (
    <PageLayout title={t('listTitle')}>
      <div className={styles.container}>
        <QueryFilter
          labelWidth='auto'
          onReset={() => {
            setParams({});
          }}
          span={8}
          formRef={formRef}
          defaultCollapsed={false}
          // defaultColsNumber={8}
          onFinish={async (values) => {
            setParams(values);
          }}
          submitter={{
            render: (props, doms) => {
              return [
                <Popconfirm title='确定进行批量认领吗?' placement='bottom' onConfirm={claim} okText='确定' cancelText='取消'>
                  <Button>认领</Button>
                </Popconfirm>,
                <SnoozedBtn ids={selectedRowKeys} success={shield} />,
                <Popconfirm title='确定进行批量关闭吗?' placement='bottom' onConfirm={close} okText='确定' cancelText='取消'>
                  <Button>关闭</Button>
                </Popconfirm>,
                ...doms,
              ];
            },
          }}
        >
          <ProFormSelect
            name='progress'
            label='故障状态'
            valueEnum={{
              '': '全部',
              wait: '未关闭',
              triggered: '待处理',
              processing: '处理中',
              closed: '已关闭',
            }}
          />
          <ProFormSelect
            name='severity'
            label='严重程度'
            valueEnum={{
              '': '全部',
              critical: 'P0',
              warning: 'P1',
              info: 'P2',
            }}
          />
          <ProFormText name='title' label='故障标题' />
          <Form.Item name='time' label='时间区间'>
            <TimeRangePicker style={{ width: '100%' }} dateFormat='YYYY-MM-DD HH:mm:ss' />
          </Form.Item>
          {/* <ProFormDateTimeRangePicker name='time' label='时间区间' /> */}
          <ProFormText name='incidentId' label='故障ID' />
          <ProFormSelect name='responderIds' showSearch mode='multiple' label='处理人' valueEnum={userEnum} />
          <Form.Item label='故障标签'>
            <Form.List name='labels' initialValue={[{ key: '', value: '' }]}>
              {(fields, { add, remove }, { errors }) => (
                <>
                  {fields.map((field, index) => (
                    <Form.Item required={false} style={{ marginBottom: '8px' }} key={field.key}>
                      <Space>
                        <Form.Item {...field} noStyle>
                          <ValueSelect></ValueSelect>
                        </Form.Item>
                        {fields.length > 1 ? <MinusCircleOutlined onClick={() => remove(field.name)} /> : null}
                      </Space>
                    </Form.Item>
                  ))}
                  <Form.Item>
                    <Button type='dashed' onClick={() => add()} icon={<PlusOutlined />}>
                      新增查询条件
                    </Button>
                    <Form.ErrorList errors={errors} />
                  </Form.Item>
                </>
              )}
            </Form.List>
          </Form.Item>
        </QueryFilter>
        <ProTable
          rowKey='incidentId'
          actionRef={actionRef}
          columns={columns}
          options={false}
          search={false}
          scroll={{ x: '100%' }}
          request={request}
          pagination={{
            defaultPageSize: 10,
          }}
          onRow={(record) => {
            return {
              onClick: () => {
                setCurrentId(record.incidentId);
                history.replace({
                  search: `?incidentId=${record.incidentId}`,
                });
                setOpen(true);
              },
            };
          }}
          rowSelection={rowSelection}
          tableAlertRender={false}
        />
        <Drawer
          open={open}
          onClose={() => {
            history.replace({
              search: '',
            });
            setOpen(false);
          }}
          incidentId={currentId}
        />
      </div>
    </PageLayout>
  );
}
