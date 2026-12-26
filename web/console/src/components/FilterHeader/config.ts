export const MINSTEP_AUTO = '$__auto_interval_minstep';

export const initFilter = {
  range: { start: 'now-1h', end: 'now' },
  service_name: 'frontend',
  namespace: 'demo',
  autoRefresh: true,
  minstep: MINSTEP_AUTO,
};

export const InitTime = [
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
