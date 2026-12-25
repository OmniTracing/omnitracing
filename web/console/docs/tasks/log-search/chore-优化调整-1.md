# Chore: 优化调整

## 1 直方图默认关闭

**改动点**：`histogramVisible` 初始值改为 `false`

---

## 2 日志时间展示优化

### 2.1 时间格式化

- `_time` 是毫秒时间戳（字符串形式返回）
- 解析为数字后，格式化为 `YYYY-MM-DD HH:mm:ss.SSS`
- 作为每条日志的**固定前缀**展示（无中括号）

**展示效果**：
```
2025-12-09 14:45:37.087 error: connection timeout...
```

### 2.2 隐藏字段统一配置

新增常量，统一管理需要隐藏的字段：

```typescript
// src/pages/apm/log/constants.ts

/** 隐藏字段列表 - 不在可选字段列表和日志内容中展示 */
export const HIDDEN_FIELDS = ['idx', '_time'] as const;

// 后续如需隐藏更多字段，直接在此数组中添加
```

**应用位置**：
1. **可选字段列表**：过滤掉 `HIDDEN_FIELDS` 中的字段
2. **日志内容展示**：渲染时排除 `HIDDEN_FIELDS` 中的字段

---

## 开发任务

- [x] 修改 `histogramVisible` 初始值为 `false`
- [x] 新增 `HIDDEN_FIELDS` 常量配置
- [x] 日志列表渲染：添加时间前缀（格式化 `_time`）
- [x] 日志列表渲染：过滤 `HIDDEN_FIELDS` 字段
- [x] 可选字段列表：过滤 `HIDDEN_FIELDS` 字段

