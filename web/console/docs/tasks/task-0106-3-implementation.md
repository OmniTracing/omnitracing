# 直方图查询携带检索条件 - 实施记录

## 任务背景
直方图查询没有携带用户输入的检索条件，导致直方图展示的数据与日志列表不一致。

## 解决方案
采用方案2：提取通用的查询构建函数，实现 DRY 原则，提升代码可维护性。

---

## 代码修改清单

### 1. 新增通用查询构建函数
**文件**: `src/pages/log/utils.ts`

**新增函数**: `buildLogQuery(filter: LogFilter, query: string): string`

**功能**:
- 合并 `filter` 中的 `service.name` 和 `service.namespace`
- 拼接用户输入的 `query` 条件
- 返回完整的查询语句字符串

**示例**:
```typescript
buildLogQuery(
  { service_name: 'app', namespace: 'prod' }, 
  '_msg: "error"'
)
// 返回: 'service.name: "app" service.namespace: "prod" _msg: "error"'
```

---

### 2. 重构 useLogQuery Hook
**文件**: `src/pages/log/hooks/useLogQuery.ts`

**修改内容**:
- 引入 `buildLogQuery` 函数
- 简化 `buildParams` 方法中的查询语句构建逻辑
- 删除原有的重复代码（23行代码减少到1行）

**修改前**:
```typescript
const conditions: string[] = [];
if (filter.service_name) {
  conditions.push(`service.name: "${filter.service_name}"`);
}
if (filter.namespace) {
  conditions.push(`service.namespace: "${filter.namespace}"`);
}
let fullQuery = conditions.join(' ');
if (queryStr.trim()) {
  fullQuery = fullQuery ? `${fullQuery} ${queryStr.trim()}` : queryStr.trim();
}
```

**修改后**:
```typescript
const fullQuery = buildLogQuery(filter, queryStr);
```

---

### 3. 修复 loadHistogram 函数
**文件**: `src/pages/log/index.tsx`

**修改内容**:
1. 引入 `buildLogQuery` 函数
2. 使用 `buildLogQuery(filter, query)` 替代原有的硬编码查询语句
3. 将 `query` 添加到 `loadHistogram` 的依赖数组

**修改前**:
```typescript
const histogramQuery = `service.name:"${filter.service_name}" service.namespace:"${filter.namespace}"`;
// ...
}, [filter, histogramVisible, histogramDrillDown]);
```

**修改后**:
```typescript
const histogramQuery = buildLogQuery(filter, query);
// ...
}, [filter, histogramVisible, histogramDrillDown, query]);
```

---

## 影响分析

### 行为变化
1. **直方图查询现在包含用户输入的检索条件**
   - 用户输入 `_msg: "error"` 后，直方图只展示包含 "error" 的日志分布
   - 直方图与日志列表的过滤条件完全一致

2. **query 变化会触发直方图刷新**
   - 用户点击"搜索"按钮后，直方图会自动刷新（符合预期）
   - 避免了直方图与列表数据不一致的问题

### 刷新时机
直方图在以下情况下会重新查询：
- ✅ `filter` 变化（service_name、namespace、range 等）
- ✅ `histogramVisible` 变化（显示/隐藏切换）
- ✅ `histogramDrillDown` 变化（分level下钻开关）
- ✅ **`query` 变化（用户输入检索条件）** ← 新增

---

## 验证测试点

### 1. 基础功能验证
- [ ] 输入检索条件（如 `_msg: "error"`）后点击搜索，直方图是否正确过滤
- [ ] 清空检索条件后点击搜索，直方图是否恢复全量展示
- [ ] 输入多个条件（如 `_msg: "error" severity: "ERROR"`），直方图是否正确过滤

### 2. 交互场景验证
- [ ] 切换分level下钻开关，直方图是否保持当前的检索条件
- [ ] 修改时间范围，直方图是否同步更新并保持检索条件
- [ ] 切换服务或命名空间，直方图是否重新查询

### 3. 数据一致性验证
- [ ] 直方图的总日志数量与列表展示的数据量是否匹配
- [ ] 直方图的时间分布与列表中的日志时间戳是否对应
- [ ] 分level下钻时，各级别的日志数量是否与列表中的 severity 分布一致

### 4. 边界场景验证
- [ ] 检索条件无匹配结果时，直方图是否隐藏（返回空数据）
- [ ] 检索条件语法错误时，是否有合理的错误提示
- [ ] 快速连续输入并搜索，是否会出现请求竞态问题

### 5. 性能验证
- [ ] 输入检索条件后，直方图和列表是否同时加载（查看网络请求）
- [ ] 查询时间是否在可接受范围内（< 2秒）

---

## 代码质量改进

### 符合 SOLID 原则
- ✅ **单一职责原则（SRP）**: `buildLogQuery` 专注于查询语句构建
- ✅ **开闭原则（OCP）**: 后续需要添加新的过滤条件时，只需修改 `buildLogQuery` 一处
- ✅ **DRY 原则**: 消除了 `useLogQuery` 和 `loadHistogram` 中的重复逻辑

### 可维护性提升
- ✅ 查询逻辑集中管理，便于单元测试
- ✅ 修改查询构建逻辑时，只需改一处，避免遗漏
- ✅ 代码更简洁，降低理解成本

### 类型安全
- ✅ 使用 TypeScript 类型约束，确保参数正确性
- ✅ 导入导出明确，IDE 自动补全和重构支持良好

---

## 回滚方案
如果发现问题需要紧急回滚，可以：
1. 暂时移除 `loadHistogram` 依赖数组中的 `query`
2. 恢复 `histogramQuery` 的硬编码逻辑
3. 保留 `buildLogQuery` 函数和 `useLogQuery` 的重构（不影响功能）

---

## 后续优化建议
1. 为 `buildLogQuery` 添加单元测试，覆盖各种边界场景
2. 考虑在 `filter` 中添加 `instance` 条件的支持（当前未使用）
3. 如果后续需要支持更复杂的查询语法，可以考虑引入查询构建器模式

---

## 总结
本次修改通过提取通用查询构建函数，解决了直方图查询缺少检索条件的问题，同时提升了代码质量和可维护性。修改点明确、风险可控，符合最佳实践。

