import React from 'react';
import { Popover, Timeline, Button } from 'antd';
import { formatTime2, formateDate } from '@/utils';
import SeverityTag from './SeverityTag';
import Avatar from '@/components/Avatar';
import styles from './OperateList.module.less';
import moment from 'moment';

interface Props {
  data: any;
}

enum TYPE {
  I_NOTIFY = 'i_notify',
  I_NEW = 'i_new',
  I_ACK = 'i_ack',
  I_RSLV = 'i_rslv',
  A_NEW = 'a_new',
  I_ASSIGN = 'i_assign',
  I_STORM = 'i_storm',
  A_CLOSE = 'a_close',
  A_SNOOZE = 'a_snooze',
  I_M_FLAPPING = 'i_m_flapping',
  I_M_INHIBIT = 'i_m_inhibit',
  I_REOPEN = 'i_reopen',
  I_M_SILENCE = 'i_m_silence',
  I_SNOOZE = 'i_snooze',
  I_WAKE = 'i_wake',
}

const Acount = ({ id }) => {
  if (id === 'System') {
    return <div className={styles.acount}>系统</div>;
  } else {
    return (
      <div className={styles.acount}>
        <Avatar id={id} />
      </div>
    );
  }
};

interface WrapperPorps {
  item: any;
  top?: React.ReactNode;
  bottom?: React.ReactNode;
}

const ItemWrapper = ({ item, top, bottom }: WrapperPorps) => {
  return (
    <div>
      <div className={styles.top}>
        <div className={styles.l}>
          <Acount id={item.accountId} />
          {top ? top : <></>}
          <span className={styles.time}>{formatTime2(item.createAt)}前</span>
        </div>
        <span className={styles.r}>{formateDate(item.createAt)}</span>
      </div>
      {bottom ? bottom : <></>}
    </div>
  );
};

const openDispatchStrategyDetail = (escalateRuleId?: number | string) => {
  if (!escalateRuleId) return;
  const url = `/alert-strategy?strategyId=${encodeURIComponent(String(escalateRuleId))}`;
  window.open(url, '_blank');
};

export default function OperateList({ data }: Props) {
  const Item = (item) => {
    if (item.type === TYPE.I_NEW) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>手动创建新故障</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.I_M_FLAPPING) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>收敛了该故障</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.A_NEW) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span className='mr-1'>触发新故障，严重程度为</span>
            <SeverityTag type={item?.detail?.severity} />
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.A_CLOSE) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>手动关闭该告警</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.A_SNOOZE) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>屏蔽该告警</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.I_NOTIFY) {
      return (
        <div className={styles.notify}>
          <div className={styles.top}>
            <div className={styles.l}>
              <Acount id={item.accountId} />
              <span>触发了通知，详情如下</span>
              <span className={styles.time}>{formatTime2(item.createAt)}前</span>
            </div>
            <span className={styles.r}>{formateDate(item.createAt)}</span>
          </div>
          <div className={styles.bottom}>
            {item?.detail?.data.map((e, i) => (
              <div className={styles.item} key={i}>
                <div className={styles.left}>
                  <span className={styles.s1}>{e?.detail?.by}</span>
                  <span className={styles.s2}>通知到</span>
                </div>
                <div className={styles.right}>
                  {e?.detail?.persons.map((e) => (
                    <div key={e.personId} className='flex items-center'>
                      <Avatar id={e.personId} />
                      {e.notifyStatusCode && (
                        <div className={`ml-[16px]`}>
                          <span>通知结果：</span>
                          <Popover
                            content={
                              <div>
                                {e.notifyDetailList.map((e, i) => (
                                  <div className='flex justify-between' key={i}>
                                    <span className='mr-[8px]'>{e.requestMsg}</span> <span>{e.requestTime}</span>
                                  </div>
                                ))}
                              </div>
                            }
                          >
                            <span className={`${e.notifyStatusCode === 200 ? 'green-text' : 'red-text'} cursor-pointer`}>{e.notifyStatusMsg}</span>
                          </Popover>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </div>
      );
    }
    if (item.type === TYPE.I_ACK) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>认领了该故障</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.I_RSLV) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            {item?.detail?.type === 'event' ? <span>关联告警恢复，系统自动关闭故障</span> : <span>解决并关闭该故障</span>}
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.I_RSLV) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>收敛了该故障</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.I_ASSIGN) {
      return (
        <div className={styles.assign}>
          <div className={styles.top}>
            <div className={styles.l}>
              <Acount id={item.accountId} />
              {item.accountId === 'System' ? (
                <span>
                  通过分派策略
                  <Button
                    type='link'
                    size='small'
                    className={styles.bold}
                    style={{ padding: 0, margin: '0 4px', verticalAlign: 'baseline' }}
                    onClick={() => openDispatchStrategyDetail(item.detail?.escalateRuleId)}
                  >
                    {item.detail?.escalateRuleName}
                  </Button>
                  的环节
                  <span className={styles.bold}> {item.detail?.layerIdx} </span>
                  分派处理人员为
                </span>
              ) : (
                <span>重新分派处理人员为</span>
              )}
              <span className={styles.time}>{formatTime2(item.createAt)}前</span>
            </div>
            <span className={styles.r}>{formateDate(item.createAt)}</span>
          </div>
          <div className={styles.bottom}>
            {item?.detail?.to.map((e) => (
              <div key={e} className={styles.item}>
                <Avatar id={e} />
              </div>
            ))}
          </div>
        </div>
      );
    }
    if (item.type === TYPE.I_STORM) {
      return (
        <div className={styles.top}>
          <div className={styles.l}>
            <Acount id={item.accountId} />
            <span>聚合告警达到{item.detail?.threshold}条，</span>
            <span>触发风暴预警</span>
            <span className={styles.time}>{formatTime2(item.createAt)}前</span>
          </div>
          <span className={styles.r}>{formateDate(item.createAt)}</span>
        </div>
      );
    }
    if (item.type === TYPE.I_M_INHIBIT) {
      const Bottom = () => {
        return (
          <div className={styles.bottom}>
            抑制规则：<b>{item?.detail?.inhibit_rule_name}</b>，源故障：<b>{item?.detail?.source_incident_title}</b>
          </div>
        );
      };
      return <ItemWrapper item={item} top={<span>故障被抑制，没有触发通知</span>} bottom={<Bottom />}></ItemWrapper>;
    }
    if (item.type === TYPE.I_REOPEN) {
      const Bottom = () => {
        return <div className={styles.bottom}>{item?.detail?.reason}</div>;
      };
      return <ItemWrapper item={item} top={<span>重新打开故障</span>} bottom={<Bottom />}></ItemWrapper>;
    }
    if (item.type === TYPE.I_M_SILENCE) {
      const Bottom = () => {
        return (
          <div className={styles.bottom}>
            静默规则：<b>{item?.detail?.silence_rule_name}</b>
          </div>
        );
      };
      return <ItemWrapper item={item} top={<span>故障被静默，没有触发通知</span>} bottom={<Bottom />}></ItemWrapper>;
    }
    if (item.type === TYPE.I_WAKE) {
      return <ItemWrapper item={item} top={<span>取消屏蔽故障</span>}></ItemWrapper>;
    }
    if (item.type === TYPE.I_SNOOZE) {
      let str = '';
      let duration = moment.duration(item?.detail?.minutes, 'minutes');
      let d = Math.floor(duration.days());
      let h = Math.floor(duration.hours());
      let m = Math.floor(duration.minutes());
      console.log(d, h, m);
      if (d > 0) {
        str += `${d}天`;
      }
      if (h > 0) {
        str += `${h}小时`;
      }
      if (m > 0) {
        str += `${m}分钟`;
      }
      return (
        <ItemWrapper
          item={item}
          top={
            <span>
              屏蔽故障<b>{str}</b>，期间不触发通知和升级
            </span>
          }
        ></ItemWrapper>
      );
    }
  };
  return (
    <div className={styles.wrapper}>
      <Timeline>
        {data?.map((item: any, index: number) => {
          return <Timeline.Item key={index}>{Item(item)}</Timeline.Item>;
        })}
      </Timeline>
    </div>
  );
}
