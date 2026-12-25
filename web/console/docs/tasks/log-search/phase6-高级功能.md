# Phase 6: 高级功能 - Monaco Editor 和 Tail 实时日志

## 任务概述

**目标**: 实现高级查询和实时日志功能，包括 Monaco Editor 集成、Grafana Loki 语法支持、字段联想、Tail 实时日志。

**预估工时**: 3-4 天

**优先级**: P2（增强功能）

**依赖**: Phase 2 完成

---

## 1. 功能需求

### 1.1 Monaco Editor 集成

**替换现有的 TextArea 为 Monaco Editor**:

```
┌──────────────────────────────────────────────────────┐
│ 查询条件:                                            │
│ ┌──────────────────────────────────────────────────┐ │
│ │ {level="error", service_name="user-service"}    │ │ ← Monaco Editor
│ │                                                  │ │
│ │                                                  │ │
│ └──────────────────────────────────────────────────┘ │
│ [查询] [Tail]                                        │
└──────────────────────────────────────────────────────┘
```

**功能点**:
1. **语法高亮**: 支持 Grafana Loki LogQL 语法
2. **代码补全**: 
   - 字段名联想
   - 字段值联想
   - 运算符补全
3. **语法校验**: 实时检查语法错误
4. **快捷键**: 
   - Ctrl/Cmd + Enter: 执行查询
   - Ctrl/Cmd + Space: 触发补全

### 1.2 字段联想

**字段名联想**:
- 用户输入 `{` 时，自动提示所有可用字段
- 用户输入部分字段名时，过滤匹配的字段

**字段值联想**:
- 用户输入 `field=` 时，查询该字段的所有取值
- 展示取值列表供选择
- 支持模糊搜索

**接口**:
```typescript
// 查询字段的所有取值
GET /api/v1/log/field-values?service_name=xxx&namespace=xxx&field=level&start=xxx&end=xxx

// 返回示例
{
  "success": true,
  "data": {
    "values": ["error", "warn", "info", "debug"]
  }
}
```

### 1.3 Tail 实时日志

**功能描述**:
- 点击"Tail"按钮后，实时接收最新日志
- 日志自动追加到列表顶部（或底部）
- 显示"停止"按钮，点击停止接收
- 支持暂停/恢复

**技术方案（待调研）**:
- ✅ **方案 A**: WebSocket (推荐，双向通信)
- ✅ **方案 B**: Server-Sent Events (SSE, 单向推送)
- ⚠️ **方案 C**: 轮询 (fallback 方案)

**UI 交互**:
```
正常状态:  [查询] [Tail]
Tail 中:   [查询] [停止 Tail]  "正在实时接收日志..."
```

### 1.4 字段取值范围查询（补充 Phase 3）

在字段控制面板中，每个字段右侧显示 `[...]` 按钮：

```
┌───────────────────────┐
│ timestamp  👁  [...]  │ ← 点击展开取值
│ level      👁  [v]    │ ← 展开后
│   ├─ error     (+)   │
│   ├─ warn      (+)   │
│   ├─ info      (+)   │
│   └─ debug     (+)   │
└───────────────────────┘
```

**交互**:
1. 点击 `[...]` 查询字段取值
2. 展开显示取值列表
3. 点击某个值旁的 `(+)` 按钮
4. 自动在 Monaco Editor 中添加条件: `field="value"`

---

## 2. 技术调研

### 2.1 Monaco Editor 集成方案

**调研内容**:
1. 项目中是否已有 Monaco Editor？
   - 查找 `monaco-editor` 依赖
   - 查找现有使用案例
2. 如何自定义 Loki LogQL 语言支持？
   - 语法高亮规则
   - 代码补全 provider
3. 性能考虑
   - 编辑器懒加载
   - Web Worker 配置

**参考资源**:
- [Monaco Editor 官方文档](https://microsoft.github.io/monaco-editor/)
- [自定义语言支持](https://microsoft.github.io/monaco-editor/monarch.html)

### 2.2 Tail 实时日志方案

**调研内容**:
1. 后端支持哪种实时推送方式？
   - WebSocket？
   - SSE？
   - 轮询？
2. 数据格式和协议
3. 断线重连策略
4. 流量控制（避免推送过快）

**TODO**:
- [ ] 确认后端实时推送方案
- [ ] 确认接口地址和协议
- [ ] 编写 Demo 验证连接

---

## 3. 技术设计

### 3.1 Monaco Editor 组件

**文件**: `src/pages/log/components/SearchBar/MonacoEditor.tsx`

```typescript
import React, { useRef, useEffect } from 'react';
import * as monaco from 'monaco-editor';
import styles from './MonacoEditor.module.less';

interface MonacoEditorProps {
  value: string;
  onChange: (value: string) => void;
  onExecute: () => void;
  fieldSuggestions?: string[];     // 字段名联想
  onFieldValueRequest?: (field: string) => Promise<string[]>; // 字段值查询
}

const MonacoEditor: React.FC<MonacoEditorProps> = ({
  value,
  onChange,
  onExecute,
  fieldSuggestions = [],
  onFieldValueRequest,
}) => {
  const editorRef = useRef<monaco.editor.IStandaloneCodeEditor | null>(null);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!containerRef.current) return;

    // 注册 LogQL 语言（简化版）
    monaco.languages.register({ id: 'logql' });

    // 配置语法高亮
    monaco.languages.setMonarchTokensProvider('logql', {
      tokenizer: {
        root: [
          [/"[^"]*"/, 'string'],
          [/[{}()\[\]]/, '@brackets'],
          [/[=!<>]+/, 'operator'],
          [/[a-zA-Z_][\w]*/, 'identifier'],
        ],
      },
    });

    // 配置代码补全
    monaco.languages.registerCompletionItemProvider('logql', {
      provideCompletionItems: async (model, position) => {
        const textUntilPosition = model.getValueInRange({
          startLineNumber: position.lineNumber,
          startColumn: 1,
          endLineNumber: position.lineNumber,
          endColumn: position.column,
        });

        const suggestions: monaco.languages.CompletionItem[] = [];

        // 字段名补全
        if (textUntilPosition.endsWith('{') || textUntilPosition.includes(',')) {
          fieldSuggestions.forEach((field) => {
            suggestions.push({
              label: field,
              kind: monaco.languages.CompletionItemKind.Field,
              insertText: field,
              range: {
                startLineNumber: position.lineNumber,
                startColumn: position.column,
                endLineNumber: position.lineNumber,
                endColumn: position.column,
              },
            });
          });
        }

        // 字段值补全（需异步查询）
        // TODO: 实现字段值查询逻辑

        return { suggestions };
      },
    });

    // 创建编辑器
    const editor = monaco.editor.create(containerRef.current, {
      value,
      language: 'logql',
      theme: 'vs',
      minimap: { enabled: false },
      lineNumbers: 'off',
      scrollBeyondLastLine: false,
      wordWrap: 'on',
      fontSize: 13,
      fontFamily: 'Monaco, Menlo, monospace',
    });

    editorRef.current = editor;

    // 监听内容变化
    editor.onDidChangeModelContent(() => {
      onChange(editor.getValue());
    });

    // 监听快捷键
    editor.addCommand(monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter, () => {
      onExecute();
    });

    return () => {
      editor.dispose();
    };
  }, []);

  // 同步外部值变化
  useEffect(() => {
    if (editorRef.current && editorRef.current.getValue() !== value) {
      editorRef.current.setValue(value);
    }
  }, [value]);

  return <div ref={containerRef} className={styles.monacoContainer} />;
};

export default MonacoEditor;
```

**样式**: `src/pages/log/components/SearchBar/MonacoEditor.module.less`

```less
.monacoContainer {
  height: 120px;
  border: 1px solid #d9d9d9;
  border-radius: 4px;

  &:hover {
    border-color: @primary-color;
  }

  &:focus-within {
    border-color: @primary-color;
    box-shadow: 0 0 0 2px rgba(5, 145, 255, 0.1);
  }
}
```

### 3.2 Tail 实时日志 Hook

**文件**: `src/pages/log/hooks/useTailLogs.ts`

```typescript
import { useState, useEffect, useRef, useCallback } from 'react';
import { message } from 'antd';
import type { LogEntry } from '../types';

interface TailOptions {
  service_name: string;
  namespace: string;
  query: string;
  onLog: (log: LogEntry) => void;
}

/**
 * Tail 实时日志 Hook
 * TODO: 需根据后端方案调整实现
 */
export const useTailLogs = () => {
  const [tailing, setTailing] = useState(false);
  const wsRef = useRef<WebSocket | null>(null);

  // 开始 Tail
  const startTail = useCallback((options: TailOptions) => {
    if (tailing) return;

    // TODO: 替换为实际 WebSocket 地址
    const wsUrl = `ws://localhost:8080/api/v1/log/tail?service_name=${options.service_name}&namespace=${options.namespace}&query=${encodeURIComponent(options.query)}`;

    try {
      const ws = new WebSocket(wsUrl);

      ws.onopen = () => {
        setTailing(true);
        message.success('开始实时接收日志');
      };

      ws.onmessage = (event) => {
        try {
          const log: LogEntry = JSON.parse(event.data);
          options.onLog(log);
        } catch (error) {
          console.error('解析日志失败:', error);
        }
      };

      ws.onerror = (error) => {
        console.error('WebSocket 错误:', error);
        message.error('实时日志连接失败');
        stopTail();
      };

      ws.onclose = () => {
        setTailing(false);
        message.info('实时日志已停止');
      };

      wsRef.current = ws;
    } catch (error) {
      console.error('启动 Tail 失败:', error);
      message.error('启动实时日志失败');
    }
  }, [tailing]);

  // 停止 Tail
  const stopTail = useCallback(() => {
    if (wsRef.current) {
      wsRef.current.close();
      wsRef.current = null;
      setTailing(false);
    }
  }, []);

  // 组件卸载时清理
  useEffect(() => {
    return () => {
      stopTail();
    };
  }, [stopTail]);

  return { tailing, startTail, stopTail };
};
```

### 3.3 字段值查询

**接口**: `src/services/log.ts` (追加)

```typescript
/**
 * 查询字段的所有取值
 */
export function getFieldValues(params: {
  service_name: string;
  namespace: string;
  field: string;
  start: number;
  end: number;
  query?: string; // 可选，在当前查询条件下查询
}) {
  return request(`${LOG_API_PREFIX}/field-values`, {
    method: 'GET',
    params,
  }).then((res) => {
    return {
      success: res.success || true,
      data: {
        values: res.data?.values || [],
      },
      err: res.err,
    };
  });
}

// TODO: 需要补充接口定义
```

---

## 4. 依赖安装

```bash
# Monaco Editor
npm install monaco-editor
npm install --save-dev monaco-editor-webpack-plugin

# 或使用 @monaco-editor/react（更简单）
npm install @monaco-editor/react
```

**Vite 配置**（如果使用 monaco-editor）:

```typescript
// vite.config.ts
import monacoEditorPlugin from 'vite-plugin-monaco-editor';

export default defineConfig({
  plugins: [
    // ...
    monacoEditorPlugin({
      languages: ['json'], // 按需加载
    }),
  ],
});
```

---

## 5. 开发任务拆解

### Task 6.1: Monaco Editor 技术调研 ✅
- [ ] 查找项目中现有 Monaco Editor 使用
- [ ] 调研 Loki LogQL 语法规则
- [ ] 编写 Demo 验证集成方案
- [ ] 输出调研文档

### Task 6.2: 集成 Monaco Editor ✅
- [ ] 安装依赖和配置 Vite
- [ ] 创建 MonacoEditor 组件
- [ ] 配置 LogQL 语法高亮
- [ ] 替换 SearchBar 中的 TextArea

### Task 6.3: 实现字段联想 ✅
- [ ] 实现字段名补全
- [ ] 实现字段值查询接口
- [ ] 实现字段值补全
- [ ] 测试补全交互

### Task 6.4: Tail 实时日志技术调研 ✅
- [ ] 确认后端推送方案
- [ ] 编写 WebSocket Demo
- [ ] 测试连接和断线重连
- [ ] 输出调研文档

### Task 6.5: 实现 Tail 功能 ✅
- [ ] 创建 useTailLogs hook
- [ ] 实现 WebSocket 连接逻辑
- [ ] 实现日志追加到列表
- [ ] 实现停止/暂停功能
- [ ] 测试 Tail 交互

### Task 6.6: 字段取值范围 UI ✅
- [ ] 在 FieldControl 中添加 `[...]` 按钮
- [ ] 实现取值列表展开/收起
- [ ] 实现点击取值添加到查询
- [ ] 测试联动效果

---

## 6. 接口定义

### 6.1 字段值查询接口

```typescript
/**
 * 查询字段的所有取值（用于 Monaco Editor 联想）
 * GET /api/observe-data/v1/api_server/log/field_values
 * 
 * 注意：此接口与 Phase 3 的字段值接口相同
 */

// 请求参数 (Query String)
interface FieldValuesRequest {
  query: string;    // 查询语法
  start: string;    // 起始时间
  end: string;      // 结束时间
  field: string;    // 查询目标字段
  limit: string;    // 返回数量限制
}

// 请求示例
GET /api/observe-data/v1/api_server/log/field_values?query={service.name="user-service"}&start=1701936000&end=1701939600&field=severity&limit=100

// 响应格式
interface FieldValuesResponse {
  values?: {
    value: string;  // 字段值
  }[];
}
```

### 6.2 Tail 实时日志接口 (Stream 响应)

```typescript
/**
 * Tail 实时日志
 * GET /api/observe-data/v1/api_server/log/tail
 * 
 * ⚠️ 重要：该接口返回持续的 Stream 响应
 * - 响应类型：text/event-stream 或 application/x-ndjson
 * - 服务端会持续推送新日志，每个 chunk 是一条或多条 JSON
 * - 客户端需要保持连接，持续解析并追加到日志列表
 * - 需要支持用户手动停止（关闭连接）
 */

// 请求参数 (Query String)
interface TailRequest {
  query: string;    // 查询语法，例如: {service.name="user-service"}
  start: string;    // 起始时间（通常是当前时间）
  end: string;      // 结束时间（通常是未来时间或特殊标记）
}

// 请求示例
GET /api/observe-data/v1/api_server/log/tail?query={service.name="user-service"}&start=1701936000&end=1701939600

// Stream 响应格式（持续推送）
// Chunk 1:
{"idx":0,"hasMore":true,"log":{"_time":"2025-12-08T10:30:45.123Z","_msg":"New log entry","severity":"info",...}}
// Chunk 2 (几秒后):
{"idx":1,"hasMore":true,"log":{"_time":"2025-12-08T10:30:47.456Z","_msg":"Another log entry","severity":"debug",...}}
// ... 持续推送

// 单条响应结构（与 Query 接口相同）
interface TailStreamItem {
  idx?: number;
  hasMore?: boolean;
  log?: {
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

### 6.3 Tail 实时日志实现方案

```typescript
/**
 * Tail 实时日志 - 使用 fetch + ReadableStream
 * 
 * 特点：
 * - 持续接收服务端推送的日志
 * - 每收到一条日志立即追加到列表
 * - 支持用户手动停止
 * - 需要处理连接断开和重连
 */

interface TailOptions {
  query: string;
  start: string;
  end: string;
  onLog: (log: LogEntry) => void;
  onError: (error: Error) => void;
  onComplete: () => void;
}

class TailLogStream {
  private abortController: AbortController | null = null;
  private isRunning = false;

  async start(options: TailOptions): Promise<void> {
    if (this.isRunning) return;
    
    this.isRunning = true;
    this.abortController = new AbortController();

    const url = new URL('/api/observe-data/v1/api_server/log/tail', window.location.origin);
    url.searchParams.append('query', options.query);
    url.searchParams.append('start', options.start);
    url.searchParams.append('end', options.end);

    try {
      const response = await fetch(url.toString(), {
        signal: this.abortController.signal,
      });

      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }

      const reader = response.body?.getReader();
      if (!reader) throw new Error('No response body');

      const decoder = new TextDecoder();
      let buffer = '';

      while (this.isRunning) {
        const { done, value } = await reader.read();
        
        if (done) {
          options.onComplete();
          break;
        }
        
        buffer += decoder.decode(value, { stream: true });
        const lines = buffer.split('\n');
        buffer = lines.pop() || '';
        
        for (const line of lines) {
          if (line.trim()) {
            try {
              const item: TailStreamItem = JSON.parse(line);
              if (item.log) {
                options.onLog(transformLogEntry(item.log));
              }
            } catch (e) {
              // 忽略解析错误
            }
          }
        }
      }
    } catch (error) {
      if (error.name !== 'AbortError') {
        options.onError(error);
      }
    } finally {
      this.isRunning = false;
    }
  }

  stop(): void {
    this.isRunning = false;
    this.abortController?.abort();
    this.abortController = null;
  }
}

// 使用示例
const tailStream = new TailLogStream();

// 开始 Tail
tailStream.start({
  query: '{service.name="user-service"}',
  start: String(Math.floor(Date.now() / 1000)),
  end: String(Math.floor(Date.now() / 1000) + 3600), // 1小时后
  onLog: (log) => {
    setLogs(prev => [log, ...prev]); // 追加到列表顶部
  },
  onError: (error) => {
    message.error('实时日志连接失败');
    console.error(error);
  },
  onComplete: () => {
    message.info('实时日志已结束');
  },
});

// 停止 Tail
tailStream.stop();
```

### 6.4 Tail vs Query 的区别

| 特性 | Query 日志查询 | Tail 实时日志 |
|------|---------------|--------------|
| 请求方式 | 一次性请求 | 持续连接 |
| 数据流向 | 服务端返回全部数据后结束 | 服务端持续推送新数据 |
| 解析时机 | 可等待全部数据后解析 | 必须实时解析每个 chunk |
| 渲染策略 | 一次性渲染或批量渲染 | 逐条追加渲染 |
| 连接管理 | 自动结束 | 需要手动停止 |
| 错误处理 | 标准 HTTP 错误 | 需要处理连接断开 |

---

## 7. 验收标准

### 7.1 Monaco Editor
- [ ] 成功替换 TextArea
- [ ] LogQL 语法高亮正常
- [ ] 字段名补全正常
- [ ] 字段值补全正常
- [ ] Ctrl+Enter 快捷键正常

### 7.2 Tail 功能
- [ ] 点击 Tail 按钮开始接收
- [ ] 日志实时追加到列表
- [ ] 点击停止按钮停止接收
- [ ] 断线自动重连（可选）

### 7.3 字段取值
- [ ] 点击 `[...]` 查询取值
- [ ] 取值列表正常显示
- [ ] 点击取值添加到查询

---

## 8. 注意事项

### 8.1 Monaco Editor
- ⚠️ **打包体积**: Monaco Editor 较大，考虑按需加载
- ⚠️ **语法规则**: Loki LogQL 语法规则需详细调研
- ⚠️ **性能**: 大文件编辑时的性能

### 8.2 Tail 功能
- ⚠️ **流量控制**: 避免推送过快导致页面卡顿
- ⚠️ **内存管理**: 日志数量过多时需清理旧数据
- ⚠️ **断线重连**: 实现合理的重连策略

### 8.3 字段值查询
- ⚠️ **性能**: 字段值可能很多，考虑分页或搜索
- ⚠️ **缓存**: 考虑缓存查询结果

---

## 9. 相关文档

- [Phase 2: 核心查询流程](./phase2-核心查询流程.md)
- [Phase 3: 字段控制模块](./phase3-字段控制模块.md)
- [Monaco Editor 集成指南](./monaco-editor-integration.md) (待创建)
- [Tail 实时日志方案](./tail-logs-solution.md) (待创建)

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配

