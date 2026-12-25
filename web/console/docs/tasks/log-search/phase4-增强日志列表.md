# Phase 4: 增强日志列表 - 虚拟滚动和交互功能

## 任务概述

**目标**: 将日志列表升级为支持虚拟滚动、展开/收起、高亮、特殊字段操作等完整交互功能的版本。

**预估工时**: 3-4 天

**优先级**: P1（重要）

**依赖**: Phase 3 完成

---

## 1. 功能需求

### 1.0 滚动加载（从 Phase 2 延后）

**背景**: Phase 2 实现了基础的分页加载（通过"加载更多"按钮），Phase 4 需要升级为滚动到底部自动加载。

**实现要点**:
1. 滚动到列表底部时自动触发 `loadMore`
2. 通过 `limit=30, offset` 分批加载
3. 通过 `hasMore` 判断是否还有更多数据
4. 与虚拟滚动结合实现

**参考实现**:
- `src/pages/tracePage/List/index.tsx` - 监听 `.ant-table-body` scroll 事件
- `src/pages/explorer/Elasticsearch/index.tsx` - 使用 `onScrollCapture` 事件

### 1.1 虚拟滚动 + 动态高度

**挑战**:
- 日志条目支持展开/收起，高度不固定
- 需要高性能虚拟滚动方案

**技术方案（待调研）**:
- ✅ **方案 A**: `react-window` + `react-window-dynamic` (推荐，轻量)
- ✅ **方案 B**: `react-virtuoso` (支持动态高度开箱即用)
- ⚠️ **方案 C**: 自研虚拟滚动（成本高，不推荐）

**调研要点**:
1. 是否支持动态高度？
2. 是否支持展开动画？
3. 性能表现如何（10000+ 条）？
4. 与现有组件兼容性？

### 1.2 列表项展开/收起

**布局结构**:

```
┌───────────────────────────────────────────────────────┐
│ [▶] ERROR  10:30:45  traceId: abc123  message...    │ ← 收起状态
└───────────────────────────────────────────────────────┘

┌───────────────────────────────────────────────────────┐
│ [▼] ERROR  10:30:45  traceId: abc123  message...    │ ← 展开状态
├───────────────────────────────────────────────────────┤
│ timestamp:    2025-12-08 10:30:45.123               │
│ level:        ERROR                                  │
│ message:      Database connection failed...          │
│ traceId:      abc123def456  [复制] [跳转]            │
│ spanId:       span001       [复制]                   │
│ thread:       http-nio-8080-exec-5                   │
│ logger:       com.example.UserService                │
│ ...                                                  │
└───────────────────────────────────────────────────────┘
```

**交互细节**:
1. 点击箭头或整行切换展开/收起
2. 收起状态: 显示核心字段（按 Phase 3 配置）
3. 展开状态: 显示所有字段，每行一个字段
4. 支持多条同时展开

### 1.3 文字匹配高亮

**需求**:
1. 根据查询语句中的关键词高亮
2. 除 `timestamp`, `index` 等特定列外，其他列都高亮
3. 高亮样式: 黄色背景 `background: #ffeb3b;`

**技术实现**:
```typescript
// 提取查询关键词
const extractKeywords = (query: string): string[] => {
  // 简单实现: 提取引号中的内容
  const matches = query.match(/"([^"]+)"/g);
  if (matches) {
    return matches.map(m => m.replace(/"/g, ''));
  }
  return [];
};

// 高亮渲染
const highlightText = (text: string, keywords: string[]) => {
  if (!keywords.length) return text;
  
  let result = text;
  keywords.forEach(keyword => {
    const regex = new RegExp(`(${keyword})`, 'gi');
    result = result.replace(regex, '<mark>$1</mark>');
  });
  
  return <span dangerouslySetInnerHTML={{ __html: result }} />;
};
```

### 1.4 特殊字段操作

**支持的字段**:
- `traceId`: 
  - 复制按钮
  - 跳转按钮 → 打开 traceId 弹窗（Phase 7 实现）
- `spanId`: 
  - 复制按钮

**UI 设计**:
```
traceId:  abc123def456  [📋 复制] [🔗 跳转]
```

**实现**:
```typescript
const renderSpecialField = (field: string, value: string) => {
  if (field === 'traceId') {
    return (
      <Space>
        <span>{value}</span>
        <Button
          size='small'
          icon={<CopyOutlined />}
          onClick={() => copyToClipboard(value)}
        >
          复制
        </Button>
        <Button
          size='small'
          icon={<LinkOutlined />}
          onClick={() => openTraceDrawer(value)}
        >
          跳转
        </Button>
      </Space>
    );
  }
  
  if (field === 'spanId') {
    return (
      <Space>
        <span>{value}</span>
        <Button
          size='small'
          icon={<CopyOutlined />}
          onClick={() => copyToClipboard(value)}
        />
      </Space>
    );
  }
  
  return value;
};
```

### 1.5 列表项操作按钮

**右侧悬浮操作**:
1. 鼠标悬浮时显示"操作"按钮
2. 点击展开二级菜单:
   - 查看上下文 → 打开上下文抽屉（Phase 7 实现）
   - 复制全部（可选）

**UI 效果**:
```
┌────────────────────────────────────────────────┐
│ ERROR  10:30:45  message...         [操作 ▼]  │ ← hover 显示
└────────────────────────────────────────────────┘

点击后:
  ┌──────────────┐
  │ 查看上下文    │
  │ 复制全部      │
  └──────────────┘
```

---

## 2. 技术调研 - 虚拟滚动方案

### 2.1 方案对比（待调研完成后更新）

| 方案 | 动态高度 | 性能 | 学习成本 | 推荐度 |
|------|---------|------|----------|--------|
| react-window | ❌ (需扩展) | ⭐⭐⭐⭐⭐ | 低 | ⭐⭐⭐ |
| react-virtuoso | ✅ | ⭐⭐⭐⭐ | 低 | ⭐⭐⭐⭐⭐ |
| react-window + dynamic | ✅ | ⭐⭐⭐⭐ | 中 | ⭐⭐⭐⭐ |

**建议**: 优先调研 `react-virtuoso`

### 2.2 调研任务

**TODO**:
1. [ ] 安装 `react-virtuoso` 测试动态高度
2. [ ] 测试 10000+ 条数据性能
3. [ ] 测试展开/收起动画效果
4. [ ] 评估与现有组件集成难度
5. [ ] 确定最终方案并更新文档

**调研产出**:
- 技术选型报告（单独文档）
- Demo 代码
- 性能测试数据

---

## 3. 技术设计

### 3.1 日志列表项组件

**文件**: `src/pages/log/components/LogList/LogItem.tsx`

```typescript
import React, { useState } from 'react';
import { Tag, Button, Space, Dropdown } from 'antd';
import { RightOutlined, DownOutlined, MoreOutlined, CopyOutlined } from '@ant-design/icons';
import type { MenuProps } from 'antd';
import moment from 'moment';
import { LogEntry } from '../../types';
import { LOG_LEVEL_COLORS, SPECIAL_FIELDS } from '../../constants';
import { highlightText, copyToClipboard } from '../../utils';
import styles from './LogItem.module.less';

interface LogItemProps {
  log: LogEntry;
  selectedFields: string[];  // 收起时显示的字段
  keywords: string[];        // 高亮关键词
  onViewContext?: (log: LogEntry) => void;  // Phase 7 实现
  onViewTrace?: (traceId: string) => void;  // Phase 7 实现
}

const LogItem: React.FC<LogItemProps> = ({
  log,
  selectedFields,
  keywords,
  onViewContext,
  onViewTrace,
}) => {
  const [expanded, setExpanded] = useState(false);

  // 操作菜单
  const actionMenu: MenuProps['items'] = [
    {
      key: 'context',
      label: '查看上下文',
      onClick: () => onViewContext?.(log),
    },
    {
      key: 'copy',
      label: '复制全部',
      onClick: () => copyToClipboard(JSON.stringify(log.fields, null, 2)),
    },
  ];

  // 渲染字段值（带高亮和特殊操作）
  const renderFieldValue = (field: string, value: any) => {
    const strValue = String(value || '');

    // 特殊字段
    if (field === SPECIAL_FIELDS.TRACE_ID && value) {
      return (
        <Space size='small'>
          <span>{highlightText(strValue, keywords)}</span>
          <Button
            size='small'
            icon={<CopyOutlined />}
            onClick={(e) => {
              e.stopPropagation();
              copyToClipboard(strValue);
            }}
          >
            复制
          </Button>
          {onViewTrace && (
            <Button
              size='small'
              onClick={(e) => {
                e.stopPropagation();
                onViewTrace(strValue);
              }}
            >
              跳转
            </Button>
          )}
        </Space>
      );
    }

    if (field === SPECIAL_FIELDS.SPAN_ID && value) {
      return (
        <Space size='small'>
          <span>{highlightText(strValue, keywords)}</span>
          <Button
            size='small'
            icon={<CopyOutlined />}
            onClick={(e) => {
              e.stopPropagation();
              copyToClipboard(strValue);
            }}
          />
        </Space>
      );
    }

    // 排除时间和索引字段的高亮
    if ([SPECIAL_FIELDS.TIMESTAMP, 'index'].includes(field)) {
      return strValue;
    }

    // 普通字段带高亮
    return highlightText(strValue, keywords);
  };

  return (
    <div className={styles.logItem}>
      {/* 收起状态 */}
      <div className={styles.summary} onClick={() => setExpanded(!expanded)}>
        <div className={styles.left}>
          {/* 展开箭头 */}
          <span className={styles.arrow}>
            {expanded ? <DownOutlined /> : <RightOutlined />}
          </span>

          {/* 日志级别颜色条 */}
          <div
            className={styles.levelBar}
            style={{ background: LOG_LEVEL_COLORS[log.level?.toUpperCase()] }}
          />

          {/* 索引 */}
          {log.index != null && (
            <span className={styles.index}>{log.index}</span>
          )}

          {/* 核心字段 */}
          <div className={styles.fields}>
            {selectedFields.map((field) => {
              const value = log.fields[field];
              if (value == null) return null;

              return (
                <span key={field} className={styles.field}>
                  <span className={styles.fieldName}>{field}:</span>
                  <span className={styles.fieldValue}>
                    {renderFieldValue(field, value)}
                  </span>
                </span>
              );
            })}
          </div>
        </div>

        {/* 右侧操作 */}
        <Dropdown menu={{ items: actionMenu }} trigger={['click']}>
          <Button
            size='small'
            icon={<MoreOutlined />}
            className={styles.actionBtn}
            onClick={(e) => e.stopPropagation()}
          >
            操作
          </Button>
        </Dropdown>
      </div>

      {/* 展开状态 */}
      {expanded && (
        <div className={styles.details}>
          {Object.entries(log.fields).map(([key, value]) => (
            <div key={key} className={styles.detailRow}>
              <div className={styles.detailLabel}>{key}:</div>
              <div className={styles.detailValue}>
                {renderFieldValue(key, value)}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default LogItem;
```

### 3.2 虚拟滚动列表（使用 react-virtuoso）

**文件**: `src/pages/log/components/LogList/index.tsx` (重构)

```typescript
import React, { useRef } from 'react';
import { Virtuoso } from 'react-virtuoso';
import { Empty, Spin } from 'antd';
import LogItem from './LogItem';
import type { LogEntry } from '../../types';
import { extractKeywords } from '../../utils';
import styles from './index.module.less';

interface LogListProps {
  logs: LogEntry[];
  selectedFields: string[];
  query: string;
  loading?: boolean;
  onViewContext?: (log: LogEntry) => void;
  onViewTrace?: (traceId: string) => void;
}

const LogList: React.FC<LogListProps> = ({
  logs,
  selectedFields,
  query,
  loading = false,
  onViewContext,
  onViewTrace,
}) => {
  const virtuosoRef = useRef<any>(null);
  const keywords = extractKeywords(query);

  if (loading) {
    return (
      <div className={styles.loading}>
        <Spin size='large' tip='加载中...' />
      </div>
    );
  }

  if (!logs.length) {
    return (
      <div className={styles.empty}>
        <Empty description='暂无日志数据' />
      </div>
    );
  }

  return (
    <div className={styles.logList}>
      <Virtuoso
        ref={virtuosoRef}
        data={logs}
        itemContent={(index, log) => (
          <LogItem
            log={log}
            selectedFields={selectedFields}
            keywords={keywords}
            onViewContext={onViewContext}
            onViewTrace={onViewTrace}
          />
        )}
        className={styles.virtuosoContainer}
      />
    </div>
  );
};

export default LogList;
```

### 3.3 工具函数

**文件**: `src/pages/log/utils.ts` (新建)

```typescript
import { message } from 'antd';

/**
 * 提取查询关键词用于高亮
 */
export const extractKeywords = (query: string): string[] => {
  if (!query) return [];
  
  // 简单实现: 提取双引号中的内容
  const matches = query.match(/"([^"]+)"/g);
  if (matches) {
    return matches.map(m => m.replace(/"/g, '').trim()).filter(Boolean);
  }
  
  return [];
};

/**
 * 高亮文本
 */
export const highlightText = (text: string, keywords: string[]): React.ReactNode => {
  if (!keywords.length || !text) return text;

  let result = text;
  keywords.forEach(keyword => {
    const regex = new RegExp(`(${escapeRegex(keyword)})`, 'gi');
    result = result.replace(regex, '<mark class="log-highlight">$1</mark>');
  });

  return <span dangerouslySetInnerHTML={{ __html: result }} />;
};

/**
 * 转义正则特殊字符
 */
const escapeRegex = (str: string): string => {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
};

/**
 * 复制到剪贴板
 */
export const copyToClipboard = (text: string) => {
  if (navigator.clipboard) {
    navigator.clipboard.writeText(text).then(() => {
      message.success('复制成功');
    }).catch(() => {
      message.error('复制失败');
    });
  } else {
    // 降级方案
    const textarea = document.createElement('textarea');
    textarea.value = text;
    document.body.appendChild(textarea);
    textarea.select();
    try {
      document.execCommand('copy');
      message.success('复制成功');
    } catch (err) {
      message.error('复制失败');
    }
    document.body.removeChild(textarea);
  }
};
```

---

## 4. 依赖安装

```bash
# 虚拟滚动库（推荐 react-virtuoso）
npm install react-virtuoso

# 或者 react-window（如果调研后选择此方案）
# npm install react-window
# npm install --save-dev @types/react-window
```

---

## 5. 开发任务拆解

### Task 4.1: 虚拟滚动技术调研 ✅
- [ ] 调研 react-virtuoso
- [ ] 调研 react-window + dynamic
- [ ] 性能测试和对比
- [ ] 确定最终方案并输出文档

### Task 4.2: 实现日志列表项组件 ✅
- [ ] 创建 LogItem 组件
- [ ] 实现展开/收起交互
- [ ] 实现字段渲染逻辑

### Task 4.3: 实现虚拟滚动列表 ✅
- [ ] 集成虚拟滚动库
- [ ] 适配 LogItem 组件
- [ ] 测试大数据量性能

### Task 4.4: 实现文字高亮 ✅
- [ ] 实现 extractKeywords 函数
- [ ] 实现 highlightText 函数
- [ ] 添加高亮样式
- [ ] 测试各种查询语句

### Task 4.5: 实现特殊字段操作 ✅
- [ ] 实现复制功能
- [ ] 实现 traceId 跳转（UI，Phase 7 实现逻辑）
- [ ] 实现操作菜单

### Task 4.6: 样式和动画 ✅
- [ ] 完善列表项样式
- [ ] 添加展开/收起动画
- [ ] hover 效果优化

---

## 6. 样式文件

**文件**: `src/pages/log/components/LogList/LogItem.module.less`

```less
.logItem {
  margin-bottom: 8px;
  border: 1px solid #e8e8e8;
  border-radius: 4px;
  background: #fff;
  transition: all 0.2s;

  &:hover {
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  }

  .summary {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 8px 12px;
    cursor: pointer;
    user-select: none;

    .left {
      display: flex;
      align-items: center;
      flex: 1;
      gap: 8px;
      overflow: hidden;
    }

    .arrow {
      color: #999;
      font-size: 12px;
    }

    .levelBar {
      width: 4px;
      height: 24px;
      border-radius: 2px;
    }

    .index {
      font-size: 12px;
      color: #999;
      min-width: 40px;
      text-align: right;
    }

    .fields {
      display: flex;
      gap: 16px;
      flex: 1;
      overflow: hidden;
    }

    .field {
      display: flex;
      gap: 4px;

      .fieldName {
        font-weight: 500;
        color: #666;
      }

      .fieldValue {
        color: #333;

        :global(.log-highlight) {
          background: #ffeb3b;
          padding: 0 2px;
          border-radius: 2px;
        }
      }
    }

    .actionBtn {
      opacity: 0;
      transition: opacity 0.2s;
    }

    &:hover .actionBtn {
      opacity: 1;
    }
  }

  .details {
    border-top: 1px solid #f0f0f0;
    padding: 12px;
    background: #fafafa;

    .detailRow {
      display: flex;
      margin-bottom: 8px;
      font-size: 13px;

      &:last-child {
        margin-bottom: 0;
      }

      .detailLabel {
        min-width: 150px;
        font-weight: 500;
        color: #666;
        word-break: keep-all;
      }

      .detailValue {
        flex: 1;
        color: #333;
        word-break: break-all;

        :global(.log-highlight) {
          background: #ffeb3b;
          padding: 0 2px;
          border-radius: 2px;
        }
      }
    }
  }
}
```

---

## 7. 验收标准

### 7.1 功能验收
- [ ] 虚拟滚动正常工作，支持 10000+ 条
- [ ] 展开/收起交互流畅
- [ ] 支持多条同时展开
- [ ] 文字高亮正常显示
- [ ] 复制功能正常
- [ ] traceId/spanId 特殊操作正常
- [ ] 操作菜单正常显示

### 7.2 性能验收
- [ ] 10000 条数据滚动流畅，无卡顿
- [ ] 展开/收起动画流畅
- [ ] 内存占用合理

### 7.3 交互体验
- [ ] hover 效果自然
- [ ] 点击区域合理（避免误触）
- [ ] 操作按钮位置合理

---

## 8. 注意事项

### 8.1 虚拟滚动注意事项
- ⚠️ **动态高度**: 确保虚拟滚动库支持动态高度
- ⚠️ **滚动位置保持**: 展开/收起后保持滚动位置
- ⚠️ **性能监控**: 关注大数据量下的性能

### 8.2 高亮功能
- ⚠️ **XSS 防护**: 使用 `dangerouslySetInnerHTML` 时需转义
- ⚠️ **正则性能**: 关键词过多时考虑性能

### 8.3 特殊字段扩展
- 预留扩展点，后续可能支持更多特殊字段

---

## 9. 相关文档

- [Phase 3: 字段控制模块](./phase3-字段控制模块.md)
- [Phase 5: 数据直方图](./phase5-数据直方图.md)
- [虚拟滚动调研报告](./virtual-scroll-research.md) (待创建)

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配

