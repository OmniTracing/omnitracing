# Phase 2: 核心查询流程 - 顶部检索区和日志列表基础版

## 任务概述

**目标**: 实现最小可用的日志查询流程，包括查询输入、查询按钮、日志列表展示，打通端到端的数据流。

**预估工时**: 3-4 天

**优先级**: P0（必须完成）

**依赖**: Phase 1 完成

**状态**: ✅ 已完成

---

## 完成情况

### 已完成的文件

| 文件 | 说明 |
|------|------|
| `src/services/log.ts` | Stream 请求处理，支持中断 |
| `src/pages/log/hooks/useLogQuery.ts` | 查询逻辑 Hook，支持加载更多 |
| `src/pages/log/components/SearchBar/index.tsx` | Ctrl/Cmd+Enter 快捷键，Tail 禁用+tooltip |
| `src/pages/log/components/LogList/index.tsx` | Table 展示 + Modal 详情 |
| `src/pages/log/index.tsx` | 集成 useLogQuery Hook |

### 实现说明

1. **Stream 请求处理**: 使用 `fetch` + `ReadableStream` 读取 NDJSON 响应
2. **分页加载**: 通过 `limit` 和 `offset` 参数实现，hasMore 判断是否还有数据
3. **请求中断**: 支持 `AbortController` 取消请求，防止竞态条件
4. **时间转换**: 使用 `timeRangeUnix()` 将 IRawTimeRange 转换为 Unix 秒级时间戳

### 延后到 Phase 4 的功能

- **滚动加载**: 当前使用"加载更多"按钮，Phase 4 实现虚拟滚动时改为滚动到底部自动加载

---

## 1. 功能需求

### 1.1 顶部检索区域

```
┌──────────────────────────────────────────────────────────┐
│ 查询条件: [_______________________文本框________________] │
│          [查询 按钮] [Tail 按钮(灰色禁用)]                │
└──────────────────────────────────────────────────────────┘
```

**功能点**:
1. **查询输入框**: 
   - 使用普通 `<Input.TextArea>` (Monaco Editor 后续 Phase 6 实现)
   - 支持多行输入，高度 80px
   - placeholder: "请输入 Grafana Loki 查询语句，例如: {level=\"error\"}"
   
2. **查询按钮**:
   - 点击触发日志查询
   - 查询中显示 loading 状态
   - 快捷键支持: `Ctrl/Cmd + Enter`

3. **Tail 按钮**:
   - Phase 2 暂时禁用（灰色显示）
   - tooltip: "实时日志功能将在后续版本支持"

### 1.2 日志列表基础版

**简化设计**（Phase 4 实现完整版）:
1. **列表布局**:
   - 表格形式展示（使用 Ant Design Table）
   - 固定高度，普通滚动（暂不实现虚拟滚动）
   - 每页显示 100 条

2. **显示字段**（硬编码，Phase 3 支持动态配置）:
   - 时间戳 (timestamp)
   - 日志级别 (level) - 带颜色标识
   - 消息内容 (message)
   - TraceID (traceId) - 如果有

3. **基础交互**:
   - 单条日志可点击展开查看完整 JSON
   - 暂不支持高亮、复制等功能

### 1.3 数据流程

```
用户输入 query
    ↓
点击查询按钮
    ↓
拼接查询参数 (service_name, namespace, range, query)
    ↓
调用日志查询接口
    ↓
解析返回数据
    ↓
渲染日志列表
```

---

## 2. 技术设计

### 2.1 顶部检索区组件

**文件**: `src/pages/log/components/SearchBar/index.tsx`

```typescript
import React, { useState } from 'react';
import { Input, Button, Space, Tooltip } from 'antd';
import { SearchOutlined, ThunderboltOutlined } from '@ant-design/icons';
import styles from './index.module.less';

interface SearchBarProps {
  query: string;
  onQueryChange: (query: string) => void;
  onSearch: () => void;
  loading?: boolean;
}

const SearchBar: React.FC<SearchBarProps> = ({
  query,
  onQueryChange,
  onSearch,
  loading = false,
}) => {
  const handleKeyDown = (e: React.KeyboardEvent) => {
    if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
      e.preventDefault();
      onSearch();
    }
  };

  return (
    <div className={styles.searchBar}>
      <div className={styles.label}>查询条件:</div>
      <Input.TextArea
        value={query}
        onChange={(e) => onQueryChange(e.target.value)}
        onKeyDown={handleKeyDown}
        placeholder='请输入 Grafana Loki 查询语句，例如: {level="error"}'
        rows={3}
        className={styles.input}
      />
      <Space className={styles.actions}>
        <Button
          type='primary'
          icon={<SearchOutlined />}
          onClick={onSearch}
          loading={loading}
        >
          查询
        </Button>
        <Tooltip title='实时日志功能将在后续版本支持'>
          <Button
            icon={<ThunderboltOutlined />}
            disabled
          >
            Tail
          </Button>
        </Tooltip>
      </Space>
    </div>
  );
};

export default SearchBar;
```

**样式**: `src/pages/log/components/SearchBar/index.module.less`

```less
.searchBar {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  background: #fafafa;
  border-radius: 4px;

  .label {
    line-height: 32px;
    font-weight: 500;
    white-space: nowrap;
  }

  .input {
    flex: 1;
    font-family: 'Monaco', 'Menlo', monospace;
    font-size: 13px;
  }

  .actions {
    margin-top: 4px;
  }
}
```

### 2.2 日志列表组件（基础版）

**文件**: `src/pages/log/components/LogList/index.tsx`

```typescript
import React, { useState } from 'react';
import { Table, Tag, Modal } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import moment from 'moment';
import { LogEntry } from '../../types';
import { LOG_LEVEL_COLORS } from '../../constants';
import styles from './index.module.less';

interface LogListProps {
  logs: LogEntry[];
  loading?: boolean;
}

const LogList: React.FC<LogListProps> = ({ logs, loading = false }) => {
  const [expandedLog, setExpandedLog] = useState<LogEntry | null>(null);

  const columns: ColumnsType<LogEntry> = [
    {
      title: '时间',
      dataIndex: 'timestamp',
      key: 'timestamp',
      width: 180,
      render: (timestamp: string) => moment(timestamp).format('YYYY-MM-DD HH:mm:ss.SSS'),
    },
    {
      title: '级别',
      dataIndex: 'level',
      key: 'level',
      width: 80,
      render: (level: string) => (
        <Tag color={LOG_LEVEL_COLORS[level?.toUpperCase()] || 'default'}>
          {level || 'INFO'}
        </Tag>
      ),
    },
    {
      title: '消息',
      dataIndex: 'message',
      key: 'message',
      ellipsis: true,
    },
    {
      title: 'TraceID',
      dataIndex: 'traceId',
      key: 'traceId',
      width: 200,
      render: (traceId: string) => traceId || '-',
    },
  ];

  return (
    <>
      <Table
        className={styles.logList}
        columns={columns}
        dataSource={logs}
        loading={loading}
        rowKey={(record, index) => `${record.timestamp}-${index}`}
        pagination={{
          pageSize: 100,
          showTotal: (total) => `共 ${total} 条`,
          showSizeChanger: false,
        }}
        scroll={{ y: 'calc(100vh - 400px)' }}
        onRow={(record) => ({
          onClick: () => setExpandedLog(record),
        })}
      />
      
      <Modal
        title='日志详情'
        open={!!expandedLog}
        onCancel={() => setExpandedLog(null)}
        footer={null}
        width={800}
      >
        {expandedLog && (
          <pre className={styles.jsonView}>
            {JSON.stringify(expandedLog.fields, null, 2)}
          </pre>
        )}
      </Modal>
    </>
  );
};

export default LogList;
```

### 2.3 数据查询 Hook

**文件**: `src/pages/log/hooks/useLogQuery.ts`

```typescript
import { useState, useCallback } from 'react';
import { message } from 'antd';
import moment from 'moment';
import { getLogList } from '@/services/log'; // TODO: 待创建
import { parseRange } from '@/components/TimeRangePicker';
import type { LogEntry, LogQueryParams } from '../types';

export const useLogQuery = (filter: any) => {
  const [logs, setLogs] = useState<LogEntry[]>([]);
  const [loading, setLoading] = useState(false);
  const [hasMore, setHasMore] = useState(false);

  const query = useCallback(
    async (queryStr: string) => {
      if (!queryStr.trim()) {
        message.warning('请输入查询语句');
        return;
      }

      if (!filter.service_name) {
        message.error('请先选择服务名');
        return;
      }

      setLoading(true);
      try {
        const parsedRange = parseRange(filter.range);
        const params: LogQueryParams = {
          service_name: filter.service_name,
          namespace: filter.namespace,
          range: {
            start: moment(parsedRange.start).unix(),
            end: moment(parsedRange.end).unix(),
          },
          query: queryStr,
          limit: 100,
          direction: 'backward',
        };

        const res = await getLogList(params);
        
        if (res.success) {
          setLogs(res.data.logs || []);
          setHasMore(res.data.hasMore || false);
        } else {
          message.error(res.err || '查询失败');
        }
      } catch (error) {
        console.error('查询日志失败:', error);
        message.error('查询失败，请稍后重试');
      } finally {
        setLoading(false);
      }
    },
    [filter],
  );

  return { logs, loading, hasMore, query };
};
```

### 2.4 服务层接口

**文件**: `src/services/log.ts` (新建)

```typescript
import request from '@/utils/request';
import type { LogQueryParams, LogEntry } from '@/pages/log/types';

// TODO: 接口地址需要确认
const LOG_API_PREFIX = '/api/v1/log';

/**
 * 查询日志列表
 */
export function getLogList(params: LogQueryParams) {
  return request(`${LOG_API_PREFIX}/query`, {
    method: 'POST',
    data: params,
  }).then((res) => {
    return {
      success: res.success || true,
      data: {
        logs: res.data?.logs || [],
        hasMore: res.data?.hasMore || false,
        cursor: res.data?.cursor,
      },
      err: res.err,
    };
  });
}

// TODO: 需要补充完整的接口定义
// 问题：
// 1. 接口地址是什么？
// 2. 是否需要 datasource_id？
// 3. 返回的日志字段结构是什么？
```

### 2.5 主组件集成

**文件**: `src/pages/log/index.tsx` (更新)

```typescript
import React, { useState } from 'react';
import SearchBar from './components/SearchBar';
import FieldControl from './components/FieldControl';
import LogList from './components/LogList';
import { useLogQuery } from './hooks/useLogQuery';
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
  const { logs, loading, query: executeQuery } = useLogQuery(filter);

  const handleSearch = () => {
    executeQuery(query);
  };

  return (
    <div className={styles.logModule}>
      <SearchBar 
        query={query}
        onQueryChange={setQuery}
        onSearch={handleSearch}
        loading={loading}
      />
      
      <div className={styles.content}>
        {/* Phase 3 实现字段控制 */}
        <div className={styles.placeholder}>
          字段控制面板（Phase 3 实现）
        </div>
        
        <div className={styles.logArea}>
          <LogList logs={logs} loading={loading} />
        </div>
      </div>
    </div>
  );
};

export default LogModule;
```

---

## 3. 接口定义

### 3.1 日志查询接口 (Stream 响应)

```typescript
/**
 * 查询日志列表
 * GET /api/observe-data/v1/api_server/log/query
 * 
 * ⚠️ 重要：该接口返回 Stream 响应，需要特殊处理
 * - 响应类型：text/event-stream 或 application/x-ndjson
 * - 每个 chunk 包含一条或多条 JSON 数据
 * - 需要等待全部数据接收完成后再渲染（或实现持续解析渲染）
 */

// 请求参数 (Query String)
interface LogQueryRequest {
  query: string;    // 查询语法，例如: {service.name="user-service", severity="error"}
  start: string;    // 起始时间，Unix 时间戳（秒）
  end: string;      // 结束时间，Unix 时间戳（秒）
  limit: string;    // 查询批次大小，例如: "100"
  offset: string;   // 游标/偏移量，例如: "0"
}

// 请求示例
GET /api/observe-data/v1/api_server/log/query?query={service.name="user-service"}&start=1701936000&end=1701939600&limit=100&offset=0

// Stream 响应格式（每个 chunk 是一个 JSON 对象）
// Chunk 1:
{"idx":0,"hasMore":true,"log":{"_time":"2025-12-08T10:30:45.123Z","_stream_id":"xxx","_msg":"Database connection failed","severity":"error","service.name":"user-service","service.namespace":"prod"}}
// Chunk 2:
{"idx":1,"hasMore":true,"log":{"_time":"2025-12-08T10:30:44.456Z","_stream_id":"yyy","_msg":"Request timeout","severity":"warn","service.name":"user-service"}}
// ... 更多 chunks
// 最后一个 chunk:
{"idx":99,"hasMore":false,"log":{...}}

// 单条响应结构
interface LogQueryStreamItem {
  idx: number;        // 当前日志索引
  hasMore: boolean;   // 是否还有更多数据
  log: {
    _time?: string;              // 时间戳
    _stream_id?: string;         // 流 ID
    _stream?: string;            // 流标识
    _msg?: string;               // 日志消息
    severity?: string;           // 日志级别
    'service.name'?: string;     // 服务名
    'service.namespace'?: string; // 命名空间
    'service.instance.id'?: string; // 实例 ID
    'eagleeye.version'?: string; // 版本号
    [key: string]: any;          // 其他动态字段
  };
}
```

### 3.2 Stream 请求处理方案

#### 方案 A：等待全部数据后渲染（推荐 Phase 2 使用）

```typescript
/**
 * 使用 fetch + ReadableStream 读取全部数据
 */
async function queryLogs(params: LogQueryRequest): Promise<LogEntry[]> {
  const url = new URL('/api/observe-data/v1/api_server/log/query', window.location.origin);
  Object.entries(params).forEach(([key, value]) => {
    url.searchParams.append(key, String(value));
  });

  const response = await fetch(url.toString());
  
  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }

  const reader = response.body?.getReader();
  if (!reader) throw new Error('No response body');

  const decoder = new TextDecoder();
  const logs: LogEntry[] = [];
  let buffer = '';

  while (true) {
    const { done, value } = await reader.read();
    
    if (done) break;
    
    buffer += decoder.decode(value, { stream: true });
    
    // 按行分割，处理完整的 JSON 对象
    const lines = buffer.split('\n');
    buffer = lines.pop() || ''; // 保留不完整的最后一行
    
    for (const line of lines) {
      if (line.trim()) {
        try {
          const item: LogQueryStreamItem = JSON.parse(line);
          if (item.log) {
            logs.push(transformLogEntry(item.log));
          }
        } catch (e) {
          console.warn('Failed to parse log line:', line);
        }
      }
    }
  }

  // 处理最后的 buffer
  if (buffer.trim()) {
    try {
      const item: LogQueryStreamItem = JSON.parse(buffer);
      if (item.log) {
        logs.push(transformLogEntry(item.log));
      }
    } catch (e) {
      console.warn('Failed to parse final buffer:', buffer);
    }
  }

  return logs;
}

// 转换日志条目格式
function transformLogEntry(log: any): LogEntry {
  return {
    _time: log._time,
    _stream_id: log._stream_id,
    _msg: log._msg,
    severity: log.severity,
    ...log,
  };
}
```

#### 方案 B：持续解析渲染（可选优化）

```typescript
/**
 * 持续解析 Stream 数据，边接收边渲染
 * 优点：用户可以更快看到数据
 * 缺点：实现复杂，需要处理渲染性能
 */
async function queryLogsWithStreaming(
  params: LogQueryRequest,
  onChunk: (logs: LogEntry[], hasMore: boolean) => void
): Promise<void> {
  const url = new URL('/api/observe-data/v1/api_server/log/query', window.location.origin);
  Object.entries(params).forEach(([key, value]) => {
    url.searchParams.append(key, String(value));
  });

  const response = await fetch(url.toString());
  const reader = response.body?.getReader();
  if (!reader) throw new Error('No response body');

  const decoder = new TextDecoder();
  let buffer = '';
  const batchSize = 20; // 每 20 条触发一次渲染
  let batch: LogEntry[] = [];
  let hasMore = true;

  while (true) {
    const { done, value } = await reader.read();
    
    if (done) break;
    
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split('\n');
    buffer = lines.pop() || '';
    
    for (const line of lines) {
      if (line.trim()) {
        try {
          const item: LogQueryStreamItem = JSON.parse(line);
          hasMore = item.hasMore;
          if (item.log) {
            batch.push(transformLogEntry(item.log));
            
            // 批量触发渲染
            if (batch.length >= batchSize) {
              onChunk([...batch], hasMore);
              batch = [];
            }
          }
        } catch (e) {
          // ignore parse error
        }
      }
    }
  }

  // 处理剩余数据
  if (batch.length > 0) {
    onChunk(batch, false);
  }
}

// 使用示例
const [logs, setLogs] = useState<LogEntry[]>([]);

queryLogsWithStreaming(params, (newLogs, hasMore) => {
  setLogs(prev => [...prev, ...newLogs]);
});
```

**持续解析的可行性分析**:
| 维度 | 评估 |
|------|------|
| 用户体验 | ✅ 更快看到数据，体验更流畅 |
| 实现复杂度 | ⚠️ 中等，需要处理状态累积和渲染优化 |
| 性能风险 | ⚠️ 频繁 setState 可能导致性能问题，需要批量处理 |
| 建议 | Phase 2 先用方案 A，后续可优化为方案 B |

---

## 4. 开发任务拆解

### Task 2.1: 实现顶部检索区组件 ✅
- [ ] 创建 SearchBar 组件
- [ ] 实现查询输入框（TextArea）
- [ ] 实现查询按钮和 loading 状态
- [ ] 实现快捷键支持 (Ctrl+Enter)
- [ ] Tail 按钮禁用状态

### Task 2.2: 实现日志列表基础版 ✅
- [ ] 创建 LogList 组件
- [ ] 使用 Ant Design Table 展示日志
- [ ] 实现基础列（时间、级别、消息、TraceID）
- [ ] 实现点击展开查看 JSON 详情
- [ ] 日志级别颜色标识

### Task 2.3: 实现数据查询 Hook ✅
- [ ] 创建 useLogQuery hook
- [ ] 实现查询参数拼接
- [ ] 实现接口调用逻辑
- [ ] 实现错误处理和提示

### Task 2.4: 创建服务层接口（Stream 处理）✅
- [ ] 创建 src/services/log.ts
- [ ] 实现 Stream 请求处理函数
- [ ] 实现 queryLogs 方法
- [ ] Mock 数据测试（接口未就绪时）

### Task 2.5: 集成到主组件 ✅
- [ ] 更新 src/pages/log/index.tsx
- [ ] 连接各子组件
- [ ] 测试端到端流程

---

## 5. Mock 数据（开发阶段使用）

**文件**: `src/pages/log/mock.ts` (临时文件，接口就绪后删除)

```typescript
import type { LogEntry } from './types';

export const mockLogs: LogEntry[] = [
  {
    timestamp: '2025-12-08T10:30:45.123Z',
    level: 'error',
    message: 'Database connection failed: timeout after 5s',
    traceId: 'abc123def456ghi789',
    spanId: 'span001',
    fields: {
      timestamp: '2025-12-08T10:30:45.123Z',
      level: 'error',
      message: 'Database connection failed: timeout after 5s',
      traceId: 'abc123def456ghi789',
      spanId: 'span001',
      service_name: 'user-service',
      service_instance_id: '10.0.1.23',
      thread: 'http-nio-8080-exec-5',
      logger: 'com.example.UserService',
    },
  },
  // ... 更多 mock 数据
];

export const mockLogQuery = (params: any): Promise<any> => {
  return new Promise((resolve) => {
    setTimeout(() => {
      resolve({
        success: true,
        data: {
          logs: mockLogs,
          hasMore: false,
        },
      });
    }, 500);
  });
};
```

**在 `src/services/log.ts` 中临时使用**:

```typescript
// 开发阶段使用 mock
import { mockLogQuery } from '@/pages/log/mock';

export function getLogList(params: LogQueryParams) {
  // TODO: 替换为真实接口
  return mockLogQuery(params);
  
  // 真实接口（待后端就绪）:
  // return request(`${LOG_API_PREFIX}/query`, {
  //   method: 'POST',
  //   data: params,
  // });
}
```

---

## 6. 验收标准

### 6.1 功能验收
- [ ] 查询输入框可正常输入多行文本
- [ ] 点击查询按钮触发查询，显示 loading 状态
- [ ] Ctrl/Cmd + Enter 快捷键触发查询
- [ ] Tail 按钮显示禁用状态，有 tooltip 提示
- [ ] 日志列表正常展示（时间、级别、消息、TraceID）
- [ ] 日志级别显示对应颜色 Tag
- [ ] 点击日志行弹出详情 Modal，显示完整 JSON
- [ ] 查询失败显示错误提示

### 6.2 交互体验
- [ ] 未选择服务名时提示错误
- [ ] 查询语句为空时提示警告
- [ ] 查询过程中按钮显示 loading 状态
- [ ] 列表滚动流畅，无明显卡顿

### 6.3 代码质量
- [ ] 所有组件有完整的 TypeScript 类型
- [ ] 遵循项目代码规范
- [ ] 错误处理完善
- [ ] 临时 mock 数据有明确注释

---

## 7. 注意事项

### 7.1 接口适配
- ⚠️ **接口未就绪前使用 mock 数据**
- ⚠️ **接口地址、参数、返回格式需与后端确认**
- ⚠️ **时间戳格式需统一（Unix 秒 or 毫秒）**

### 7.2 简化实现
- ✅ Phase 2 使用普通 Table，不实现虚拟滚动
- ✅ 字段显示硬编码，Phase 3 实现动态配置
- ✅ 不实现高亮、复制等功能，Phase 4 实现

### 7.3 性能考虑
- 单次查询限制 100 条
- 避免频繁触发查询
- 考虑添加防抖（debounce）

---

## 8. 相关文档

- [Phase 1: 基础架构](./phase1-基础架构.md)
- [Phase 3: 字段控制模块](./phase3-字段控制模块.md)
- [接口调试说明](./api-debug.md) (待创建)

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配

