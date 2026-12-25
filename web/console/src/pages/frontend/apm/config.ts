export const data = [
  {
    label: '总览',
    key: 'overview',
  },
  {
    label: '日志',
    key: 'log',
  },
  {
    label: '问题聚类',
    key: 'errorCluster',
  },
  {
    label: '异常分析',
    key: 'anomalyAnalysis',
  },
  {
    label: 'API监控',
    key: 'apiMonitoring',
  },
  {
    label: '页面访问',
    key: 'pageVisitMonitoring',
  },
  {
    label: '页面性能',
    key: 'pagePerformance',
  },
  {
    label: 'Session',
    key: 'session',
  },
  {
    label: '告警',
    key: 'alertRules',
  },
  // {
  //   label: '自定义监控',
  //   key: 'customMonitoring',
  // },
];

export const keyMap = {
  fe_service_name: 'var-service',
  namespace: 'var-namespace',
  instance: 'var-instance',
  minstep: 'var-minstep',
};

export const MINSTEP_AUTO = '$__auto_interval_minstep';

export const initFilter = {
  range: { start: 'now-1h', end: 'now' },
  fe_service_name: '',
  namespace: 'prod',
  minstep: MINSTEP_AUTO,
};

export const InitTime = [
  {
    label: 'auto',
    value: MINSTEP_AUTO,
  },
  {
    label: '1m',
    value: '1m',
  },
  {
    label: '5m',
    value: '5m',
  },
  {
    label: '10m',
    value: '10m',
  },
  {
    label: '30m',
    value: '30m',
  },
  {
    label: '1h',
    value: '1h',
  },
];

export const InitTime2 = [
  {
    label: 'auto',
    value: MINSTEP_AUTO,
  },
  {
    label: '10s',
    value: '10s',
  },
  {
    label: '20s',
    value: '20s',
  },
  {
    label: '1m',
    value: '1m',
  },
  {
    label: '5m',
    value: '5m',
  },
  {
    label: '10m',
    value: '10m',
  },
  {
    label: '30m',
    value: '30m',
  },
  {
    label: '1h',
    value: '1h',
  },
];

export const StepMap = {
  [MINSTEP_AUTO]: 60,
  '10s': 10,
  '20s': 20,
  '1m': 60,
  '5m': 300,
  '10m': 600,
  '30m': 1800,
  '1h': 3600,
};
