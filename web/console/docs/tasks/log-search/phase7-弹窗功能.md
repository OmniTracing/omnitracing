# Phase 7: 弹窗功能 - traceId 跨服务和上下文查看

## 任务概述

**目标**: 实现两个日志查看弹窗：traceId 跨服务日志查看、日志上下文查看。

**预估工时**: 4-5 天

**优先级**: P1（重要）

**依赖**: Phase 4 完成

---

## 1. 功能需求

### 1.1 弹窗 1: TraceId 跨服务日志

**触发方式**:
- 日志列表中，点击 traceId 字段的"跳转"按钮
- 打开 Ant Design Drawer（抽屉）

**集成位置**:
- 复用现有的 traceId 弹窗：`src/pages/tracePage/Detail/Header/index.tsx`
- 替换"自定义Log" Tab，改为"日志" Tab
- 在"日志" Tab 中展示日志查询模块

**布局设计**:

```
┌────────────────────────────────────────────────────────────┐
│ [<] Trace 详情                                     [X]     │
├────────────────────────────────────────────────────────────┤
│ TraceID: abc123def456ghi789                               │
│ 开始时间: 2025-12-08 10:30:45  耗时: 1.23s  服务数: 3    │
├────────────────────────────────────────────────────────────┤
│ [Span瀑布图] [统计分析] [日志] ← 替换"自定义Log"          │
├────────────────────────────────────────────────────────────┤
│ [日志 Tab 内容]                                           │
│ ┌────────────────────────────────────────────────────────┐ │
│ │ 查询条件: {traceId="abc123def456ghi789"}             │ │
│ │ [查询] [Tail]                                         │ │
│ ├──────────┬─────────────────────────────────────────────┤ │
│ │ 字段控制 │ 控制条 + 直方图 + 日志列表                 │ │
│ │          │                                            │ │
│ └──────────┴─────────────────────────────────────────────┘ │
└────────────────────────────────────────────────────────────┘
```

**功能逻辑**:
1. 初始查询条件: `{traceId="xxx"}`（忽略 service_name 条件）
2. 时间区间: 从全局 range 继承
3. 环境: 从全局 namespace 继承
4. 其他功能与主页面一致（字段控制、直方图、列表等）

**注意事项**:
- ⚠️ **跨服务查询**: 不限制 service_name，查询所有服务
- ⚠️ **列表操作**: 不再显示"查看上下文"按钮（避免嵌套过深）

---

### 1.2 弹窗 2: 日志上下文查看

**触发方式**:
- 日志列表中，点击"操作" → "查看上下文"
- 打开 Ant Design Drawer（抽屉）

**布局设计**:

```
┌────────────────────────────────────────────────────────────┐
│ [<] 日志上下文                                     [X]     │
├────────────────────────────────────────────────────────────┤
│ 时间: 2025-12-08 10:30:45.123                            │
│ 上下文范围: [1 分钟 ▼]  步长: [100 条 ▼]  方向: [上下 ▼] │
├────────────────────────────────────────────────────────────┤
│ [日志上下文内容]                                          │
│ ┌────────────────────────────────────────────────────────┐ │
│ │ 查询条件: {service_name="xxx", service_instance_id="yyy"} │
│ │ [查询]                                                │ │
│ ├──────────┬─────────────────────────────────────────────┤ │
│ │ 字段控制 │ 控制条 + 直方图 + 日志列表                 │ │
│ │          │                                            │ │
│ │          │ -5  ERROR  10:30:40  ...                   │ │ ← 索引为负
│ │          │ ...                                        │ │
│ │          │  0  ERROR  10:30:45  ...  ← 原始日志高亮   │ │
│ │          │ +1  INFO   10:30:46  ...                   │ │ ← 索引为正
│ │          │ ...                                        │ │
│ └──────────┴─────────────────────────────────────────────┘ │
└────────────────────────────────────────────────────────────┘
```

**功能逻辑**:
1. **查询条件**:
   - 固定 service_name（与原始日志相同）
   - 固定 service_instance_id（与原始日志相同）
   - 时间范围: 原始日志时间 ± 上下文范围
2. **时间区间选择**:
   - 选项: 30秒、1分钟、5分钟、10分钟、自定义
3. **步长选择**:
   - 选项: 50条、100条、200条、500条
4. **方向选择**:
   - 向上: 只查询原始日志之前的日志
   - 向下: 只查询原始日志之后的日志
   - 上下: 同时查询前后日志（默认）
5. **索引编号**:
   - 原始日志索引为 0，左侧高亮标识
   - 之前的日志索引为负值: -1, -2, -3, ...
   - 之后的日志索引为正值: +1, +2, +3, ...
6. **列表操作**:
   - 不显示"查看上下文"按钮（避免嵌套）
   - 保留 traceId 跳转功能

---

## 2. 技术设计

### 2.1 复用现有 TraceId 弹窗

**文件**: `src/pages/tracePage/Detail/Header/index.tsx` (修改)

**改动**:

```typescript
// 修改 Tabs 配置
<Tabs
  defaultActiveKey='1'
  onChange={tabChange}
  items={[
    {
      label: `Span瀑布图`,
      key: '1',
    },
    {
      label: `统计分析`,
      key: '2',
    },
    {
      label: `日志`, // 修改: "自定义Log" → "日志"
      key: '3',
    },
  ]}
/>
```

**在对应的 Detail 组件中集成日志模块**:

```typescript
// 假设在 src/pages/tracePage/Detail/index.tsx

import LogModule from '@/pages/log';

// 在 tab key='3' 时渲染日志模块
{activeTab === '3' && (
  <LogModule
    filter={{
      service_name: '', // 不限制服务名
      namespace: filter.namespace,
      range: filter.range,
    }}
    initialQuery={`{traceId="${trace.traceID}"}`}
    hideContextAction // 隐藏"查看上下文"按钮
  />
)}
```

### 2.2 日志上下文弹窗组件

**文件**: `src/pages/log/components/LogContextDrawer/index.tsx`

```typescript
import React, { useState, useEffect } from 'react';
import { Drawer, Select, Space } from 'antd';
import moment from 'moment';
import LogModule from '../../index';
import type { LogEntry } from '../../types';
import styles from './index.module.less';

interface LogContextDrawerProps {
  visible: boolean;
  onClose: () => void;
  log: LogEntry | null;
  namespace: string;
}

const CONTEXT_RANGE_OPTIONS = [
  { label: '30秒', value: 30 },
  { label: '1分钟', value: 60 },
  { label: '5分钟', value: 300 },
  { label: '10分钟', value: 600 },
];

const STEP_OPTIONS = [
  { label: '50条', value: 50 },
  { label: '100条', value: 100 },
  { label: '200条', value: 200 },
  { label: '500条', value: 500 },
];

const DIRECTION_OPTIONS = [
  { label: '上下', value: 'both' },
  { label: '向上', value: 'up' },
  { label: '向下', value: 'down' },
];

const LogContextDrawer: React.FC<LogContextDrawerProps> = ({
  visible,
  onClose,
  log,
  namespace,
}) => {
  const [contextRange, setContextRange] = useState(60); // 秒
  const [step, setStep] = useState(100);
  const [direction, setDirection] = useState('both');

  if (!log) return null;

  const logTime = moment(log.timestamp);
  const serviceName = log.fields.service_name;
  const instanceId = log.fields.service_instance_id;

  // 计算时间区间
  const getTimeRange = () => {
    const halfRange = contextRange / 2;
    
    if (direction === 'both') {
      return {
        start: logTime.clone().subtract(halfRange, 'seconds'),
        end: logTime.clone().add(halfRange, 'seconds'),
      };
    } else if (direction === 'up') {
      return {
        start: logTime.clone().subtract(contextRange, 'seconds'),
        end: logTime,
      };
    } else {
      return {
        start: logTime,
        end: logTime.clone().add(contextRange, 'seconds'),
      };
    }
  };

  const timeRange = getTimeRange();

  // 构建查询条件
  const query = `{service_name="${serviceName}", service_instance_id="${instanceId}"}`;

  return (
    <Drawer
      title='日志上下文'
      open={visible}
      onClose={onClose}
      width='80%'
      destroyOnClose
    >
      {/* 控制条 */}
      <div className={styles.contextControl}>
        <div className={styles.logInfo}>
          <span>时间: {logTime.format('YYYY-MM-DD HH:mm:ss.SSS')}</span>
        </div>
        
        <Space>
          <span>上下文范围:</span>
          <Select
            value={contextRange}
            onChange={setContextRange}
            options={CONTEXT_RANGE_OPTIONS}
            style={{ width: 100 }}
          />
          
          <span>步长:</span>
          <Select
            value={step}
            onChange={setStep}
            options={STEP_OPTIONS}
            style={{ width: 100 }}
          />
          
          <span>方向:</span>
          <Select
            value={direction}
            onChange={setDirection}
            options={DIRECTION_OPTIONS}
            style={{ width: 100 }}
          />
        </Space>
      </div>

      {/* 日志模块 */}
      <LogModule
        filter={{
          service_name: serviceName,
          namespace,
          range: {
            start: timeRange.start.format('YYYY-MM-DD HH:mm:ss'),
            end: timeRange.end.format('YYYY-MM-DD HH:mm:ss'),
          },
        }}
        initialQuery={query}
        hideContextAction
        contextMode={{
          originLog: log,
          indexOffset: direction === 'down' ? 1 : (direction === 'up' ? -step : -Math.floor(step / 2)),
        }}
      />
    </Drawer>
  );
};

export default LogContextDrawer;
```

### 2.3 日志模块增强（支持上下文模式）

**文件**: `src/pages/log/index.tsx` (增强)

```typescript
interface LogModuleProps {
  filter: { ... };
  initialQuery?: string;         // 初始查询语句
  hideContextAction?: boolean;   // 隐藏"查看上下文"按钮
  contextMode?: {                // 上下文模式
    originLog: LogEntry;         // 原始日志
    indexOffset: number;         // 索引偏移量
  };
}
```

**索引计算逻辑**:

```typescript
// 在日志列表渲染时，计算索引
const logsWithIndex = logs.map((log, idx) => {
  let index: number | undefined;
  
  if (contextMode) {
    // 找到原始日志的位置
    if (log.timestamp === contextMode.originLog.timestamp) {
      index = 0;
    } else {
      // 根据时间顺序计算索引
      index = contextMode.indexOffset + idx;
    }
  }
  
  return { ...log, index };
});
```

### 2.4 主页面集成弹窗

**文件**: `src/pages/log/index.tsx` (更新)

```typescript
import LogContextDrawer from './components/LogContextDrawer';

const [contextDrawerVisible, setContextDrawerVisible] = useState(false);
const [selectedLog, setSelectedLog] = useState<LogEntry | null>(null);

// 打开上下文弹窗
const handleViewContext = (log: LogEntry) => {
  setSelectedLog(log);
  setContextDrawerVisible(true);
};

return (
  <>
    {/* 主内容 */}
    <LogList
      // ...
      onViewContext={handleViewContext}
    />

    {/* 上下文弹窗 */}
    <LogContextDrawer
      visible={contextDrawerVisible}
      onClose={() => setContextDrawerVisible(false)}
      log={selectedLog}
      namespace={filter.namespace}
    />
  </>
);
```

---

## 3. 接口定义

### 3.1 TraceId 跨服务日志查询

```typescript
/**
 * 复用日志查询接口
 * GET /api/observe-data/v1/api_server/log/query
 * 
 * 特点：不限制 service.name，只按 traceId 查询
 */

// 请求示例
GET /api/observe-data/v1/api_server/log/query?query={trace_id="abc123def456"}&start=1701936000&end=1701939600&limit=100&offset=0

// 注意：
// 1. query 中只包含 trace_id 条件，不包含 service.name
// 2. 这样可以查询到该 traceId 涉及的所有服务的日志
// 3. 响应格式与普通日志查询相同（Stream 响应）
```

### 3.2 日志上下文查询

```typescript
/**
 * 复用日志查询接口
 * GET /api/observe-data/v1/api_server/log/query
 * 
 * 特点：固定 service.name 和 service.instance.id，按时间范围查询
 */

// 请求示例（查询某条日志前后 1 分钟的上下文）
GET /api/observe-data/v1/api_server/log/query?query={service.name="user-service",service.instance.id="10.0.1.23"}&start=1701935985&end=1701936075&limit=100&offset=0

// 参数说明：
// - query: 固定 service.name 和 service.instance.id（与原始日志相同）
// - start: 原始日志时间 - 上下文范围（例如 -30秒）
// - end: 原始日志时间 + 上下文范围（例如 +30秒）
// - limit: 根据步长设置

// 响应格式与普通日志查询相同（Stream 响应）
```

### 3.3 上下文索引计算

```typescript
/**
 * 计算上下文日志的索引
 * 原始日志索引为 0，之前为负数，之后为正数
 */
function calculateContextIndex(
  logs: LogEntry[],
  originLogTime: string,
  direction: 'both' | 'up' | 'down'
): LogEntry[] {
  // 找到原始日志的位置
  const originIndex = logs.findIndex(log => log._time === originLogTime);
  
  if (originIndex === -1) {
    // 原始日志不在结果中，根据时间计算相对索引
    return logs.map((log, idx) => ({
      ...log,
      contextIndex: direction === 'down' ? idx + 1 : -(logs.length - idx),
    }));
  }
  
  // 原始日志在结果中，以它为基准计算索引
  return logs.map((log, idx) => ({
    ...log,
    contextIndex: idx - originIndex,
    isOrigin: idx === originIndex,
  }));
}
```

---

## 4. 开发任务拆解

### Task 7.1: 复用 traceId 弹窗 ✅
- [ ] 找到现有 traceId 弹窗代码
- [ ] 修改 Tab 名称: "自定义Log" → "日志"
- [ ] 集成日志模块到 Tab 中
- [ ] 传递正确的 filter 和 initialQuery
- [ ] 测试跳转交互

### Task 7.2: 实现日志上下文弹窗 ✅
- [ ] 创建 LogContextDrawer 组件
- [ ] 实现上下文范围选择
- [ ] 实现步长和方向选择
- [ ] 计算时间区间逻辑
- [ ] 集成日志模块

### Task 7.3: 增强日志模块（支持上下文模式）✅
- [ ] 添加 initialQuery prop
- [ ] 添加 hideContextAction prop
- [ ] 添加 contextMode prop
- [ ] 实现索引计算逻辑
- [ ] 更新 LogItem 显示索引

### Task 7.4: 集成到主页面 ✅
- [ ] 在主页面添加 LogContextDrawer
- [ ] 连接"查看上下文"按钮事件
- [ ] 测试弹窗打开和关闭
- [ ] 测试上下文查询

### Task 7.5: 样式和交互优化 ✅
- [ ] 原始日志高亮显示
- [ ] 索引编号样式优化
- [ ] 弹窗宽度和高度调整
- [ ] 响应式布局

---

## 5. 验收标准

### 5.1 TraceId 跨服务日志
- [ ] 点击 traceId "跳转"打开弹窗
- [ ] 弹窗复用现有 Trace 详情
- [ ] "日志" Tab 正常显示日志模块
- [ ] 初始查询条件包含 traceId
- [ ] 不限制 service_name
- [ ] 不显示"查看上下文"按钮

### 5.2 日志上下文查看
- [ ] 点击"查看上下文"打开弹窗
- [ ] 时间、范围、步长、方向选择正常
- [ ] 原始日志索引为 0 并高亮
- [ ] 前后日志索引正确（负/正）
- [ ] 查询条件固定 service_name 和 instance_id
- [ ] 不显示"查看上下文"按钮

### 5.3 交互体验
- [ ] 弹窗打开流畅
- [ ] 弹窗关闭后状态清理
- [ ] 多次打开弹窗正常
- [ ] 嵌套弹窗不会出现问题

---

## 6. 注意事项

### 6.1 TraceId 弹窗
- ⚠️ **跨服务查询**: 确保不限制 service_name
- ⚠️ **时间区间**: 继承全局时间，可能跨度较大
- ⚠️ **避免嵌套**: 不显示"查看上下文"按钮

### 6.2 上下文弹窗
- ⚠️ **固定条件**: service_name 和 instance_id 必须固定
- ⚠️ **索引计算**: 需精确计算原始日志位置
- ⚠️ **高亮标识**: 原始日志需醒目标识
- ⚠️ **避免嵌套**: 不显示"查看上下文"按钮

### 6.3 性能考虑
- 弹窗使用 `destroyOnClose` 避免状态残留
- 上下文查询限制合理的步长

---

## 7. 相关文档

- [Phase 4: 增强日志列表](./phase4-增强日志列表.md)
- [TraceId 弹窗集成](./traceid-drawer-integration.md) (待创建)
- [日志上下文设计](./log-context-design.md) (待创建)

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配

