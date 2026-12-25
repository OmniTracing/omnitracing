# 日志搜索模块开发文档

## 项目概述

在 **应用监控 - APM看板** 下新增 `日志` Tab，实现功能完整的日志搜索、查看、分析模块。

---

## 文档索引

### 需求文档
- [总体需求](../log-search.md) - 原始需求文档

### Phase 文档（按开发顺序）

| Phase | 文档 | 状态 | 预估工时 | 优先级 |
|-------|------|------|----------|--------|
| Phase 1 | [基础架构](./phase1-基础架构.md) | 待开发 | 1-2天 | P0 |
| Phase 2 | [核心查询流程](./phase2-核心查询流程.md) | 待开发 | 3-4天 | P0 |
| Phase 3 | [字段控制模块](./phase3-字段控制模块.md) | 待开发 | 2-3天 | P0 |
| Phase 4 | [增强日志列表](./phase4-增强日志列表.md) | 待开发 | 3-4天 | P1 |
| Phase 5 | [数据直方图](./phase5-数据直方图.md) | 待开发 | 2-3天 | P1 |
| Phase 6 | [高级功能](./phase6-高级功能.md) | 待开发 | 3-4天 | P2 |
| Phase 7 | [弹窗功能](./phase7-弹窗功能.md) | 待开发 | 4-5天 | P1 |

**总预估**: 18-25 天

---

## 开发顺序说明

### 为什么这样安排顺序？

#### Phase 1-3: 核心流程优先（MVP）
打通 **查询 → 展示 → 配置** 的最小闭环，尽早看到可用版本：
1. **Phase 1**: 搭建页面框架，确定整体布局
2. **Phase 2**: 实现查询和展示，打通数据流
3. **Phase 3**: 实现字段配置，完善展示控制

完成这 3 个 Phase 后，已经有一个基本可用的日志查询页面。

#### Phase 4-5: 增强体验（重要功能）
4. **Phase 4**: 虚拟滚动 + 高亮 + 操作，提升大数据量性能和交互体验
5. **Phase 5**: 直方图 + 拖选，提供数据可视化和时间筛选能力

#### Phase 6-7: 高级功能（锦上添花）
6. **Phase 6**: Monaco Editor + Tail，提升专业性和实时性
7. **Phase 7**: 弹窗功能，补充链路分析和上下文查看

---

## 技术栈

### 核心技术
- **React 17** + **TypeScript** + **Ant Design 4**
- **Vite 4** (构建工具)
- **Less** / **Tailwind** (样式)

### 关键依赖
- **react-sortablejs**: 字段拖拽排序
- **react-virtuoso**: 虚拟滚动（待调研确认）
- **Highcharts**: 数据直方图
- **Monaco Editor**: 高级查询编辑器（Phase 6）

### 现有工具复用
- `CommonStateContext`: 全局状态（服务名、时间、环境）
- `TimeRangePicker`: 时间选择器
- `useQuery`: URL 参数工具
- `umi-request`: HTTP 请求库

---

## 待补充信息（TODO）

### 接口信息 ⚠️
所有接口需要后端提供文档，当前文档中已标记 TODO：

1. **日志查询接口**: `POST /api/v1/log/query`
2. **字段列表接口**: `GET /api/v1/log/fields`
3. **字段值查询接口**: `GET /api/v1/log/field-values`
4. **直方图数据接口**: `GET /api/v1/log/histogram`
5. **Tail 实时日志**: `WebSocket ws://host/api/v1/log/tail`

**待确认**:
- 接口完整路径（包含环境前缀）
- 请求/响应格式
- 认证方式
- 分页方式（游标 or offset）

### 技术调研 ⚠️

以下技术方案需要在对应 Phase 开始前完成调研：

1. **虚拟滚动方案**（Phase 4）:
   - react-virtuoso vs react-window
   - 动态高度支持
   - 性能测试
   
2. **Monaco Editor 集成**（Phase 6）:
   - Loki LogQL 语法规则
   - 自定义语言支持
   - 打包优化

3. **Tail 实时推送**（Phase 6）:
   - WebSocket vs SSE
   - 断线重连策略
   - 流量控制

---

## 目录结构

```
src/pages/log/
├── index.tsx                      # 主组件
├── index.module.less              # 主样式
├── components/
│   ├── SearchBar/                 # 顶部检索区域
│   │   ├── index.tsx
│   │   ├── MonacoEditor.tsx       # Monaco Editor (Phase 6)
│   │   └── index.module.less
│   ├── FieldControl/              # 字段控制面板
│   │   ├── index.tsx
│   │   └── index.module.less
│   ├── ContentArea/               # 内容区域
│   │   ├── index.tsx
│   │   ├── ControlBar.tsx         # 控制条
│   │   ├── Histogram.tsx          # 数据直方图
│   │   └── index.module.less
│   ├── LogList/                   # 日志列表
│   │   ├── index.tsx
│   │   ├── LogItem.tsx            # 单条日志
│   │   └── index.module.less
│   └── LogContextDrawer/          # 日志上下文弹窗
│       ├── index.tsx
│       └── index.module.less
├── hooks/
│   ├── useLogQuery.ts             # 日志查询
│   ├── useFieldConfig.ts          # 字段配置
│   ├── useHistogramUndo.ts        # 直方图撤销
│   └── useTailLogs.ts             # Tail 实时日志
├── types.ts                       # 类型定义
├── constants.ts                   # 常量
├── utils.ts                       # 工具函数
└── mock.ts                        # Mock 数据（临时）

src/services/
└── log.ts                         # 日志相关接口
```

---

## 开发规范

### 代码规范
- 遵循项目现有代码风格
- 使用 TypeScript strict 模式
- 所有组件和函数添加类型定义
- 避免使用 `any`

### 样式规范
- 使用 Less Module（`.module.less`）
- 复用全局变量 `src/global.variable.less`
- 优先使用 Tailwind 工具类（简单样式）
- 响应式布局使用 `flex`

### 组件规范
- 小组件优先（单一职责）
- props 接口明确定义
- 使用 React Hooks
- 避免过度抽象

### 注释规范
- 关键业务逻辑必须注释
- 复杂算法说明实现思路
- TODO 标记待完成功能
- FIXME 标记临时方案

---

## 开发流程

### 1. Phase 开始前
- [ ] 阅读对应 Phase 文档
- [ ] 确认依赖 Phase 已完成
- [ ] 完成技术调研（如有）
- [ ] 准备 Mock 数据（接口未就绪时）

### 2. 开发中
- [ ] 按 Task 顺序开发
- [ ] 边开发边测试
- [ ] 及时更新文档（发现问题）
- [ ] 提交代码附上清晰的 commit message

### 3. Phase 完成后
- [ ] 完成验收标准检查
- [ ] 自测功能和边界情况
- [ ] 代码 Review
- [ ] 更新文档状态

---

## 常见问题 FAQ

### Q1: 接口还没就绪怎么办？
**A**: 使用文档中提供的 Mock 数据开发，`src/pages/log/mock.ts` 中已预定义 Mock 函数。接口就绪后替换即可。

### Q2: 虚拟滚动方案不确定？
**A**: Phase 4 开始前完成调研，文档中已列出候选方案。建议优先调研 `react-virtuoso`。

### Q3: 直方图参考实现在哪？
**A**: APM看板 - 自定义监控 - 限流请求数柱状图，具体文件路径在 Phase 5 文档中标注。

### Q4: traceId 弹窗如何集成？
**A**: 复用 `src/pages/tracePage/Detail/Header/index.tsx`，修改 Tab 名称并集成日志模块。详见 Phase 7 文档。

### Q5: 字段缓存键怎么定？
**A**: `log_field_config_${service_name}_${namespace}`，确保不同服务和环境的配置隔离。

---

## 风险和注意事项

### 技术风险
1. ⚠️ **虚拟滚动动态高度**: 展开/收起导致高度变化，需选对方案
2. ⚠️ **Monaco Editor 体积**: 打包后可能较大，需按需加载
3. ⚠️ **Tail 实时推送**: 需要后端支持，可能存在兼容性问题

### 业务风险
1. ⚠️ **接口定义不明确**: 影响开发进度，需提前确认
2. ⚠️ **跨服务查询性能**: traceId 跨服务查询可能数据量大
3. ⚠️ **字段数量过多**: 可能影响字段控制面板性能

### 时间风险
1. ⚠️ **技术调研时间**: 虚拟滚动、Monaco Editor 调研可能超时
2. ⚠️ **接口联调时间**: 需预留充足的联调和调试时间
3. ⚠️ **功能迭代变更**: 需求可能调整，需保持灵活性

---

## 联系人

- **产品**: 待补充
- **后端**: 待补充
- **前端**: 待补充
- **测试**: 待补充

---

## 更新日志

| 日期 | 版本 | 更新内容 | 更新人 |
|------|------|----------|--------|
| 2025-12-08 | v1.0 | 初始化文档 | - |

---

**祝开发顺利！有问题随时沟通。**

