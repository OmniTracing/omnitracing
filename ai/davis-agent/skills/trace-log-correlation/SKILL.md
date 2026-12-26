---
name: trace-log-correlation
description: 分布式调用链（Trace）、异常日志（Logs）与微服务拓扑（Topology）联动下钻技能。当排查慢接口、报错链路、N+1 数据库微循环调用、根据 trace_id 查堆栈或评估上下游影响面时加载此技能。
---

# 调用链、日志与拓扑关联排障技能 (`trace-log-correlation`)

在 OmniTracing 中，经过回溯采样（Retrospective Sampling）持久化的异常与高延迟调用链保留了完整的全链路 Span 与 MDC `trace_id` 日志关联。遵循以下顺序可最大化根因定位精度并严控上下文 Token 消耗：

## 1. 检索候选异常/慢调用链（`query_trace_list`）

- **查报错根因**：传 `onlyError=true`，优先提取 1~3 条典型错误 Trace 的 `traceId`。
- **查慢调用瓶颈**：不设 `onlyError`，结合业务接口路由或 RPC 标签过滤（如 `tags={"http_route":"/api/checkout"}` 或 `dubbo_interface`、`dubbo_method`）定位高耗时 `traceId`。

## 2. 高密度链路诊断摘要优先（`get_trace_detail_summary` vs `get_trace_data`）

- **铁律**：拿到 `traceId` 后，**必须优先调用 `get_trace_detail_summary(traceId)`**！
  - 该工具已在服务端自动完成关键路径解算，直接提炼出：
    1. **⚠️ 微循环 / N+1 瓶颈预警**（同一服务对同一 SQL/RPC 在单次请求内高频重复调用的次数与累计耗时占比）；
    2. **❌ 异常 Span 列表**（定位最深层首次抛出错误的下游服务与操作名，避免把上游超时误判为根因）；
    3. **🐢 Top 慢 Span 列表**（按独占/总耗时排序）。
- **何时才调 `get_trace_data(traceId)`**：仅当 `get_trace_detail_summary` 已锁定具体可疑 Span，但仍需检查未经裁剪的原始 Span `tags` / `logs` / `references` 细节时才按需调用，避免大链路撑爆上下文窗口。

## 3. 基于 `trace_id` 穿透异常日志（`query_logs`）

- 从异常链路或慢链路拿到 `traceId` 后，调用 `query_logs(serviceName="<根因服务名>", traceId="<32位traceId>")`，直接拉取该次请求在根因服务打印的精确异常堆栈与业务参数日志。
- 若无现成 `traceId`，可使用关键词表达式（如 `"Exception"`、`"timeout"`、`"deadlock"`、`"OutOfMemoryError"`）配合时间窗口检索，再从命中日志反查其关联的 `trace_id`。

## 4. 评估上下游爆炸半径（`query_service_topology`）

- 调用 `query_service_topology(serviceName, namespace)` 查清：
  - **下游依赖（Callees）**：确认是否存在多个上游服务同时因为同一个公共下游（如共享 DB、认证中心、支付网关）异常而连带告警；
  - **上游调用方（Callers）**：在输出诊断报告时明确告知哪些核心入口业务会受到波及。
