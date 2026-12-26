import purify from 'dompurify';
import React, { useContext } from 'react';
import { useState, useEffect, useRef, useMemo } from 'react';
import { Button, message, Card, Col, Row, Tabs, Space, Avatar, Tooltip, Dropdown, Popover, Input, Typography, Modal, Select } from 'antd';
import type { MenuProps } from 'antd';
import { FieldTimeOutlined, UserOutlined, UserAddOutlined, DownOutlined, CheckOutlined, ClockCircleOutlined } from '@ant-design/icons';
import {
  getIncidentDetail,
  getIncidentAlertlist,
  claimIncident,
  closeIncident,
  operateList,
  wakeIncident,
  getEventCenterEventsApi,
  getIncidentAnalysisSummary,
} from '@/services/alert';
import AiSummaryPanel, { type ISimplificationSummary } from './AiSummaryPanel';
import { getUserList } from '@/services/common';
import { statusEnum, statusImg } from '../enum';
import styles from './Content.module.less';
import LabelList from './LabelList';
import AlertList from '../../alertList/components/List';
import OperateList from './OperateList';
import EventList from './EventList';
import TextMore from '@/components/TextMore';
import SeverityTag from './SeverityTag';
import Claim from './Claim';
import { formateDate, formatTime, sortByKeyValue } from '@/utils';
import moment from 'moment';
import SnoozedInfo from './SnoozedInfo';
import SnoozedBtn from './SnoozedBtn';
import Graph from '@/components/PromGraphCpt/Graph';
import { CommonStateContext } from '@/App';
import RHAvatar from '@/components/Avatar';

const { Text } = Typography;

interface Iprops {
  incidentId: any;
}

const Content = ({ incidentId }: Iprops) => {
  const [data, setData] = useState<any>({});
  const [userList, setUserList] = useState<any>([]);
  const [responders, setResponders] = useState([]);
  const checkedUser = useRef<any>([]);
  const [feed, setFeed] = useState([]);
  const [claimModalOpen, setClaimModalOpen] = useState(false);
  const [snoozedBefore, setSnoozedBefore] = useState('');
  const [range, setRange] = useState<any>({ start: 'now-1h', end: 'now' });
  const rangeRef = useRef<any>({ start: 'now-1h', end: 'now' });
  const [rangeFlag, setRangeFlag] = useState<string>('');
  const [marker, setMarker] = useState('');
  const [plotBands, setPlotBands] = useState({});
  const [metricArr, setMetricArr] = useState([]);
  const [currentMetric, setCurrentMetric] = useState<any>({});
  const [eventList, setEventList] = useState([]);
  // AI 诊断报告(YAPI 277824):仅展示结构化的 simplificationSummary,没有则不展示 AI 诊断报告页签
  const [aiSimplification, setAiSimplification] = useState<ISimplificationSummary | null>(null);
  const [aiSummaryLoading, setAiSummaryLoading] = useState(false);
  // Tabs 受控 activeKey:有 AI 诊断报告时默认选中该页签
  const [activeTabKey, setActiveTabKey] = useState<string>('1');
  // 幂等标记:同一 incidentId 只在首次拿到 summary 时自动选中一次,避免用户切了 tab 又被覆盖
  const summaryAutoSelectedRef = useRef<string | null>(null);
  const { commonHeader } = useContext(CommonStateContext);

  const items: MenuProps['items'] = [
    {
      label: '个人',
      key: '1',
      icon: <UserOutlined />,
    },
  ];

  const menuClick = ({ key }) => {
    if (key === '1') {
      setClaimModalOpen(true);
    }
  };

  const handleClaimOk = () => {
    initData();
    setClaimModalOpen(false);
  };

  const requestAlert = (tablePram) => {
    let params = {
      pageNo: tablePram.current,
      incidentid: incidentId,
      includeEvents: true,
    };
    // 表单搜索项会从 params 传入，传递给后端接口。
    return getIncidentAlertlist(params).then((data) => {
      return {
        data: data?.items || [],
        success: true,
        total: data?.total || 0,
      };
    });
  };

  const claim = () => {
    claimIncident({ incidentIds: [incidentId] }).then(() => {
      message.success('认领成功');
      initData();
    });
  };

  const recover = () => {
    wakeIncident({ incidentIds: [incidentId] }).then(() => {
      message.success('取消屏蔽成功');
      initData();
    });
  };

  const closeInc = () => {
    closeIncident({ incidentIds: [incidentId] }).then(() => {
      message.success('故障已关闭');
      initData();
    });
  };

  const formatTime2 = (msTime) => {
    let time: any = msTime;

    let hour: any = Math.floor(time / 60 / 60);

    hour = hour.toString().padStart(2, '0');

    let minute: any = Math.floor(time / 60) % 60;

    minute = minute.toString().padStart(2, '0');

    return `${hour}小时${minute}分钟`;
  };

  const getEventData = (start: moment.Moment, end: moment.Moment, data) => {
    const params = {
      startTime: start.unix(),
      endTime: end.unix(),
      serviceName: data?.labels?.['service.name'] || data?.labels?.service_name,
      env: commonHeader?.namespace,
    };
    getEventCenterEventsApi(params).then((res) => {
      setEventList(res?.dat?.data?.list || []);
    });
  };

  const initData = () => {
    getIncidentDetail(incidentId).then((res) => {
      let endTime: any = null;
      if (res.closeTime) {
        endTime = moment(res.closeTime * 1000).add(0.5, 'hours');
      } else {
        endTime = moment();
      }
      const newRange = {
        start: moment(res.startTime * 1000).subtract(1, 'hours'),
        end: endTime,
      };
      // 先更新 ref 和其他 state，确保 metricTabs 重新计算时能拿到正确的值
      rangeRef.current = newRange;
      setRange(newRange);
      setRangeFlag(
        `${moment(res.startTime * 1000)
          .subtract(1, 'hours')
          .valueOf()}_${endTime.valueOf()}`,
      );
      if (res.snoozedBefore) {
        setSnoozedBefore(moment.unix(res.snoozedBefore).format('YYYY/MM/DD hh:mm:ss'));
      }
      setResponders(res.responders);
      if (res.eventMetricInfos?.length) {
        const arr = sortByKeyValue(res.eventMetricInfos, 'main_metric', 1);
        setMetricArr(arr);
        setCurrentMetric(arr[0]);
      }
      if (res?.startTime) {
        setMarker(res?.startTime);
      }
      setPlotBands({
        from: res.startTime,
        to: res.closeTime || res.recoverTime,
      });
      getEventData(moment(res.startTime * 1000).subtract(1, 'hours'), endTime, res);
      // setData 放在最后，确保当 metricTabs 因 data 变化重新计算时，
      // rangeRef.current、marker、plotBands 都已经是正确的值
      setData(res);
    });
    operateList(incidentId).then((res) => {
      res.items?.forEach((item) => {
        item.createAt = Math.floor(new Date(item.createAt).getTime() / 1000);
      });
      let obj = {};
      let arr2: any = [];
      for (let index = 0; index < res.items.length; index++) {
        const element = res.items[index];
        if (element.detail.batchId) {
          let id = element.detail.batchId;
          if (obj[id]) {
            obj[id].push(element);
          } else {
            arr2.push(element);
            obj[id] = [];
            obj[id].push(element);
          }
        } else {
          arr2.push(element);
        }
      }
      for (let index = 0; index < arr2.length; index++) {
        const element = arr2[index];
        if (element.type === 'i_notify') {
          element.detail.data = [element];
        }
        if (element.detail.batchId) {
          element.detail.data = obj[element.detail.batchId];
        }
      }
      setFeed(arr2);
    });
  };

  const metricTabs = useMemo(() => {
    if (data?.eventMetricInfos?.length) {
      return data.eventMetricInfos.map((item, index) => {
        return {
          label: item.metric_name,
          key: index,
          children: (
            <div>
              <div className={styles.graphHeader}>
                <span>描述：{item?.describe}</span>
                <div className={styles.right}>
                  <div className={styles.legend1}>
                    <span className={styles.circle}></span>
                    <span>首次出现点</span>
                  </div>
                  <div className={styles.legend2}>
                    <span className={styles.circle}></span>
                    <span>告警触发点</span>
                  </div>
                </div>
              </div>
              <Graph
                key={index}
                url={'/api/n9e/proxy'}
                contentMaxHeight={300}
                datasourceValue={1}
                promql={item.metric_ql}
                setQueryStats={() => {}}
                setErrorContent={() => {}}
                range={rangeRef.current}
                setRange={(newRange: any) => {
                  console.log('newRange', newRange);
                }}
                plotLines={item?.metric_threshold_value}
                setStep={() => {}}
                graphOperates={{ enabled: true }}
                showControl={false}
                unit={item?.unit}
                marker={marker}
                plotBands={plotBands}
                eventBeginTime={data?.eventBeginTime}
                events={eventList}
              />
            </div>
          ),
        };
      });
    }
  }, [data, rangeFlag, plotBands, marker, eventList]);

  const metricChange = (key) => {
    setCurrentMetric(metricArr[key]);
  };

  // 幂等标记:同一 incidentId 只自动触发一次 AI 分析,避免 effect 依赖变化或 StrictMode 下重复触发
  const aiAnalysisTriggeredRef = useRef<string | null>(null);

  const triggerAIAnalysis = () => {
    const searchParams = new URLSearchParams(window.location.search);
    const urlSessionId = searchParams.get('sessionId') || undefined;
    const target = searchParams.get('target');
    window.dispatchEvent(
      new CustomEvent('chatai:sendPrompt', {
        detail: { prompt: `请帮我诊断故障id为${incidentId}的数据`, incidentId },
      }),
    );
  };

  useEffect(() => {
    if (incidentId) {
      initData();
      // 拉 AI 诊断报告(独立于主详情,失败不影响其它)
      setAiSummaryLoading(true);
      setAiSimplification(null);
      summaryAutoSelectedRef.current = null;
      getIncidentAnalysisSummary({ incidentid: incidentId })
        .then((res: any) => {
          const payload = res?.data ?? res ?? {};
          const simplification: ISimplificationSummary | null = payload?.simplificationSummary ?? null;
          setAiSimplification(simplification);
          // 只有 simplificationSummary 有内容时才自动切到 AI 诊断报告页签(每个 incidentId 只自动切一次)
          const hasSimplification = !!simplification;
          if (hasSimplification && summaryAutoSelectedRef.current !== incidentId) {
            summaryAutoSelectedRef.current = incidentId;
            setActiveTabKey('ai');
          }
        })
        .catch((err) => {
          console.warn('[Content] get incident analysis summary failed', err);
        })
        .finally(() => {
          setAiSummaryLoading(false);
        });
    }
  }, [incidentId]);

  useEffect(() => {
    const searchParams = new URLSearchParams(window.location.search);
    const target = searchParams.get('target');
    if (target !== 'aiAnalysis' || !incidentId) return;
    // 已针对该 incidentId 触发过就不再重复触发
    if (aiAnalysisTriggeredRef.current === incidentId) return;
    aiAnalysisTriggeredRef.current = incidentId;
    triggerAIAnalysis();
    // 只依赖 incidentId:避免 data 变化再次派发导致 analysis/status 与 ask 被调用两次
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [incidentId]);

  return (
    <div className={styles.wrapper}>
      <div className={styles.header}>
        <div>
          <div className={styles.title}>
            {data.snoozed ? <SnoozedInfo className={styles.snoozed} time={data.snoozedBefore}></SnoozedInfo> : <></>}
            {data.title}
          </div>
          <div className={styles.bottom}>
            <Space>
              <SeverityTag type={data.severity} />
              <div className={styles.groupName}>
                <UserAddOutlined />
                <span className={styles.name}>{data.groupName}</span>
              </div>
              <div className={styles.progress}>
                <img className={styles.progressImg} src={statusImg[data.progress]} alt='' />
                <span>{statusEnum[data.progress]}</span>
              </div>
              <div>
                ID：
                <Tooltip placement='bottom' title={data?.incidentId}>
                  <Text keyboard copyable={{ text: data?.incidentId }}>
                    {`${data?.incidentId?.slice(-6).toUpperCase()}`}
                  </Text>
                </Tooltip>
              </div>
              <div>
                <Tooltip title='持续时间'>
                  <ClockCircleOutlined style={{ marginRight: '2px' }} />
                  {formatTime(data)}
                </Tooltip>
              </div>
            </Space>
          </div>
        </div>
        {data?.progress !== 'closed' ? (
          <Space>
            <Button onClick={claim}>认领</Button>
            {data?.snoozed ? <Button onClick={recover}>恢复</Button> : <SnoozedBtn ids={[incidentId]} success={initData} />}
            <Dropdown menu={{ items, onClick: menuClick }} trigger={['click']}>
              <Button>
                <Space>
                  重新分派
                  <DownOutlined />
                </Space>
              </Button>
            </Dropdown>
            <Button type='primary' onClick={closeInc}>
              关闭
            </Button>
          </Space>
        ) : (
          <></>
        )}
      </div>
      <Row gutter={16}>
        <Col span={12}>
          <Card>
            <div>
              <FieldTimeOutlined className={styles.mr5} />
              发生时间
            </div>
            <div className={styles.time}>{formatTime2(new Date().getTime() / 1000 - data.startTime)}前</div>
          </Card>
        </Col>
        <Col span={12}>
          <Card>
            <div>
              <UserOutlined className={styles.mr5} />
              处理人员
            </div>
            <div className={styles.responders}>
              {data.responders?.length
                ? data.responders.map((item: any) => (
                    <Tooltip
                      title={item.ackAt ? `${item.responderId}于${formateDate(item.ackAt)}认领` : `${item.responderId}未认领`}
                      placement='bottom'
                    >
                      <div className={`${styles.item} ${item.ackAt ? styles.high : ''}`}>
                        <RHAvatar id={item.responderId} showName={false} />
                        {item.responderId}
                      </div>
                    </Tooltip>
                  ))
                : '无'}
            </div>
          </Card>
        </Col>
      </Row>
      <Card className={styles.content}>
        <div>
          {data?.labels?.cate === 'metric' && data?.eventMetricInfos?.length ? (
            <div>
              <Tabs items={metricTabs} onChange={metricChange} destroyInactiveTabPane></Tabs>
            </div>
          ) : (
            <div>
              <div className={styles.title}>描述</div>
              <div className={styles.inner} dangerouslySetInnerHTML={{ __html: purify.sanitize(data.description || '') }}>
                {/* <TextMore rows={10} text={data.description} /> */}
              </div>
            </div>
          )}
        </div>
        <Button
          type='link'
          className={styles.ai}
          onClick={() => {
            const searchParams = new URLSearchParams(window.location.search);
            const urlSessionId = searchParams.get('sessionId') || undefined;
            console.log('查看AI故障分析', incidentId, urlSessionId);
            window.dispatchEvent(
              new CustomEvent('customai:sendPrompt', {
                detail: {
                  prompt: `请帮我诊断故障id为${incidentId}的数据`,
                  incidentId,
                  sessionId: urlSessionId,
                  fromLink: !!urlSessionId,
                },
              }),
            );
          }}
        >
          查看AI故障分析
        </Button>
      </Card>
      <div>
        <Tabs
          activeKey={activeTabKey}
          onChange={(k) => setActiveTabKey(k)}
          items={[
            // AI 诊断报告:仅当 simplificationSummary 有内容时才展示
            ...(() => {
              const hasSimplification = !!aiSimplification;
              if (!hasSimplification) return [];
              return [
                {
                  label: `AI诊断报告`,
                  key: 'ai',
                  children: (
                    <div>
                      <AiSummaryPanel simplification={aiSimplification} />
                      {/* 底部操作栏:继续就当前故障诊断与智能体对话 */}
                      <div className={styles.aiReportFooter}>
                        <Button
                          type='primary'
                          className={styles.aiContinueBtn}
                          onClick={() => {
                            const searchParams = new URLSearchParams(window.location.search);
                            const urlSessionId = searchParams.get('sessionId') || undefined;
                            window.dispatchEvent(
                              new CustomEvent('customai:sendPrompt', {
                                detail: {
                                  prompt: `请帮我诊断故障id为${incidentId}的数据`,
                                  incidentId,
                                  sessionId: urlSessionId,
                                  fromLink: !!urlSessionId,
                                },
                              }),
                            );
                          }}
                        >
                          继续对话
                        </Button>
                      </div>
                    </div>
                  ),
                },
              ];
            })(),
            {
              label: `故障标签`,
              key: '1',
              children: <LabelList data={data?.labels || []} startTime={data.startTime} />,
            },
            {
              label: `关联告警`,
              key: '2',
              children: <AlertList showSelect={false} request={requestAlert} />,
            },
            {
              label: `时间线`,
              key: '3',
              children: <OperateList data={feed} />,
            },
            {
              label: `事件变更`,
              key: '4',
              children: <EventList range={range} data={data} initialList={eventList} />,
            },
          ]}
        />
      </div>
      <Claim incidentId={incidentId} open={claimModalOpen} originSelect={responders} onCancel={() => setClaimModalOpen(false)} onOk={handleClaimOk} />
    </div>
  );
};

export default Content;
