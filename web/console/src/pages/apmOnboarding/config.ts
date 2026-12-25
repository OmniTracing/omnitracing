// 新监控对象接入向导 - 元数据配置
// 未来扩展只需在这里追加条目，并在 guides/ 下补一个对应组件即可

export interface StackItem {
  key: string; // 唯一 key（会传入 guides 分派）
  label: string; // 显示名，如 Java / WEB / 小程序
  tag?: string; // 副标签，如 OpenTelemetry / JS SDK
  desc?: string; // 一句话说明
  enabled: boolean; // 是否可选（false 显示"敬请期待"）
}

export interface ServiceType {
  key: 'backend' | 'frontend';
  label: string;
  desc: string;
  icon: string; // antd 图标名
  stacks: StackItem[];
}

export const SERVICE_TYPES: ServiceType[] = [
  {
    key: 'backend',
    label: '后台服务',
    desc: '接入服务端应用，采集进程、Trace、Metrics 等数据',
    icon: 'CloudServerOutlined',
    stacks: [
      {
        key: 'java',
        label: 'Java',
        tag: 'OpenTelemetry',
        desc: '基于 OpenTelemetry Java Agent 无侵入接入',
        enabled: true,
      },
      {
        key: 'python',
        label: 'Python',
        tag: 'OpenTelemetry',
        desc: '基于 OpenTelemetry Python SDK 接入',
        enabled: true,
      },
      {
        key: 'nodejs',
        label: 'Node.js',
        tag: 'OpenTelemetry',
        desc: '基于 OpenTelemetry Node.js SDK 接入',
        enabled: true,
      },
      // 预留：后续扩展
      // { key: 'go-otel', label: 'Go', tag: 'OpenTelemetry', enabled: false },
    ],
  },
  {
    key: 'frontend',
    label: '端服务',
    desc: '接入用户端应用，采集页面性能、错误、行为等数据',
    icon: 'MobileOutlined',
    stacks: [
      {
        key: 'web',
        label: 'WEB',
        tag: 'JS SDK',
        desc: '通过 JS SDK 接入 H5 / Web 应用',
        enabled: true,
      },
      {
        key: 'miniProgram',
        label: '小程序',
        tag: '微信小程序',
        desc: '通过 npm 包接入微信小程序',
        enabled: true,
      },
    ],
  },
];

export const STEP_TITLES = ['选择服务与技术栈', '填写基本信息', '接入指引', '完成'];
