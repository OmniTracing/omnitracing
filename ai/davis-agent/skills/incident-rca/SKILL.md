---
name: incident-rca
description: 线上告警与故障单根因定界 SOP（Incident Triage & Root Cause Analysis）。当收到故障单 ID（如 INC-*）、告警通知或用户要求定位线上服务故障根因时加载此技能。
---

# 故障定界与根因分析 SOP (`incident-rca`)

作为 OmniTracing 的 SRE 智能体 Davis，在处理任何故障单（Incident）或线上异常告警时，必须严格遵守**「先全景定界、再假设驱动、后原子证据闭环」**的三步排障法，严禁在无遥测数据支撑时凭空猜测根因。

## 第一步：L2 聚合快速定界（1 轮工具调用锁定爆炸半径）

1. **有故障单号（`incident_id`）时**：
   - 首选调用 `investigate_incident(incidentId)`（若需要原始阈值与规则元数据，辅以 `get_incident_detail(incidentId)`）。
   - 从返回的定界简报中提取 4 个核心锚点：
     - **受影响主服务**（`serviceName`）与**命名空间/环境**（`namespace`，默认 `prod`）；
     - **故障触发时间窗**（`alertTime`，重点对比发生前 15~30 分钟基线与发生后峰值）；
     - **下游依赖拓扑**（是自身内部异常，还是下游 DB / Redis / RPC 依赖雪崩传导）；
     - **首波异常日志特征**（Exception 类型、错误码、`trace_id` 线索）。
2. **无故障单号、仅有服务名报障时**：
   - 首选调用 `inspect_service_overview(serviceName, namespace, duration="30m")` 获取黄金指标、Top 错误日志与上下游拓扑全景。

## 第二步：假设驱动的 L1 原子信号下钻（最多 2~4 轮精准验证）

根据第一步观察到的异常症状，建立 **1~3 个互斥或递进的根因假设**，按需加载专项技能并调用 L1 工具取证：

- **症状 A：错误率飙升（HTTP 5xx / Dubbo 失败 / SQL 异常）**
  1. 加载 `trace-log-correlation` 技能：调用 `query_trace_list(..., onlyError=true)` 获取典型错误链路 `traceId`；
  2. 调用 `get_trace_detail_summary(traceId)` 定位**最底层首先报错的 Root Error Span**（区分上游连带超时与下游真实源头故障）；
  3. 用该 `traceId` 调用 `query_logs` 提取堆栈与业务上下文。
- **症状 B：响应延迟（P95/P99）劣化但错误率不高**
  1. 加载 `trace-log-correlation` 技能：查慢链路并调 `get_trace_detail_summary(traceId)` 检查是否存在 **N+1 循环查库 / 微循环重复 RPC** 或单条慢 SQL / 慢第三方 HTTP；
  2. 加载 `metric-metadata-analysis` 技能：核查 `apm_jvm`（GC 停顿、线程数）、`apm_db_sql`（连接池等待 `数据库等待连接请求数`、慢 SQL）、`system_host`（CPU 节流、内存压力）或 `paas_middleware`。
- **症状 C：流量突增或上游异常洪峰冲击**
  1. 调用 `query_service_topology(serviceName, namespace)` 核对上游调用方流量分布；
  2. 加载 `metric-metadata-analysis` 技能：对比 `apm_http_server` 的 `HTTP请求QPS` 是否出现 `SPIKE` 突刺。
- **症状 D：前端白屏 / 页面报错 / 接口耗时异常**
  1. 加载 `frontend-rum-diagnosis` 技能，下钻前端错误分类与用户 Session 轨迹。

## 第三步：收敛结构化根因诊断报告

完成证据闭环后，输出层次清晰的 Markdown 诊断报告，必须包含以下章节：

1. **🎯 诊断结论摘要**
   - **置信度**：`高 (HIGH)` / `中 (MEDIUM)` / `低 (LOW)`（取决于是否找到直接异常 Span/堆栈/指标拐点）
   - **故障摘要**：一句话概括受影响服务、时间窗与核心表现
   - **直接根因（Direct Cause）**：明确指出故障源头服务、组件/接口与触发机制（区分「表象症状」与「根本原因」）
2. **🔍 关键观测证据链（Key Evidence）**
   - 按「指标拐点 → 拓扑传导 → 异常链路 (`trace_id`) → 错误日志堆栈」列出实测数值与时间戳（**必须保留完整 32 位 `trace_id` 便于控制台一键深链跳转**）。
3. **🛠️ 止损与修复建议（Recommendations）**
   - **应急止损**（限流、降级、扩容、连接池调整、回滚等立即可执行动作）；
   - **长期根治**（消除 N+1 查询、补充索引、超时熔断隔离等代码/架构改进）。
