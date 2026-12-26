import React, { useState, useEffect, useContext, useRef } from 'react';
import { DatePicker, Card, Spin, Tooltip } from 'antd';
import { InfoCircleOutlined } from '@ant-design/icons';
import { queryIndicatorData, queryChartData, queryUserIndicator, queryAvailabilityRatio, getTop10 } from '@/services/dataAnalysis';
import PageLayout from '@/components/pageLayout';
import { CommonStateContext } from '@/App';
import { ProTable } from '@ant-design/pro-components';
import moment from 'moment';
import styles from './index.module.less';
import * as echarts from 'echarts';

const { RangePicker } = DatePicker;

const index = () => {
  const { businessGroup } = useContext(CommonStateContext);
  const groupId = businessGroup?.ids as unknown as number;
  const pieRef1 = useRef<any>(null);
  const pieRef2 = useRef<any>(null);
  const pieRef3 = useRef<any>(null);
  // 获取最近一个月的开始时间
  const currentDate = moment();
  // 获取最近一个月的结束时间
  const lastMonthEnd = moment().subtract(1, 'months');
  const [time, setTime] = useState<any>([lastMonthEnd, currentDate]);
  const [statistics, setStatistics] = useState([]);
  const actionRef1 = useRef<any>();
  const actionRef2 = useRef<any>();
  const actionRef3 = useRef<any>();
  const [totalLoading, setTotalLoading] = useState(false);
  const [noise, setNoise] = useState<any>({});

  useEffect(() => {
    if (groupId) {
      getStatistics();
      getPie1();
      getPie2();
      getPie3();
      actionRef1.current?.reloadAndRest();
      actionRef2.current?.reloadAndRest();
      actionRef3.current?.reloadAndRest();
    }
  }, [groupId, time]);

  const getStatistics = () => {
    setTotalLoading(true);
    queryIndicatorData({
      bizGroupId: groupId,
      source: 0,
      startTime: time[0].unix(),
      endTime: time[1].unix(),
    }).then((res) => {
      for (let i = res.length - 1; i > 0; i--) {
        if (res[i].id === 7) {
          setNoise(res[i]);
          res.splice(i, 1);
        }
      }
      setStatistics(res);
      setTotalLoading(false);
    });
  };

  const getPie1 = () => {
    queryChartData({
      bizGroupId: groupId,
      source: 0,
      startTime: time[0].unix(),
      endTime: time[1].unix(),
      chartCode: 1,
    }).then((res) => {
      const data = Array.isArray(res?.dataList) ? res.dataList : [];
      const myChart = echarts.init(pieRef1.current);
      let option;

      option = {
        title: {
          text: '服务异常分布概况',
          left: 'center',
        },
        tooltip: {
          trigger: 'item',
          formatter: '{b} : {c} ({d}%)',
        },
        legend: {
          type: 'scroll',
          orient: 'vertical',
          right: 10,
          top: 20,
          bottom: 20,
        },
        series: [
          {
            type: 'pie',
            radius: '50%',
            data: data,
            center: ['40%', '40%'],
            emphasis: {
              itemStyle: {
                shadowBlur: 10,
                shadowOffsetX: 0,
                shadowColor: 'rgba(0, 0, 0, 0.5)',
              },
            },
          },
        ],
      };

      option && myChart.setOption(option);
    });
  };

  const getPie2 = () => {
    queryChartData({
      bizGroupId: groupId,
      source: 0,
      startTime: time[0].unix(),
      endTime: time[1].unix(),
      chartCode: 2,
    }).then((res) => {
      const data = Array.isArray(res?.dataList) ? res.dataList : [];
      const myChart = echarts.init(pieRef2.current);
      console.log('myChart', myChart, pieRef2.current);
      let option;

      option = {
        title: {
          text: '告警类型分布概况',
          left: 'center',
        },
        tooltip: {
          trigger: 'item',
          formatter: '{b} : {c} ({d}%)',
        },
        legend: {
          bottom: 10,
          left: 'center',
        },
        series: [
          {
            type: 'pie',
            radius: '50%',
            data: data,
            center: ['50%', '40%'],
            emphasis: {
              itemStyle: {
                shadowBlur: 10,
                shadowOffsetX: 0,
                shadowColor: 'rgba(0, 0, 0, 0.5)',
              },
            },
          },
        ],
      };

      option && myChart.setOption(option);
    });
  };

  const getPie3 = () => {
    queryChartData({
      bizGroupId: groupId,
      source: 0,
      startTime: time[0].unix(),
      endTime: time[1].unix(),
      chartCode: 4,
    }).then((res) => {
      const data = Array.isArray(res?.dataList) ? res.dataList : [];
      const myChart = echarts.init(pieRef3.current);
      const xData = data.map((e) => e.time);
      const yData1 = data.map((e) => e.eventCount);
      const yData2 = data.map((e) => e.alertCount);
      let option;

      option = {
        title: {
          text: '每日告警趋势图',
          left: 'center',
        },
        legend: {
          data: ['告警数量', '故障数量'],
          left: '10%',
        },
        tooltip: {
          trigger: 'axis',
          axisPointer: {
            type: 'shadow',
          },
        },
        xAxis: {
          type: 'category',
          data: xData,
          splitLine: {
            show: false,
          },
        },
        yAxis: {
          type: 'value',
        },
        series: [
          {
            name: '故障数量',
            data: yData2,
            type: 'bar',
            stack: 'one',
            itemStyle: {
              color: '#ee7874',
            },
          },
          {
            name: '告警数量',
            data: yData1,
            type: 'bar',
            stack: 'one',
            itemStyle: {
              color: '#f3c96b99',
            },
          },
        ],
      };

      option && myChart.setOption(option);
    });
  };

  const columns1 = [
    {
      title: '故障标题',
      dataIndex: 'title',
      key: 'title',
    },
    {
      title: '故障次数',
      dataIndex: 'cnt',
      key: 'cnt',
    },
  ];

  const columns2 = [
    {
      title: '组员名称',
      dataIndex: 'username',
      key: 'username',
    },
    {
      title: 'MTTA P50',
      dataIndex: 'mttaP50',
      key: 'mttaP50',
    },
    {
      title: 'MTTA P90',
      dataIndex: 'mttaP90',
      key: 'mttaP90',
    },
    {
      title: 'MTTR P50',
      key: 'mttrP50',
      dataIndex: 'mttrP50',
    },
    {
      title: 'MTTR P90',
      key: 'mttrP90',
      dataIndex: 'mttrP90',
    },
    {
      title: '告警总数',
      key: 'alertCount',
      dataIndex: 'alertCount',
    },
    {
      title: '故障未处理数',
      key: 'alertNotAckCount',
      dataIndex: 'alertNotAckCount',
    },
  ];

  const columns3 = [
    {
      title: '服务名称',
      dataIndex: 'serviceName',
      key: 'serviceName',
    },
    {
      title: 'dubbo接口成功率',
      dataIndex: 'dubboApiSuccessRate',
      key: 'dubboApiSuccessRate',
    },
    {
      title: 'http接口成功率',
      dataIndex: 'httpApiSuccessRate',
      key: 'httpApiSuccessRate',
    },
    {
      title: '服务整体可用率',
      key: 'serviceAvailabilityRatio',
      dataIndex: 'serviceAvailabilityRatio',
    },
  ];

  const extra = (id) => {
    if (id === 1 || id === 2) {
      return `平均故障修复时间（故障真实发生时间 - 故障点击修复时间, 从小到大排序第${id === 1 ? '50%' : '90%'}位置数值）`;
    }
    if (id === 3 || id === 4) {
      return `平均响应时间（故障真实发生时间 - 故障认领时间, 从小到大排序第${id === 3 ? '50' : '90'}%位置数值）`;
    }
    if (id === 5 || id === 6) {
      return `平均故障发现时间（故障真实发生时间 - 故障发生通知时间, 从小到大排序第${id === 5 ? '50' : '90'}%位置数值）`;
    }
    if (id === 7) {
      return '(原始告警数量 - 降噪后的有效告警数量) / 原始告警数量 * 100%';
    }
  };

  return (
    <PageLayout title='统计分析'>
      <div className={styles.container}>
        <div className={styles.time}>
          <RangePicker showTime value={time} onChange={(val) => setTime(val)} format='YYYY-MM-DD HH:mm:ss' />
        </div>

        <Spin spinning={totalLoading}>
          <div className={styles.total}>
            {statistics.map((e: any, index) => (
              <div className={styles.item} key={index}>
                <Card
                  title={e.name}
                  extra={
                    <Tooltip placement='top' title={extra(e.id)}>
                      <InfoCircleOutlined style={{ cursor: 'pointer' }} />
                    </Tooltip>
                  }
                >
                  <span style={{ fontSize: '16px' }}>{e.value}</span>
                </Card>
              </div>
            ))}
          </div>
        </Spin>
        <div className={styles.pieWrapper}>
          <div className={styles.pie1} ref={pieRef1}></div>
          <div className={styles.pie2} ref={pieRef2}></div>
        </div>
        <div className={`${styles.barWrapper} ${styles.barWrapper1}`}>
          {/* <Card
            className={styles.card}
            title={noise?.name}
            extra={
              <Tooltip placement='top' title='(原始告警数量 - 降噪后的有效告警数量) / 原始告警数量 * 100%'>
                <InfoCircleOutlined style={{ cursor: 'pointer' }} />
              </Tooltip>
            }
          >
            <span style={{ fontSize: '16px' }}>{noise?.value}</span>
          </Card> */}
          <div className={styles.noise}>
            <div className={styles.circle}>
              {/* <Tooltip placement='top' title='(原始告警数量 - 降噪后的有效告警数量) / 原始告警数量 * 100%'>
                <div className={styles.tip}>
                  <InfoCircleOutlined style={{ cursor: 'pointer' }} />
                </div>
              </Tooltip> */}
              <div className={styles.wrapper}>
                <div className={styles.name}>{noise?.name}</div>
                <div className={styles.value}>{noise?.value}</div>
              </div>
            </div>
            <div className={styles.info}>(原始告警数量 - 降噪后的有效告警数量) / 原始告警数量 * 100%</div>
          </div>
          <div className={styles.bar} ref={pieRef3}></div>
        </div>
        <div className={styles.tableWrapper}>
          <div className={styles.title}>TOP 10 异常信息</div>
          <ProTable
            columns={columns1}
            actionRef={actionRef1}
            search={false}
            options={false}
            pagination={false}
            request={(tablePram) => {
              return getTop10({
                bizGroupId: groupId,
                source: 0,
                pageNo: tablePram.current || 1,
                pageSize: tablePram.pageSize || 10,
                startTime: time[0].unix(),
                endTime: time[1].unix(),
              }).then((data) => {
                return {
                  data: data || [],
                  success: true,
                };
              });
            }}
          />
        </div>
        <div className={styles.tableWrapper}>
          <div className={styles.title}>组员告警跟进详情统计</div>
          <ProTable
            columns={columns2}
            actionRef={actionRef2}
            search={false}
            options={false}
            pagination={{
              pageSize: 10,
            }}
            request={(tablePram) => {
              return queryUserIndicator({
                bizGroupId: groupId,
                source: 0,
                pageNo: tablePram.current || 1,
                pageSize: tablePram.pageSize || 10,
                startTime: time[0].unix(),
                endTime: time[1].unix(),
              }).then((data) => {
                return {
                  data: data?.items || [],
                  success: true,
                  total: data?.total || 0,
                };
              });
            }}
          />
        </div>
        <div className={styles.tableWrapper}>
          <div className={styles.title}>服务可用率统计</div>
          <ProTable
            columns={columns3}
            actionRef={actionRef3}
            search={false}
            options={false}
            pagination={{
              pageSize: 10,
            }}
            request={(tablePram) => {
              return queryAvailabilityRatio({
                bizGroupId: groupId,
                source: 0,
                pageNo: tablePram.current || 1,
                pageSize: tablePram.pageSize || 10,
                startTime: time[0].unix(),
                endTime: time[1].unix(),
              }).then((data) => {
                return {
                  data: data?.items || [],
                  success: true,
                  total: data?.total || 0,
                };
              });
            }}
          />
        </div>
      </div>
    </PageLayout>
  );
};

export default index;
