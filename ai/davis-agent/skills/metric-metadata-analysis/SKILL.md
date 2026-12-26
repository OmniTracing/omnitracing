---
name: metric-metadata-analysis
description: 基于 OmniTracing 语义指标元数据层的时序指标排查方法论（RED / USE 黄金指标与复合指标查询规范）。凡需要调用 query_metric_series 或 list_available_metrics 分析服务、JVM、数据库、Kafka、主机、PaaS 或前端指标时加载此技能。
---

# 语义指标元数据查询与时序分析技能 (`metric-metadata-analysis`)

OmniTracing 采用**语义指标元数据层**屏蔽底层复杂的 PromQL 拼装。调用 `query_metric_series` 时**严禁臆造 Prometheus 原始指标名或漏传指标组**，必须严格通过 `(metricGroupKey, metricName)` 唯一锚定指标。

## 核心锚定规则（双层元数据机制）

1. **第一层：优先查内置 14 个标准 `SYSTEM` 指标组速查表**
   - 平台已内置覆盖 `APM`（8 组）、`HOST`（1 组）、`PASS`（1 组）、`FRONT`（4 组）的 14 个标准系统指标组。
   - **在发起 `query_metric_series` 前，按需调用 `load_skill_resource` 读取本技能下的 `references/system-metrics.md`**，直接获取精确的 `metric_group_key` 与 `metric_alias`。
   - **复合指标（`COMPLEX`）特别注意**：诸如 `HTTP错误率`、`HTTP平均耗时`、`Dubbo被调错误率`、`JVM内存使用率`、`SQL平均耗时`、`前端API失败率` 等复合指标在元数据表中**没有底层单指标 `metric_key`**，调用 `query_metric_series` 时 `metricName` 参数**必须传入其中文语义别名（`metric_alias`，如 `"HTTP错误率"`）**，同时传入对应的 `metricGroupKey`（如 `"apm_http_server"`）！
   - 同理，分位数直方图指标（如 P95 与 P99 共用同一个 `_bucket` 原始名）也**强烈建议传入精确的 `metric_alias`**（如 `"HTTP响应耗时P99"` vs `"HTTP响应耗时P95"`）以避免歧义。
2. **第二层：服务自定义业务指标（`CUSTOM`）或未命中回退**
   - 当需要排查某个微服务特有的**业务自定义指标**（如订单支付转化、库存扣减失败数），或 `query_metric_series` 返回「未能在指标组中识别指标名称」时：
   - **必须先调用 `list_available_metrics(serviceName="<目标服务名>")`**，从返回的 `CUSTOM` 与 `SYSTEM` 元数据表中读取真实的 `metric_group_key` 与指标名后再调用 `query_metric_series`。

## 14 个内置 `SYSTEM` 指标组速览

| 分类 | `metric_group_key` | 适用排障场景 | 代表性 `metric_alias`（可直接作为 `metricName` 传入） |
| :--- | :--- | :--- | :--- |
| `APM` | `apm_http_server` | HTTP 入站流量 RED 分析 | `HTTP请求QPS`, `HTTP错误率`, `HTTP响应耗时P99`, `HTTP平均耗时` |
| `APM` | `apm_http_client` | 下游 HTTP 出站依赖分析 | `HTTP主调QPS`, `HTTP主调错误率`, `HTTP主调耗时P99` |
| `APM` | `apm_dubbo_provider` | Dubbo RPC 服务端与线程池 | `Dubbo被调QPS`, `Dubbo被调错误率`, `Dubbo被调耗时P99`, `Dubbo活跃线程数`, `Dubbo线程池队列长度` |
| `APM` | `apm_dubbo_consumer` | Dubbo RPC 下游调用 | `Dubbo主调QPS`, `Dubbo主调错误率`, `Dubbo主调超时QPS`, `Dubbo主调耗时P99` |
| `APM` | `apm_jvm` | Java 内存泄漏、GC 停顿、线程阻塞 | `JVM_CPU利用率`, `JVM内存使用率`, `JVM线程数`, `JVM_GC次数增量`, `JVM_GC耗时P99` |
| `APM` | `apm_db_sql` | 数据库慢 SQL 与连接池耗尽 | `SQL执行QPS`, `SQL执行耗时P99`, `SQL错误速率`, `数据库连接池使用量`, `数据库等待连接请求数` |
| `APM` | `apm_kafka` | 消息队列发送失败与消费积压 | `Kafka消费堆积量`, `Kafka消费速率`, `Kafka发送错误速率`, `Kafka拉取最大延迟` |
| `APM` | `apm_llm` | 大模型调用耗时、Token 与执行池 | `LLM调用QPS`, `LLM调用耗时P99`, `LLM首字延迟增量`, `线程池排队任务数` |
| `HOST` | `system_host` | 节点/容器 CPU、内存、磁盘、网络 USE | `CPU利用率`, `1分钟系统负载`, `内存利用率`, `网络IO吞吐`, `网络错误速率` |
| `PASS` | `paas_middleware` | 托管 MySQL(CDB)、Redis、ES 实例健康 | `CDB_CPU利用率`, `CDB慢查询数`, `Redis_CPU利用率`, `Redis内存利用率`, `ES_CPU利用率` |
| `FRONT` | `fe_error` | 前端 PV、JS/Promise/资源/白屏异常 | `前端页面访问量PV`, `JS执行错误数`, `Ajax请求异常数`, `白屏错误数` |
| `FRONT` | `fe_api` | 前端视角接口成功率与延迟 | `前端API总请求数`, `前端API失败率`, `前端API耗时P95` |
| `FRONT` | `fe_assets_speed` | CDN / 静态资源加载质量 | `静态资源加载成功率`, `静态资源耗时P95` |
| `FRONT` | `fe_performance` | 页面首屏体验 | `首屏渲染耗时P95` |

> 需要查看全部 80+ 个内置指标的完整 `metric_key`、单位、聚合计算类型及维度标签（`metric_label`）清单时，请加载 `references/system-metrics.md`。

## 时序排障最佳实践

- **时间窗对齐**：默认查询 `duration="1h"`（或围绕告警发生时刻设置 `startTime` / `endTime` 覆盖故障前 30 分钟基线 + 故障期），受安全护栏约束单次跨度不得超过 `24h`。
- **交叉印证**：关注返回摘要中的 `trend`（`SPIKE` 突刺 / `INCREASING` 爬升 / `DECREASING` 跌落 / `STABLE` 平稳）以及采样点拐点时间戳是否与错误日志、慢 Trace 出现时刻吻合。
