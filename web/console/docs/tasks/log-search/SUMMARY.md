# 日志搜索模块需求拆分总结

## 完成情况

✅ **已完成**: 需求澄清、拆分、标准化文档输出

---

## 一、需求澄清

### 原始需求
在 **应用监控 - APM看板** 下新增 `日志` Tab，实现复杂的日志搜索、查看、分析功能。

### 澄清后的开发策略

**采用的开发顺序**（已优化）:
```
Phase 1: 基础架构 (页面布局和路由配置)
    ↓
Phase 2: 核心查询流程 (顶部检索区 + 日志列表基础版)
    ↓
Phase 3: 字段控制模块 (字段选择/排序/联动)
    ↓
Phase 4: 增强日志列表 (虚拟滚动 + 展开 + 高亮 + 操作)
    ↓
Phase 5: 数据直方图 (拖选时间区间 + 撤销)
    ↓
Phase 6: 高级功能 (Monaco Editor + Tail 实时日志)
    ↓
Phase 7: 弹窗功能 (traceId 跨服务 + 日志上下文)
```

**优化理由**:
1. ✅ **先打通核心流程**: Phase 1-3 完成后即可查询和展示日志（MVP）
2. ✅ **虚拟滚动和 Monaco Editor 延后**: 避免技术调研阻塞核心开发
3. ✅ **直方图独立开发**: 不依赖列表功能，可灵活调整优先级

---

## 二、文档拆分结构

### 生成的文档列表

```
docs/tasks/log-search/
├── README.md                      # 总览文档（索引、技术栈、FAQ）
├── SUMMARY.md                     # 本文档（总结和 Git Commit 信息）
├── phase1-基础架构.md              # Phase 1 详细需求
├── phase2-核心查询流程.md          # Phase 2 详细需求
├── phase3-字段控制模块.md          # Phase 3 详细需求
├── phase4-增强日志列表.md          # Phase 4 详细需求
├── phase5-数据直方图.md            # Phase 5 详细需求
├── phase6-高级功能.md              # Phase 6 详细需求
└── phase7-弹窗功能.md              # Phase 7 详细需求
```

### 文档内容标准化

每个 Phase 文档包含：

1. **任务概述**: 目标、工时、优先级、依赖
2. **功能需求**: 详细的功能点、UI 设计、交互说明
3. **技术设计**: 组件设计、数据结构、状态管理、代码示例
4. **开发任务拆解**: 具体的子任务清单
5. **接口定义（TODO）**: 标记待补充的接口信息
6. **Mock 数据**: 开发阶段使用的模拟数据
7. **验收标准**: 功能、交互、边界情况检查清单
8. **注意事项**: 风险点、技术难点、最佳实践
9. **相关文档**: 关联文档链接

---

## 三、核心设计亮点

### 1. 技术方案选型

| 功能模块 | 技术方案 | 备注 |
|---------|---------|------|
| 虚拟滚动 | react-virtuoso（推荐）| 待 Phase 4 调研确认 |
| 拖拽排序 | react-sortablejs | 轻量、易用 |
| 数据直方图 | Highcharts | 项目已有，复用现有实现 |
| 查询编辑器 | Monaco Editor | Phase 6 集成 |
| 实时日志 | WebSocket | 待后端确认支持方式 |

### 2. 状态管理设计

```typescript
// 主组件状态
interface LogState {
  // 查询条件
  query: string;
  
  // 字段配置
  fieldConfigs: FieldConfig[];
  
  // 日志数据
  logs: LogEntry[];
  loading: boolean;
  
  // 直方图
  histogramData: HistogramBucket[];
  histogramVisible: boolean;
  
  // 排序和分页
  direction: 'forward' | 'backward';
  hasMore: boolean;
}
```

### 3. 缓存策略

**字段配置缓存**:
- 缓存键: `log_field_config_${service_name}_${namespace}`
- 缓存位置: `localStorage`
- 缓存内容: 已选字段名称列表 + 顺序

**直方图撤销历史**:
- 记录每次拖选产生的时间区间
- 支持撤销到初始状态
- 外部手动修改时清空历史

### 4. 组件复用

- **参数获取**: 复用 `CommonStateContext` 获取全局参数
- **时间选择器**: 复用 `TimeRangePicker` 组件
- **直方图拖选**: 参考 APM看板 - 自定义监控 - 限流请求数柱状图
- **traceId 弹窗**: 复用链路追踪的 Trace 详情弹窗

---

## 四、待补充信息汇总

### 1. 接口信息 ✅

所有接口信息已补充完整，详见各 Phase 文档。

#### 接口总览

| 接口 | 方法 | 路径 | 响应类型 | 用途 |
|------|------|------|---------|------|
| 日志查询 | GET | `/api/observe-data/v1/api_server/log/query` | **Stream** | 查询日志列表 |
| Tail 实时日志 | GET | `/api/observe-data/v1/api_server/log/tail` | **Stream** (持续) | 实时接收新日志 |
| 字段列表 | GET | `/api/observe-data/v1/api_server/log/field_names` | JSON | 获取可用字段 |
| 字段值枚举 | GET | `/api/observe-data/v1/api_server/log/field_values` | JSON | 获取字段的所有取值 |
| 直方图数据 | GET | `/api/observe-data/v1/api_server/log/hitstat` | JSON | 获取按时间聚合的日志数量 |

#### Stream 响应处理说明

**日志查询接口 (query)** 和 **Tail 实时日志接口 (tail)** 返回 Stream 响应：

| 接口 | Stream 特点 | 处理方式 |
|------|------------|---------|
| `/log/query` | 一次性返回全部数据，每个 chunk 是一条或多条 JSON | 等待全部数据后渲染（推荐），或持续解析渲染 |
| `/log/tail` | 持续推送新日志，每个 chunk 是一条 JSON | **必须**实时解析，逐条追加到列表 |

**Stream 响应格式**（两个接口格式相同）:
```json
{"idx":0,"hasMore":true,"log":{"_time":"...","_msg":"...","severity":"error",...}}
{"idx":1,"hasMore":true,"log":{"_time":"...","_msg":"...","severity":"info",...}}
```

**关键实现点**:
1. 使用 `fetch` + `ReadableStream` 读取数据
2. 按 `\n` 分割 chunk，逐行解析 JSON
3. Query 接口：可批量处理后一次性渲染，或边接收边渲染
4. Tail 接口：必须边接收边渲染，支持用户手动停止

详细实现方案见：
- Phase 2: 日志查询 Stream 处理
- Phase 6: Tail 实时日志 Stream 处理

### 2. 技术调研任务（标记待调研）⚠️

| 调研项 | Phase | 优先级 | 产出 |
|--------|-------|--------|------|
| 虚拟滚动方案 | Phase 4 | P0 | 技术选型报告 + Demo |
| Monaco Editor 集成 | Phase 6 | P2 | 集成方案 + Loki 语法规则 |
| ~~Tail 实时推送~~ | ~~Phase 6~~ | ~~P2~~ | ✅ 已确认使用 HTTP Stream |

### 3. 参考实现位置（待确认）⚠️

- **直方图拖选**: APM看板 - 自定义监控 - 限流请求数柱状图
  - 文件路径: 需要查找 `src/pages/grafana/components/CustomMonitoring/...`
  
- **traceId 弹窗**: 链路追踪 - Trace 详情
  - 文件路径: `src/pages/tracePage/Detail/Header/index.tsx` ✅ 已确认

---

## 五、预估工时和资源

### 总体预估

| Phase | 工时 | 优先级 | 备注 |
|-------|------|--------|------|
| Phase 1 | 1-2天 | P0 | 基础架构 |
| Phase 2 | 3-4天 | P0 | 核心流程 |
| Phase 3 | 2-3天 | P0 | 字段控制 |
| Phase 4 | 3-4天 | P1 | 虚拟滚动+交互 |
| Phase 5 | 2-3天 | P1 | 直方图 |
| Phase 6 | 3-4天 | P2 | 高级功能 |
| Phase 7 | 4-5天 | P1 | 弹窗功能 |
| **总计** | **18-25天** | - | 不含联调和测试 |

### 里程碑

- **里程碑 1** (Phase 1-3 完成): 基础可用版本，可查询和展示日志
- **里程碑 2** (Phase 4-5 完成): 功能完善版本，支持大数据量和可视化
- **里程碑 3** (Phase 6-7 完成): 完整功能版本，支持高级查询和链路分析

---

## 六、风险和应对

### 技术风险

| 风险 | 影响 | 应对措施 |
|------|------|----------|
| 虚拟滚动动态高度实现复杂 | Phase 4 延期 | 提前调研，选择成熟方案（react-virtuoso）|
| Monaco Editor 打包体积大 | 页面加载慢 | 按需加载、代码分割 |
| Tail 实时推送后端不支持 | Phase 6 功能缺失 | 降级为轮询方案 |
| 接口定义不明确 | 开发阻塞 | 使用 Mock 数据先行开发 |

### 进度风险

| 风险 | 影响 | 应对措施 |
|------|------|----------|
| 接口联调时间长 | 整体延期 | 预留充足联调时间，接口分批对接 |
| 需求变更频繁 | 返工成本高 | 模块化设计，保持灵活性 |
| 技术调研超时 | Phase 4/6 延期 | 限定调研时间，快速决策 |

---

## 七、下一步行动

### 立即行动（Phase 1 开始前）

1. ✅ **确认接口文档**: 联系后端获取完整接口定义
2. ✅ **准备 Mock 数据**: 基于文档中的数据结构准备 Mock
3. ✅ **环境准备**: 确认开发环境、依赖安装
4. ✅ **代码分支**: 创建功能分支 `feature/log-search`

### Phase 1 期间

1. 阅读 `phase1-基础架构.md`
2. 按 Task 清单逐项开发
3. 完成后进行 Phase 1 验收

### 后续 Phase

1. 完成当前 Phase 验收后再开始下一个
2. 需要技术调研的 Phase，提前 1 周开始调研
3. 及时反馈问题和风险

---

## 八、文档维护

### 文档更新规则

- **Phase 文档**: 开发过程中发现问题及时更新
- **README.md**: 项目信息、FAQ 持续补充
- **SUMMARY.md**: 每个 Phase 完成后更新进度

### 文档反馈渠道

- 技术问题 → 更新对应 Phase 文档的"注意事项"
- 新增需求 → 评估影响，更新文档或新增子文档
- 接口变更 → 更新"接口定义"部分

---

## 九、Git Commit 信息

本次文档创建的改动：

```bash
docs: 新增日志搜索模块完整需求文档

- 新增 docs/tasks/log-search/ 目录
- 拆分 7 个 Phase 详细需求文档
- 创建 README.md 总览文档
- 创建 SUMMARY.md 总结文档

主要内容：
1. 澄清需求，优化开发顺序（核心流程优先）
2. 拆分为 7 个 Phase，预估 18-25 天
3. 每个 Phase 包含：功能需求、技术设计、任务拆解、验收标准
4. 标记所有待补充信息（接口、技术调研、参考实现）
5. 提供 Mock 数据和代码示例
6. 补充风险分析和应对措施

技术栈：
- React 17 + TypeScript + Ant Design 4
- react-sortablejs (拖拽)
- react-virtuoso (虚拟滚动，待调研)
- Highcharts (直方图)
- Monaco Editor (高级编辑器)

待补充：
- 后端接口完整定义
- 虚拟滚动方案调研
- Monaco Editor 集成方案
- Tail 实时推送方案

相关文件：
- docs/tasks/log-search.md (原始需求)
- docs/tasks/log-search/README.md (总览)
- docs/tasks/log-search/phase*.md (7 个 Phase 文档)
- docs/tasks/log-search/SUMMARY.md (本文档)
```

---

**文档创建完成！可以开始 Phase 1 开发了。**

**祝开发顺利！** 🚀

