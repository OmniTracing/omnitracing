# Phase 3: 字段控制模块 - 字段选择/排序/联动

## 任务概述

**目标**: 实现左侧字段控制面板，支持字段的显示/隐藏、排序、取值范围查询，并联动日志列表的显示。

**预估工时**: 2-3 天

**优先级**: P0（必须完成）

**依赖**: Phase 2 完成

---

## 1. 功能需求

### 1.1 字段控制面板布局

```
┌───────────────────────┐
│ 字段控制              │
├───────────────────────┤
│ [v] 已选字段 (3)     │ ← 可收起展开
│  ┌─────────────────┐  │
│  │ ⋮ timestamp  👁  │ ← 拖动排序 + 眼睛切换
│  │ ⋮ level      👁  │
│  │ ⋮ message    👁  │
│  └─────────────────┘  │
├───────────────────────┤
│ [>] 可选字段 (12)    │ ← 可收起展开
│  ┌─────────────────┐  │
│  │ traceId      👁  │ ← 点击眼睛添加到已选
│  │ spanId       👁  │
│  │ thread       👁  │
│  │ logger       👁  │
│  │ ...              │
│  └─────────────────┘  │
└───────────────────────┘
```

### 1.2 字段列表功能

**上方：已选字段列表**
1. 显示当前已选中展示的字段
2. 支持拖拽排序（react-sortable-hoc 或 dnd-kit）
3. 点击眼睛图标：移除该字段（移到下方可选列表）
4. 可收起/展开，默认展开

**下方：可选字段列表**
1. 显示剩余可选的字段
2. 点击眼睛图标：添加该字段到已选列表（添加到末尾）
3. 可收起/展开，默认展开

### 1.3 字段取值范围（Phase 3 可选，Phase 6 完善）

每个字段右侧显示 `[...]` 按钮，点击后：
1. 查询该字段的所有取值
2. 展开显示取值列表（下拉或侧边）
3. 点击某个值，自动生成 `field="value"` 条件并更新 query
4. ⚠️ **Phase 3 可先跳过，Phase 6 配合 Monaco Editor 实现**

### 1.4 字段配置缓存

**缓存策略**:
- **缓存键**: `log_field_config_${service_name}_${namespace}`
- **缓存内容**: 已选字段名称列表 + 顺序
- **缓存位置**: `localStorage`
- **缓存时机**: 字段配置变更时自动保存

**示例**:
```typescript
// localStorage key
log_field_config_user-service_prod

// value
{
  "selectedFields": ["timestamp", "level", "message", "traceId"],
  "updatedAt": 1701936000000
}
```

### 1.5 联动日志列表

字段配置变更后，日志列表：
1. 只展示已选字段
2. 按照已选字段的顺序显示列
3. 实时更新，无需重新查询

---

## 2. 技术设计

### 2.1 字段控制组件

**文件**: `src/pages/log/components/FieldControl/index.tsx`

```typescript
import React, { useState, useEffect } from 'react';
import { Collapse, Space, Checkbox } from 'antd';
import { EyeOutlined, EyeInvisibleOutlined, HolderOutlined } from '@ant-design/icons';
import { ReactSortable } from 'react-sortablejs';
import type { FieldConfig } from '../../types';
import styles from './index.module.less';

interface FieldControlProps {
  allFields: string[];           // 所有可用字段
  selectedFields: string[];      // 已选字段（有序）
  onChange: (fields: string[]) => void;
}

const FieldControl: React.FC<FieldControlProps> = ({
  allFields,
  selectedFields,
  onChange,
}) => {
  const [selected, setSelected] = useState<string[]>(selectedFields);
  const [collapsed, setCollapsed] = useState({
    selected: false,
    available: false,
  });

  // 未选中的字段
  const availableFields = allFields.filter(f => !selected.includes(f));

  // 添加字段到已选
  const addField = (field: string) => {
    const newSelected = [...selected, field];
    setSelected(newSelected);
    onChange(newSelected);
  };

  // 移除字段从已选
  const removeField = (field: string) => {
    const newSelected = selected.filter(f => f !== field);
    setSelected(newSelected);
    onChange(newSelected);
  };

  // 拖拽排序
  const handleSort = (newList: Array<{ id: string }>) => {
    const newSelected = newList.map(item => item.id);
    setSelected(newSelected);
    onChange(newSelected);
  };

  // 同步外部变更
  useEffect(() => {
    setSelected(selectedFields);
  }, [selectedFields]);

  return (
    <div className={styles.fieldControl}>
      <div className={styles.header}>字段控制</div>

      {/* 已选字段 */}
      <div className={styles.section}>
        <div
          className={styles.sectionTitle}
          onClick={() => setCollapsed(prev => ({ ...prev, selected: !prev.selected }))}
        >
          <span>{collapsed.selected ? '▶' : '▼'} 已选字段 ({selected.length})</span>
        </div>
        
        {!collapsed.selected && (
          <ReactSortable
            list={selected.map(f => ({ id: f }))}
            setList={handleSort}
            animation={150}
            handle=".drag-handle"
            className={styles.fieldList}
          >
            {selected.map((field) => (
              <div key={field} className={styles.fieldItem}>
                <HolderOutlined className={`${styles.dragIcon} drag-handle`} />
                <span className={styles.fieldName}>{field}</span>
                <EyeOutlined
                  className={styles.actionIcon}
                  onClick={() => removeField(field)}
                />
              </div>
            ))}
          </ReactSortable>
        )}
      </div>

      {/* 可选字段 */}
      <div className={styles.section}>
        <div
          className={styles.sectionTitle}
          onClick={() => setCollapsed(prev => ({ ...prev, available: !prev.available }))}
        >
          <span>{collapsed.available ? '▶' : '▼'} 可选字段 ({availableFields.length})</span>
        </div>
        
        {!collapsed.available && (
          <div className={styles.fieldList}>
            {availableFields.map((field) => (
              <div key={field} className={styles.fieldItem}>
                <span className={styles.fieldName}>{field}</span>
                <EyeInvisibleOutlined
                  className={styles.actionIcon}
                  onClick={() => addField(field)}
                />
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export default FieldControl;
```

**样式**: `src/pages/log/components/FieldControl/index.module.less`

```less
.fieldControl {
  width: 250px;
  background: #fafafa;
  border-radius: 4px;
  padding: 12px;
  overflow-y: auto;

  .header {
    font-size: 14px;
    font-weight: 600;
    margin-bottom: 12px;
  }

  .section {
    margin-bottom: 16px;

    .sectionTitle {
      font-size: 13px;
      font-weight: 500;
      padding: 8px 4px;
      cursor: pointer;
      user-select: none;

      &:hover {
        background: rgba(0, 0, 0, 0.04);
        border-radius: 4px;
      }
    }

    .fieldList {
      margin-top: 4px;
    }

    .fieldItem {
      display: flex;
      align-items: center;
      padding: 6px 8px;
      background: #fff;
      border: 1px solid #e8e8e8;
      border-radius: 4px;
      margin-bottom: 4px;
      cursor: pointer;
      transition: all 0.2s;

      &:hover {
        border-color: @primary-color;
        box-shadow: 0 2px 4px rgba(0, 0, 0, 0.08);
      }

      .dragIcon {
        color: #999;
        margin-right: 8px;
        cursor: move;
      }

      .fieldName {
        flex: 1;
        font-size: 13px;
        font-family: 'Monaco', monospace;
      }

      .actionIcon {
        color: @primary-color;
        font-size: 16px;
        cursor: pointer;

        &:hover {
          color: @primary-hover-color;
        }
      }
    }
  }
}
```

### 2.2 字段配置 Hook

**文件**: `src/pages/log/hooks/useFieldConfig.ts`

```typescript
import { useState, useEffect, useCallback } from 'react';
import { message } from 'antd';
import { getLogFields } from '@/services/log';

const DEFAULT_FIELDS = ['timestamp', 'level', 'message'];

/**
 * 获取缓存键
 */
const getCacheKey = (serviceName: string, namespace: string) => {
  return `log_field_config_${serviceName}_${namespace}`;
};

/**
 * 从缓存加载字段配置
 */
const loadFromCache = (serviceName: string, namespace: string): string[] | null => {
  try {
    const key = getCacheKey(serviceName, namespace);
    const cached = localStorage.getItem(key);
    if (cached) {
      const { selectedFields } = JSON.parse(cached);
      return selectedFields;
    }
  } catch (error) {
    console.warn('加载字段配置缓存失败:', error);
  }
  return null;
};

/**
 * 保存字段配置到缓存
 */
const saveToCache = (serviceName: string, namespace: string, fields: string[]) => {
  try {
    const key = getCacheKey(serviceName, namespace);
    const data = {
      selectedFields: fields,
      updatedAt: Date.now(),
    };
    localStorage.setItem(key, JSON.stringify(data));
  } catch (error) {
    console.warn('保存字段配置缓存失败:', error);
  }
};

/**
 * 字段配置管理 Hook
 */
export const useFieldConfig = (filter: any) => {
  const [allFields, setAllFields] = useState<string[]>([]);
  const [selectedFields, setSelectedFields] = useState<string[]>(DEFAULT_FIELDS);
  const [loading, setLoading] = useState(false);

  // 加载可用字段列表
  const loadFields = useCallback(async () => {
    if (!filter.service_name || !filter.namespace) {
      return;
    }

    setLoading(true);
    try {
      const res = await getLogFields({
        service_name: filter.service_name,
        namespace: filter.namespace,
        start: 0, // TODO: 使用实际时间范围
        end: 0,
      });

      if (res.success && res.data?.fields) {
        const fieldNames = res.data.fields.map(f => f.name);
        setAllFields(fieldNames);

        // 尝试从缓存加载
        const cached = loadFromCache(filter.service_name, filter.namespace);
        if (cached) {
          // 过滤掉不存在的字段
          const validCached = cached.filter(f => fieldNames.includes(f));
          if (validCached.length > 0) {
            setSelectedFields(validCached);
            return;
          }
        }

        // 缓存不存在或无效，使用默认字段
        const defaultSelected = DEFAULT_FIELDS.filter(f => fieldNames.includes(f));
        setSelectedFields(defaultSelected);
      }
    } catch (error) {
      console.error('加载字段列表失败:', error);
      message.error('加载字段列表失败');
    } finally {
      setLoading(false);
    }
  }, [filter.service_name, filter.namespace]);

  // 更新字段配置
  const updateSelectedFields = useCallback(
    (fields: string[]) => {
      setSelectedFields(fields);
      // 保存到缓存
      if (filter.service_name && filter.namespace) {
        saveToCache(filter.service_name, filter.namespace, fields);
      }
    },
    [filter.service_name, filter.namespace],
  );

  // 服务名或环境变更时重新加载
  useEffect(() => {
    loadFields();
  }, [loadFields]);

  return {
    allFields,
    selectedFields,
    updateSelectedFields,
    loading,
    reload: loadFields,
  };
};
```

### 2.3 更新日志列表组件

**文件**: `src/pages/log/components/LogList/index.tsx` (更新)

```typescript
// 动态生成列配置
const columns: ColumnsType<LogEntry> = selectedFields.map((field) => {
  // 特殊字段处理
  if (field === 'timestamp') {
    return {
      title: '时间',
      dataIndex: 'timestamp',
      key: 'timestamp',
      width: 180,
      render: (timestamp: string) => moment(timestamp).format('YYYY-MM-DD HH:mm:ss.SSS'),
    };
  }
  
  if (field === 'level') {
    return {
      title: '级别',
      dataIndex: 'level',
      key: 'level',
      width: 80,
      render: (level: string) => (
        <Tag color={LOG_LEVEL_COLORS[level?.toUpperCase()] || 'default'}>
          {level || 'INFO'}
        </Tag>
      ),
    };
  }

  // 通用字段
  return {
    title: field,
    dataIndex: field,
    key: field,
    ellipsis: true,
    render: (value: any) => {
      if (value == null) return '-';
      return String(value);
    },
  };
});
```

### 2.4 服务层接口

**文件**: `src/services/log.ts` (追加)

```typescript
/**
 * 查询日志字段列表
 */
export function getLogFields(params: {
  service_name: string;
  namespace: string;
  start: number;
  end: number;
}) {
  return request(`${LOG_API_PREFIX}/fields`, {
    method: 'GET',
    params,
  }).then((res) => {
    return {
      success: res.success || true,
      data: {
        fields: res.data?.fields || [],
      },
      err: res.err,
    };
  });
}

// TODO: 需要补充接口定义
// 问题：
// 1. 接口地址是什么？
// 2. 是否需要时间范围参数？
// 3. 返回字段的类型信息是什么？
```

---

## 3. 依赖安装

```bash
# 拖拽排序库
npm install react-sortablejs sortablejs
npm install --save-dev @types/sortablejs
```

或使用 `@dnd-kit`（更现代，但稍复杂）:

```bash
npm install @dnd-kit/core @dnd-kit/sortable @dnd-kit/utilities
```

**建议**: 使用 `react-sortablejs`，项目中可能已有依赖。

---

## 4. 开发任务拆解

### Task 3.1: 实现字段控制面板 UI ✅
- [ ] 创建 FieldControl 组件
- [ ] 实现已选/可选两个列表
- [ ] 实现收起/展开功能
- [ ] 实现眼睛图标添加/移除字段

### Task 3.2: 实现字段拖拽排序 ✅
- [ ] 安装 react-sortablejs
- [ ] 集成拖拽排序到已选列表
- [ ] 测试拖拽交互

### Task 3.3: 实现字段配置 Hook ✅
- [ ] 创建 useFieldConfig hook
- [ ] 实现从接口加载字段列表
- [ ] 实现缓存读取/保存逻辑
- [ ] 处理服务名/环境变更

### Task 3.4: 联动日志列表 ✅
- [ ] 更新 LogList 组件，支持动态列配置
- [ ] 实现字段顺序联动
- [ ] 测试联动效果

### Task 3.5: Mock 数据和测试 ✅
- [ ] 创建字段列表 mock 数据
- [ ] 测试字段选择和排序
- [ ] 测试缓存逻辑

---

## 5. 接口定义

### 5.1 字段列表查询接口

```typescript
/**
 * 查询日志可用字段列表
 * GET /api/observe-data/v1/api_server/log/field_names
 */

// 请求参数 (Query String)
interface FieldNamesRequest {
  query: string;    // 查询语法，例如: {service.name="user-service"}
  start: string;    // 起始时间，Unix 时间戳（秒）
  end: string;      // 结束时间，Unix 时间戳（秒）
}

// 请求示例
GET /api/observe-data/v1/api_server/log/field_names?query={service.name="user-service"}&start=1701936000&end=1701939600

// 响应格式
interface FieldNamesResponse {
  values?: {
    value: string;  // 字段名
    hits: number;   // 命中记录数统计
  }[];
}

// 响应示例
{
  "values": [
    { "value": "_time", "hits": 1234 },
    { "value": "_msg", "hits": 1234 },
    { "value": "severity", "hits": 1234 },
    { "value": "service.name", "hits": 1234 },
    { "value": "service.namespace", "hits": 1234 },
    { "value": "service.instance.id", "hits": 1000 },
    { "value": "trace_id", "hits": 800 },
    { "value": "span_id", "hits": 800 }
  ]
}
```

### 5.2 字段值枚举查询接口

```typescript
/**
 * 查询字段的所有取值（用于查询构造器）
 * GET /api/observe-data/v1/api_server/log/field_values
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

// 响应示例
{
  "values": [
    { "value": "error" },
    { "value": "warn" },
    { "value": "info" },
    { "value": "debug" }
  ]
}
```

---

## 6. Mock 数据

**文件**: `src/pages/log/mock.ts` (追加)

```typescript
export const mockFields = [
  { name: 'timestamp', type: 'string' },
  { name: 'level', type: 'string' },
  { name: 'message', type: 'string' },
  { name: 'traceId', type: 'string' },
  { name: 'spanId', type: 'string' },
  { name: 'service_name', type: 'string' },
  { name: 'service_instance_id', type: 'string' },
  { name: 'thread', type: 'string' },
  { name: 'logger', type: 'string' },
  { name: 'class', type: 'string' },
  { name: 'method', type: 'string' },
  { name: 'line', type: 'number' },
];

export const mockGetFields = (): Promise<any> => {
  return new Promise((resolve) => {
    setTimeout(() => {
      resolve({
        success: true,
        data: {
          fields: mockFields,
        },
      });
    }, 300);
  });
};
```

---

## 7. 验收标准

### 7.1 功能验收
- [ ] 左侧显示字段控制面板
- [ ] 已选/可选两个列表正常显示
- [ ] 支持收起/展开两个列表
- [ ] 点击眼睛图标可添加/移除字段
- [ ] 已选列表支持拖拽排序
- [ ] 字段配置保存到 localStorage
- [ ] 服务名/环境变更时自动加载对应缓存
- [ ] 日志列表根据字段配置动态显示列
- [ ] 列的顺序与已选字段顺序一致

### 7.2 交互体验
- [ ] 拖拽排序流畅，有动画效果
- [ ] 眼睛图标 hover 有视觉反馈
- [ ] 列表收起/展开动画自然
- [ ] 字段变更后列表立即更新

### 7.3 边界情况
- [ ] 所有字段都被移除时，列表显示空状态
- [ ] 缓存中的字段不存在时，回退到默认字段
- [ ] 字段列表加载失败时有错误提示

---

## 8. 注意事项

### 8.1 缓存策略
- ⚠️ **缓存键包含 service_name 和 namespace**
- ⚠️ **缓存字段需校验是否存在于最新字段列表**
- ⚠️ **考虑缓存过期策略（可选）**

### 8.2 性能优化
- 字段列表可能很长，考虑虚拟滚动（可选）
- 拖拽操作避免频繁触发保存

### 8.3 扩展性
- 预留字段取值范围功能的接口（Phase 6 实现）
- 预留字段搜索功能（可选）

---

## 9. 相关文档

- [Phase 2: 核心查询流程](./phase2-核心查询流程.md)
- [Phase 4: 增强日志列表](./phase4-增强日志列表.md)
- [字段缓存设计](./field-cache-design.md) (待创建)

---

**文档创建时间**: 2025-12-08  
**最后更新时间**: 2025-12-08  
**责任人**: 待分配

