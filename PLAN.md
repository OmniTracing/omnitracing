# OmniTracing 一站式可观测平台开源改造与解耦重构方案

> **状态**: 方案已定稿（参考架构蓝图，按自底向上分层拆解逐个实现）  
> **更新时间**: 2026-09-04  
> **实施总方针**: 严格按照 **从下到上（采集 -> 上报链路 -> 存储 -> 告警治理 -> dataserver -> 控制台与应用）** 依赖路径拆解逐个推进。

---

## 1. 架构决策总纲 (Decisions Matrix)

| 维度 | 原内部状态 / 现状 | 开源重构方案 |
| :--- | :--- | :--- |
| **代码仓库架构** | 多个组件分散在内部独立 Git 仓库 | **统一 Monorepo 大仓 (`OmniTracing`)**：全新干净开源 Git 历史，标准化分层管理。 |
| **配置中心解耦** | 依赖内部 Apollo 配置中心 | **原生 K8s ConfigMap (明文) + Secret (凭据) 文件挂载**：剥离 Apollo Client，环境差异统一通过 Helm values 注入，更新依赖 Pod 滚动重启。 |
| **用户身份与认证** | 太湖 Header 密文解密反查 users 表黑逻辑 | **UI Console 统一承载登录与 Token 签发，支持 Keycloak / OIDC / LDAP 等标准第三方身份体系集成**；下游服务统一消费标准 JWT Claims。 |
| **租户/项目管控** | 深度绑定内部 `iaac` 平台 | **自研内置轻量级 `project-manager` 微服务**：对应架构图中的 Meta Server，维护 Workspace、Project、App Registry、Metric Registry。 |
| **数据查询网关** | `observe-query-service` + Polaris/L5 | **重命名为 `data-api-server`，剥离 Polaris/L5**：采用 K8s 原生 Service DNS 进行通信，封装 Metric/Trace/Log/Event Query Proxies 与 Query Semantic Builder。 |
| **第三方信号采集** | 强依赖 `xxl-job` 外部调度集群 | **内置轻量分布式调度引擎**：基于 Redis 分布式锁 / DB 悲观锁，彻底移除外部 xxl-job 依赖。 |
| **回溯采样链路** | 定制 Agent 与 Collector 耦合，依赖 Pulsar | **回溯采样核心逻辑完全下沉至 Collector 与 Coordinator**；客户端采用社区纯净版 OpenTelemetry Agent；彻底移除 Coordinator 过渡期 Pulsar 依赖。 |
| **外部通知与 CMDB** | 绑定内部企业微信网关、MOPS 语音及 CloudCenter | **抽象为标准可插拔 SPI 插件**：通知渠道内置通用 Webhook（覆盖飞书/钉钉/企微/Slack）与 SMTP 邮件；CMDB 默认对接 ProjectManager，支持外接企业 CMDB。 |
| **核心存储矩阵** | 多样化存储混合 | **指标**: VictoriaMetrics (支持降采样长期存储)<br>**日志**: VictoriaLogs<br>**链路**: Elasticsearch (预留 VictoriaTracing)<br>**图拓扑**: NebulaGraph<br>**元数据/缓存**: MySQL + Redis |
| **部署与交付** | 内部私有部署脚本 | **Helm 一键安装 + 双 Profile 分级交付**：`values-demo.yaml`（极简单机版，内存开销 < 8G）与 `values-prod.yaml`（生产分布式高可用版）。 |

---

## 2. 自底向上分层拆解与实施路线图 (Bottom-Up Execution Roadmap)

```mermaid
graph TD
    L1[Layer 1: 采集层\nOTel Agent / SDK / data_collector内置调度 / 边缘采集集群] --> L2[Layer 2: 上报链路与计算流\n网关TLS+OIDC / Collector回溯采样 / Coordinator去Pulsar / Flink拓扑]
    L2 --> L3[Layer 3: 多维存储与Workload\nVM指标降采样 / VL日志 / ES链路 / Nebula图谱 / MySQL / Redis / 双Profile]
    L3 --> L4[Layer 4: 告警治理与事件中心\nAlerthub重构 / 规则聚类 / 降噪升级 / 通知SPI / CMDB SPI]
    L4 --> L5[Layer 5: 数据网关与服务层\ndata-api-server查询代理与语义生成 / observe-data-server驱动 / project-manager元数据]
    L5 --> L6[Layer 6: 控制台与统一应用视图\nui-console身份认证 / n9eFe图表告警联动 / mcp-server智能体赋能]
```

### 第一层：数据采集与多端接入层 (Collection Layer)
1. **客户端 Agent & 业务 SDK 标准化**：纯净版 OpenTelemetry JavaAgent / 多语言 SDK，纯原生 OTLP 协议上报。
2. **第三方信号与 PaaS 采集 (`data_collector`) 改造**：在 `data_collector` 内实现内置轻量分布式调度器（Redis/DB锁），彻底剥离 XXL-Job；保留各类 PaaS/中间件信号拉取并以 Push 模式推送到 VM-Insert / Collector。
3. **边缘计算集群 (Edge Collector) 编排**：提供轻量级 Helm 边缘采集配置（就近预聚合、采样、批处理、压缩，降低跨 VPC 出口流量）。

### 第二层：统一上报与流计算链路层 (Reporting & Ingestion Pipeline Layer)
1. **统一接入网关 (Ingress & TLS + OIDC Auth)**：公网/内网 OTLP 端点（gRPC `:4317` / HTTP `:4318`），集成 Keycloak / OIDC 跨域鉴权与流控。
2. **OTel 采集分发器 (`opentelemetry-agent-collector`) 二开沉淀**：
   - **Trace 流**：`Receiver -> Filter -> Retrospective Sampling Processor (内存滑动窗口环形缓冲) -> Multi-batch`；命中 Trace 输出到 ES，Span 拓扑流输出到 Kafka `omnitracing_trace_data`。
   - **Metric 流**：过滤与转换，输出至 VictoriaMetrics。
   - **Log 流**：结构化解析并关联 TraceId，输出至 VictoriaLogs。
3. **回溯采样协调器 (`coordinator`) 净化重构**：彻底删除过渡期 Pulsar 依赖与 Apollo 依赖，基于内存/Redis 管理全局分布式采样决策。
4. **实时拓扑计算 (`flink-cdc`) 管道**：消费 Kafka Trace/Span 流，实时计算服务依赖关系并写入 NebulaGraph。

### 第三层：多维存储矩阵与降采样层 (Storage Matrix & Retention Layer)
1. **存储底座搭建**：
   - 指标: VictoriaMetrics (支持长期存储降采样 Downsampling)
   - 日志: VictoriaLogs (LogSQL 原生适配)
   - 链路: Elasticsearch (ILM 索引生命周期管理)
   - 图库: NebulaGraph (服务拓扑图谱，统一 nGQL)
   - 状态: MySQL 8.0 (DDL 脚本标准化) + Redis 6.0+
2. **云原生 Helm 双 Profile 编排**：
   - `values-demo.yaml`：全单机版轻量组合，总内存开销 < 8GB。
   - `values-prod.yaml`：分布式 HA 集群组合（vm-cluster, vl-cluster, ES 集群, Nebula-Operator, Kafka 集群, Flink-CDC）。

### 第四层：告警治理与事件中心层 (Alert Governance & Management Layer)
1. **`alerthub` 核心重构**：移除 XXL-Job 改为 Spring `@Scheduled` + Redis 锁；彻底消除太湖 JWE 解密与反查 users 表黑逻辑。
2. **告警降噪与治理**：规则限流与抑止（Snooze）、日志告警智能规则聚类分析、MTTA/MTTR 指标闭环。
3. **通知渠道插件化 SPI (`NotificationChannelPlugin`)**：内置通用 Webhook（企微、飞书、钉钉、Slack、Discord）与 SMTP 邮件，支持外部扩展。
4. **CMDB 元数据插件化 SPI (`CmdbMetadataProvider`)**：默认对接 `project-manager`，支持对接外部企业 CMDB。

### 第五层：数据网关与数据服务层 (Data API Server & Data Center Layer)
1. **统一查询网关 (`data-api-server`) 重构**：
   - 剥离 Polaris/L5，改为 K8s 原生 Service DNS 寻址。
   - 提供 Metric, Trace, Log, Event 统一查询代理 (Query Proxies)。
   - 实现查询语义生成器 (Query Semantic -> Query Builder -> query router)，自动转换并路由到 PromQL、LogSQL、ES DSL。
2. **底层数据服务 (`observe-data-server`) 净化**：剥离 Apollo，转为 ConfigMap/Secret；移除 Pulsar 依赖。
3. **租户与元数据中心 (`project-manager`) 新建**：对应草图中的 `Meta Server`，维护 `Workspace/Project`、`App Registry`、`Metric Registry` 与错误码。

### 第六层：控制台与统一可视化应用层 (UI Console & Application Layer)
1. **UI Console 服务端 (`nightingale`)**：统一用户登录与 JWT 令牌签发，集成 Keycloak / OIDC / LDAP 等第三方身份体系。
2. **统一前端门户 (`frontend / n9eFe`)**：全景可观测视图（APM、Trace、Log、Alert、实时拓扑、监控看板）；图表与告警一键联动（Chart -> Alert 一键生成）。
3. **AI 智能体协议服务 (`mcp-server`)**：基于 Model Context Protocol 封装可观测 Tools 与 Resources，为 AI 运维助手赋能。

---

## 3. 架构决策记录清单 (ADR List)

- [ADR-0001: Replace Apollo Configuration Center with Kubernetes ConfigMap and Secret](docs/adr/0001-replace-apollo-with-k8s-configmap-and-secret.md)
- [ADR-0002: Service Discovery and Message Queue Standardization](docs/adr/0002-service-discovery-and-message-queue-standardization.md)
- [ADR-0003: Identity Federation and Token Architecture](docs/adr/0003-identity-federation-and-token-architecture.md)
- [ADR-0004: Pluggable SPI for Notification Channels and CMDB Metadata](docs/adr/0004-pluggable-spi-for-notification-and-cmdb.md)

---

## 4. 后续演进计划与关键特性备忘 (Future Roadmap & Backlog)

- [ ] **Kubernetes Operator 自动化管理 Sidecar 采集**：
  - **背景**：生产环境采集链路深度依赖 `otel-collector` 的 Sidecar 模式（与业务 Pod 紧密协同，负责就近缓冲、日志抓取、OTLP 本地接收）。
  - **演进规划**：社区版需提供或集成 Kubernetes Operator（OmniTracing Operator / 基于 OTel Operator 最佳实践），通过 Mutating Webhook 实现基于 Pod Annotation（如 `sidecar.omnitracing.io/inject: "true"`）的 **Sidecar 自动注入、配置动态同步与生命周期托管**，彻底避免业务侵入式修改 Deployment YAML。
- [ ] **VictoriaTracing 存储平滑演进路线**：评估从 Elasticsearch 平滑切换至 VictoriaTracing 的协议兼容与迁移工具。
- [ ] **AI Ops 自主排障 Agent 架构深度重构**：重新规划多智能体协同（告警感知、日志/链路聚类、代码上下文溯源）的根因定位 Agent。
- [ADR-0005: Dual-Mode Topology Stream Computing Architecture (Lightweight Processor & Enterprise Flink)](docs/adr/0005-dual-mode-topology-stream-computing-architecture.md)
