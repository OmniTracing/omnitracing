export const data = [
  {
    label: '总览',
    url: '/grafana/d/8lD_bHQ4x/apm?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'overview',
  },
  {
    label: 'HTTP主调',
    url: '/grafana/d/8lD_bHQyz/httpe4b8bb-e8b083?&var-instance=$__all&var-grouping=&var-http_route=$__all&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'httpCaller',
  },
  {
    label: 'RPC被调',
    url: '/grafana/d/8lC_bHQ4q/rpce8a2ab-e8b083?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'called',
  },
  {
    label: 'RPC主调',
    url: '/grafana/d/8lC_sdqiow/rpce4b8bb-e8b083?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'caller',
  },
  {
    label: '线程池',
    url: '/grafana/d/eeuzc7q95wlxcb/e7babf-e7a88b-e6b1a0?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'threadPool',
  },
  {
    label: '调用图',
    key: 'callgraph',
  },
  {
    label: 'Kafka',
    url: '/grafana/d/bdl1wdnyv2by8d/kafka?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'kafka',
  },
  {
    label: 'DB',
    url: '/grafana/d/cdl1x62j4622oc/db?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'db',
  },
  {
    label: 'JVM',
    url: '/grafana/d/edl1v8jtm2ubkd/jvm?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'jvm',
  },
  {
    label: '容器',
    url: '/grafana/d/bdl1w3wtpx43kd/nodes?orgId=1&theme=light&kiosk&_dash.hideTimePicker&_dash.hideVariables&_dash.hideLinks',
    key: 'container',
  },
  {
    label: '自定义监控',
    key: 'customMonitoring',
  },
  {
    label: '慢SQL分析',
    key: 'SlowSql',
  },
  {
    label: '日志',
    key: 'log',
    new: true,
  },
  {
    label: '告警',
    key: 'alertRules',
  },
];

export const keyMap = {
  service_name: 'var-service',
  namespace: 'var-namespace',
  instance: 'var-instance',
  minstep: 'var-minstep',
};

export const MINSTEP_AUTO = '$__auto_interval_minstep';

export const initFilter = {
  range: { start: 'now-1h', end: 'now' },
  service_name: 'api-gateway',
  namespace: 'default',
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
