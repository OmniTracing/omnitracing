# Phase 1: 基础架构 - 页面布局和路由配置

## 任务概述

**目标**: 建立日志搜索模块的基础架构，包括页面布局、路由配置、全局状态设计和数据结构定义。

**预估工时**: 1-2 天

**优先级**: P0（必须完成）

---

## 1. 功能需求

### 1.1 页面位置

- **父级页面**: `/apm` (APM 看板)
- **新增 Tab**: `日志` (在现有 tabs 中新增)
- **路由路径**: 无需新增路由，在现有 Grafana 页面中新增 tab

### 1.2 页面布局结构

```
┌─────────────────────────────────────────────────────────────┐
│ PageLayout (APM看板)                                         │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │ Header (服务名、环境、时间区间选择)                        │ │
│ └─────────────────────────────────────────────────────────┘ │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │ Tabs: 总览 | HTTP主调 | ... | 自定义监控 | [日志]         │ │
│ └─────────────────────────────────────────────────────────┘ │
│ ┌─────────────────────────────────────────────────────────┐ │
│ │ [日志 Tab 内容区域]                                       │ │
│ │ ┌─────────────────────────────────────────────────────┐ │ │
│ │ │ 顶部检索区域 (查询输入框 + 查询/Tail 按钮)             │ │ │
│ │ └─────────────────────────────────────────────────────┘ │ │
│ │ ┌──────────┬──────────────────────────────────────────┐ │ │
│ │ │          │  控制条 (直方图开关/排序/下载等)          │ │ │
│ │ │          ├──────────────────────────────────────────┤ │ │
│ │ │  字段    │  数据直方图 (可收起)                       │ │ │
│ │ │  控制    ├──────────────────────────────────────────┤ │ │
│ │ │  面板    │                                          │ │ │
│ │ │          │  日志虚拟列表                             │ │ │
│ │ │  (左侧)  │                                          │ │ │
│ │ │          │                                          │ │ │
│ │ └──────────┴──────────────────────────────────────────┘ │ │
│ └─────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

### 1.3 全局参数获取

从 `CommonStateContext` 和 URL Query 中获取：

- **服务名** (`service_name`): 从 `commonHeader.service_name` 或 URL `?service_name=xxx`
- **时间区间** (`range`): 从 `commonHeader.range` (对象格式 `{start, end}`)
- **环境配置** (`namespace`): 从 `commonHeader.namespace` (prod/grey/pre/uat)
- **业务组** (`businessGroup`): 从 Context 获取当前选中的业务组

参考现有实现：

- `src/pages/grafana/index.tsx` (APM 看板主页)
- `src/pages/grafana/components/Header/index.tsx` (参数获取逻辑)

---

## 2. 技术设计

### 2.1 目录结构

```
src/pages/log/
├── index.tsx                 # 日志 Tab 主组件
├── index.module.less         # 样式文件
├── components/
│   ├── SearchBar/            # 顶部检索区域
│   │   ├── index.tsx
│   │   └── index.module.less
│   ├── FieldControl/         # 字段控制面板
│   │   ├── index.tsx
│   │   └── index.module.less
│   ├── ContentArea/          # 内容区域容器
│   │   ├── index.tsx
│   │   └── index.module.less
│   ├── ControlBar/           # 控制条
│   │   ├── index.tsx
│   │   └── index.module.less
│   ├── Histogram/            # 数据直方图
│   │   ├── index.tsx
│   │   └── index.module.less
│   └── LogList/              # 日志列表
│       ├── index.tsx
│       ├── LogItem.tsx       # 单条日志组件
│       └── index.module.less
├── hooks/
│   ├── useLogQuery.ts        # 日志查询 hook
│   └── useFieldConfig.ts     # 字段配置 hook
├── types.ts                  # 类型定义
└── constants.ts              # 常量定义
```

### 2.2 数据结构定义

```typescript
// types.ts

/** 日志查询参数 */
export interface LogQueryParams {
  service_name: string; // 服务名
  namespace: string; // 环境
  range: {
    // 时间区间
    start: string | number;
    end: string | number;
  };
  query: string; // LogQL 查询语句
  limit?: number; // 分页数量
  direction?: 'forward' | 'backward'; // 排序方向
}

/** 日志条目 */
export interface LogEntry {
  timestamp: string; // 时间戳
  level: string; // 日志级别
  message: string; // 日志内容
  traceId?: string; // TraceID
  spanId?: string; // SpanID
  fields: Record<string, any>; // 所有字段
  index?: number; // 索引编号
}

/** 字段配置 */
export interface FieldConfig {
  name: string; // 字段名
  visible: boolean; // 是否显示
  order: number; // 显示顺序
}

/** 直方图数据点 */
export interface HistogramBucket {
  timestamp: number; // 时间戳
  count: number; // 数量
}
```

### 2.3 状态管理设计

```typescript
// index.tsx 内部状态

interface LogState {
  // 查询条件
  query: string; // 查询语句

  // 字段配置
  fieldConfigs: FieldConfig[]; // 字段显示配置

  // 日志数据
  logs: LogEntry[]; // 日志列表
  loading: boolean; // 加载状态

  // 直方图
  histogramData: HistogramBucket[]; // 直方图数据
  histogramVisible: boolean; // 直方图显示状态

  // 排序和分页
  direction: 'forward' | 'backward'; // 排序方向
  hasMore: boolean; // 是否有更多数据
}
```

---

## 3. 开发任务拆解

### Task 1.1: 在 APM 看板中新增日志 Tab ✅

**文件**: `src/pages/grafana/index.tsx`

**改动**:

1. 在 `data` 配置中新增日志 tab 项
2. 在 `componentMap` 中映射日志组件

```typescript
// src/pages/grafana/config.ts
export const data = [
  // ... 现有 tabs
  {
    label: '日志',
    key: 'log',
  },
];

// src/pages/grafana/index.tsx
import LogModule from '@/pages/log';

const componentMap = {
  callgraph: <CallGraph filter={filter} />,
  customMonitoring: <CustomMonitoring filter={filter} />,
  log: <LogModule filter={filter} />, // 新增
};
```

### Task 1.2: 创建日志模块主组件 ✅

**文件**: `src/pages/log/index.tsx`

**功能**:

1. 接收 `filter` prop (包含 service_name, namespace, range)
2. 初始化组件布局结构（左右分栏）
3. 预留各子组件占位

```typescript
import React, { useState, useEffect, useContext } from 'react';
import { CommonStateContext } from '@/App';
import SearchBar from './components/SearchBar';
import FieldControl from './components/FieldControl';
import ContentArea from './components/ContentArea';
import styles from './index.module.less';

interface LogModuleProps {
  filter: {
    service_name: string;
    namespace: string;
    range: any;
    instance?: string;
  };
}

const LogModule: React.FC<LogModuleProps> = ({ filter }) => {
  const [query, setQuery] = useState('');
  const [fieldConfigs, setFieldConfigs] = useState([]);
  const [logs, setLogs] = useState([]);

  // TODO: 后续实现查询逻辑

  return (
    <div className={styles.logModule}>
      <SearchBar
        query={query}
        onQueryChange={setQuery}
        onSearch={() => {
          /* TODO */
        }}
      />
      <div className={styles.content}>
        <FieldControl fieldConfigs={fieldConfigs} onChange={setFieldConfigs} />
        <ContentArea logs={logs} fieldConfigs={fieldConfigs} />
      </div>
    </div>
  );
};

export default LogModule;
```

### Task 1.3: 创建基础子组件占位 ✅

创建以下组件的基础结构（仅占位，后续 Phase 实现具体功能）:

1. **SearchBar**: 顶部检索区域
2. **FieldControl**: 字段控制面板
3. **ContentArea**: 内容区域容器
4. **ControlBar**: 控制条
5. **Histogram**: 数据直方图
6. **LogList**: 日志列表

每个组件包含：

- 基础 props 接口定义
- 简单的占位 UI
- 样式文件

### Task 1.4: 创建类型定义和常量 ✅

**文件**:

- `src/pages/log/types.ts`
- `src/pages/log/constants.ts`

**内容**:

```typescript
// types.ts - 定义上述数据结构

// constants.ts
export const DEFAULT_LOG_LIMIT = 100;
export const DEFAULT_DIRECTION = 'backward';

// 特殊字段（支持特殊操作）
export const SPECIAL_FIELDS = {
  TRACE_ID: 'traceId',
  SPAN_ID: 'spanId',
  TIMESTAMP: 'timestamp',
  LEVEL: 'level',
};

// 日志级别颜色映射
export const LOG_LEVEL_COLORS = {
  ERROR: '#ff4d4f',
  WARN: '#faad14',
  INFO: '#52c41a',
  DEBUG: '#1890ff',
};
```

### Task 1.5: 创建样式文件 ✅

**文件**: `src/pages/log/index.module.less`

```less
.logModule {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 200px); // 减去 Header 和 Tabs 高度
  background: #fff;

  .content {
    display: flex;
    flex: 1;
    gap: 16px;
    margin-top: 16px;
    overflow: hidden;
  }
}
```

---

## 4. 接口定义

### 4.1 日志查询接口 (Stream 响应)

```typescript
/**
 * 查询日志列表
 * GET /api/observe-data/v1/api_server/log/query
 * 
 * ⚠️ 重要：该接口返回 Stream 响应
 */

// 请求参数 (Query String)
interface LogQueryRequest {
  query: string;    // 查询语法，例如: {service.name="user-service", severity="error"}
  start: string;    // 起始时间，Unix 时间戳（秒）
  end: string;      // 结束时间，Unix 时间戳（秒）
  limit: string;    // 查询批次大小
  offset: string;   // 游标/偏移量
}

// Stream 响应格式（每个 chunk 是一个 JSON 对象）
interface LogQueryStreamItem {
  idx: number;
  hasMore: boolean;
  log: {
    _time?: string;
    _stream_id?: string;
    _stream?: string;
    _msg?: string;
    severity?: string;
    'service.name'?: string;
    'service.namespace'?: string;
    'service.instance.id'?: string;
    [key: string]: any;
  };
}
```

### 4.2 字段列表查询接口

```typescript
/**
 * 查询可用字段列表
 * GET /api/observe-data/v1/api_server/log/field_names
 */

// 请求参数
interface FieldNamesRequest {
  query: string;
  start: string;
  end: string;
}

// 响应格式
interface FieldNamesResponse {
  values?: {
    value: string;  // 字段名
    hits: number;   // 命中记录数
  }[];
}
```

### 4.3 直方图数据接口

```typescript
/**
 * 趋势直方图数据
 * GET /api/observe-data/v1/api_server/log/hitstat
 */

// 请求参数
interface HitstatRequest {
  query: string;
  start: string;
  end: string;
  field: string;    // 聚合维度字段
  step: string;     // 步长（秒）
}

// 响应格式
interface HitstatResponse {
  hits?: {
    fields: { _stream?: string };
    timestamps: string[];
    values: number[];
    total: number;
  }[];
}
```

### 4.4 Tail 实时日志接口 (Stream 响应)

```typescript
/**
 * Tail 实时日志
 * GET /api/observe-data/v1/api_server/log/tail
 * 
 * ⚠️ 重要：该接口返回持续的 Stream 响应，需要实时解析追加
 */

// 请求参数
interface TailRequest {
  query: string;
  start: string;
  end: string;
}

// Stream 响应格式（持续推送，每个 chunk 是一条日志）
interface TailStreamItem {
  idx?: number;
  hasMore?: boolean;
  log?: { /* 同 LogQueryStreamItem.log */ };
}
```

### 4.5 字段值枚举接口

```typescript
/**
 * 获取字段值枚举
 * GET /api/observe-data/v1/api_server/log/field_values
 */

// 请求参数
interface FieldValuesRequest {
  query: string;
  start: string;
  end: string;
  field: string;
  limit: string;
}

// 响应格式
interface FieldValuesResponse {
  values?: { value: string }[];
}
```

---

## 5. 验收标准

### 5.1 功能验收

- [ ] APM 看板中新增"日志" Tab 并可正常切换
- [ ] 日志 Tab 中显示基础布局（顶部检索区 + 左右分栏）
- [ ] 各子组件占位正常显示（无需实现具体功能）
- [ ] 能正确获取到全局参数（service_name, namespace, range）
- [ ] 类型定义和常量文件创建完成

### 5.2 代码规范

- [ ] 遵循项目现有代码风格（React Hooks, TypeScript）
- [ ] 使用 Less Module 编写样式
- [ ] 所有组件添加 TypeScript 类型定义
- [ ] 文件结构清晰，符合项目约定

### 5.3 UI 效果

- [ ] 布局合理，左侧字段面板宽度约 250px，右侧自适应
- [ ] 样式与 APM 看板整体风格一致
- [ ] 响应式布局，内容区域高度自适应

---

## 6. 注意事项

### 6.1 复用现有逻辑

- **参数获取**: 参考 `src/pages/grafana/index.tsx` 的 filter 处理
- **全局状态**: 使用 `CommonStateContext` 获取全局参数
- **时间处理**: 使用 `parseRange` 工具函数解析时间区间

### 6.2 代码质量

- 避免在 Phase 1 实现具体业务逻辑，保持组件简单
- 预留充足的扩展点（props, hooks）
- 确保类型定义完整，避免使用 `any`

### 6.3 性能考虑

- 布局使用 `flex` 布局，避免固定高度
- 为后续虚拟滚动预留容器 `ref`

---

## 7. 相关文档

- [总体需求文档](../log-search.md)
- [Phase 2: 核心查询流程](./phase2-核心查询流程.md)
- [数据结构定义](./data-structures.md) (待创建)

---

## 8. 开发备注

### 8.1 已知问题

- 暂无

### 8.2 待讨论问题

1. ✅ **接口信息**: 接口已确认，详见第 4 节
2. ⚠️ **字段缓存 Key**: 缓存键需要包含 `namespace`
3. ✅ **分页方式**: 使用 offset 分页

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配
