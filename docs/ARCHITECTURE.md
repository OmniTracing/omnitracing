# OmniTracing 系统架构与云原生部署设计文档

本文档详细描述 **OmniTracing** 一站式可观测平台的端到端逻辑架构、数据流水线以及 Kubernetes / Helm 双 Profile 部署架构。

---

## 1. 系统逻辑架构图 (System Architecture)

```mermaid
flowchart TB
    subgraph ClientLayer["接入层 (Client & Entrypoint)"]
        Browser["Web 浏览器 / 用户终端"]
        SDK["应用客户端 (OTel JavaAgent / Go / Python / Node SDK)"]
        AIAssistant["AI 助手 / 运维 Copilot (Cursor / Antigravity / Claude)"]
    end

    subgraph GatewayLayer["统一网关与协议转换层 (Ingress & Gateway)"]
        Ingress["K8s Ingress / Nginx 反向代理网关\n(:80 / :443)"]
        OTLPEndpoint["OTLP Ingestion Endpoint\n(gRPC :4317 / HTTP :4318)"]
        MCPEndpoint["Model Context Protocol Endpoint\n(MCP Stdio / SSE)"]
    end

    subgraph ControlPlane["核心控制平面与业务微服务群 (Control Plane)"]
        WebConsole["web-console\n(React / Vite / Nginx)"]
        UIConsole["ui-console\n(Nightingale 核心服务端)"]
        DataApiServer["data-api-server\n(统一查询网关 + Streamable HTTP MCP)"]
        ObserveDataServer["observe-data-server\n(多维底层数据服务)"]
        AlertHub["alerthub\n(告警聚合、降噪与分发中枢)"]
        ObservationAI["observation-ai\n(AI Ops 会话管理)"]
        DataCollector["data-collector\n(第三方信号采集 / 内置轻量调度器)"]
        Coordinator["coordinator\n(回溯采样协调控制器 / Redis Pub/Sub)"]
    end

    subgraph DataPipeline["数据流转与实时计算流水线 (Data Pipeline)"]
        Collector["opentelemetry-agent-collector\n(定制环形缓冲与回溯采样处理器)"]
        Kafka["Apache Kafka 消息集群\n(Event / Sampled Trace IDs / Alerts)"]
        FlinkCDC["flink-cdc 拓扑实时计算引擎\n(动态服务拓扑与调用关系提取)"]
    end

    subgraph StorageMatrix["多维统一存储引擎矩阵 (Storage Matrix)"]
        VM["VictoriaMetrics\n(指标时序数据库 TSDB)"]
        VL["VictoriaLogs\n(高性能低成本日志引擎)"]
        ES["Elasticsearch\n(分布式链路追踪存储 Trace Store)"]
        Nebula["NebulaGraph\n(分布式图数据库 - 服务拓扑图谱)"]
        MySQL["MySQL 8.0+\n(租户、看板、规则、事件关系元数据)"]
        Redis["Redis 6.0+\n(全局缓存、分布式锁、会话状态)"]
    end

    %% Client flows
    Browser --> Ingress
    AIAssistant --> MCPEndpoint --> DataApiServer
    SDK --> OTLPEndpoint --> Collector

    %% Ingress routing
    Ingress -- "/" --> WebConsole
    Ingress -- "/api" --> UIConsole
    Ingress -- "/mcp" --> DataApiServer
    Ingress -- "/grafana" --> Grafana
    Ingress -- "/jaeger" --> JaegerQuery

    %% Internal service orchestration
    WebConsole <--> UIConsole
    WebConsole <--> DataApiServer
    DataApiServer --> ObserveDataServer
    DataApiServer --> AlertHub
    DataCollector --> VM

    %% Sampling & Pipeline flows
    Collector -- "1. 周期异常上报 / 协调请求" --> Coordinator
    Coordinator -- "2. 回溯采样判定决策" --> Collector
    Collector -- "指标流写入" --> VM
    Collector -- "日志流写入" --> VL
    Collector -- "采样命中的完整 Trace" --> ES
    Collector -- "Span 拓扑事件流" --> Kafka

    Kafka --> FlinkCDC --> Nebula
    Kafka --> ObserveDataServer
    Kafka --> AlertHub

    %% Storage connections
    ObserveDataServer --> VM
    ObserveDataServer --> VL
    ObserveDataServer --> ES
    ObserveDataServer --> Nebula
    AlertHub --> MySQL
    AlertHub --> Redis
    AlertHub --> Kafka
    DataCollector --> Redis
    Coordinator --> Redis
```

---

## 2. 云原生 Kubernetes / Helm 部署架构图 (Deployment Architecture)

```mermaid
flowchart TD
    subgraph K8sCluster["Kubernetes Cluster (Namespace: omnitracing)"]
        
        subgraph IngressController["入口流量管理"]
            K8sIngress["Ingress Controller (Nginx / Envoy)\nTLS 证书终结 & 统一路径分发"]
        end

        subgraph StatelessPods["无状态核心工作负载 (Deployments)"]
            WebConsolePod["web-console (Deployment)"]
            UIConsolePod["ui-console (Deployment)"]
            DataApiPod["data-api-server (Deployment + /mcp)"]
            DataServerPod["observe-data-server (Deployment)"]
            AlertHubPod["alerthub (Deployment)"]
            CollectorPod["otelcol-omni-agent / gateway (Deployment)"]
            CoordinatorPod["coordinator (Deployment)"]
            DataCollectorPod["data-collector (Deployment)"]
            ObservationAIPod["observation-ai (Deployment)"]
        end

        subgraph ConfigAndSecret["配置与安全治理"]
            ConfigMaps["Kubernetes ConfigMaps\n(各服务 application.yml 挂载卷)"]
            Secrets["Kubernetes Secrets\n(DB账密、API Token、证书密钥环境变量)"]
        end

        subgraph StatefulLayer["有状态基础存储层 (StatefulSets & Operators)"]
            subgraph DemoProfile["values-demo.yaml (极简单机版 < 8GB RAM)"]
                VMSingle["VictoriaMetrics Single (Pod)"]
                VLSingle["VictoriaLogs Single (Pod)"]
                ESSingle["Elasticsearch Single-Node (Pod)"]
                NebulaSingle["NebulaGraph All-in-One (Pod)"]
                EmbeddedKafka["Kafka (单副本 KRaft 模式)"]
                MySQLSingle["MySQL 8.0 (StatefulSet)"]
                RedisSingle["Redis (StatefulSet)"]
            end

            subgraph ProdProfile["values-prod.yaml (生产高可用集群版)"]
                VMCluster["vm-cluster (vmstorage + vmselect + vminsert)"]
                VLCluster["vl-cluster (vlstorage + vlselect + vlinsert)"]
                ESCluster["Elasticsearch HA Cluster (Master + Data Nodes)"]
                NebulaCluster["NebulaGraph Cluster (Metad + Storaged + Graphd)"]
                KafkaHA["Kafka HA Cluster (多副本分区)"]
                FlinkCDCOp["Flink-CDC 算子集群 (JobManager + TaskManager)"]
                ExternalStorage["[可选] 外接企业已有的托管 DB / 云原生存储"]
            end
        end

        ConfigMaps -. 挂载为配置文件卷 .-> StatelessPods
        Secrets -. 注入环境变量 .-> StatelessPods

        K8sIngress --> WebConsolePod
        K8sIngress --> UIConsolePod
        K8sIngress --> DataApiPod
    end
```

---

## 3. 部署规格与资源模型 (Workload Profiles)

| 组件类别 | 组件名称 | Demo Profile (体验版) | Prod Profile (生产版) | 协议与端口 |
| :--- | :--- | :--- | :--- | :--- |
| **前端门户** | `web-console` | 1 副本, 实测 ~8Mi | 2+ 副本, 0.5 CPU / 512MB | HTTP: 80 |
| **控制台服务** | `ui-console` | 1 副本, 实测 ~31Mi | 2+ 副本, 1 CPU / 1GB | HTTP: 17000 |
| **统一查询网关/MCP** | `data-api-server` | 1 副本, 实测 ~179Mi | 2+ 副本, 1 CPU / 1GB | HTTP: 8080 (`/mcp`) |
| **数据后端服务** | `observe-data-server` | 1 副本, 实测 ~268Mi | 2+ 副本, 2 CPU / 2GB | HTTP: 8080 |
| **AI 诊断服务** | `observation-ai` | 1 副本, 实测 ~226Mi | 2+ 副本, 1 CPU / 1GB | HTTP: 8080 |
| **统一告警中心** | `alerthub` | 1 副本, 实测 ~253Mi | 2+ 副本, 2 CPU / 2GB | HTTP: 8080 |
| **第三方采集服务** | `data-collector` | 1 副本, 实测 ~237Mi | 2+ 副本, 1 CPU / 1GB | HTTP: 8080 |
| **采样协调器** | `coordinator` | 1 副本, 实测 ~13Mi | 2+ 副本, 0.5 CPU / 512MB | gRPC: 9000, HTTP: 8000 |
| **OTel 采集器** | `otelcol-omni-gateway/agent` | 1+1 副本, 实测 ~22Mi/25Mi | DaemonSet / 多副本 | OTLP: 4317/4318 |
| **指标引擎** | VictoriaMetrics | `victoria-metrics-single` | `victoria-metrics-cluster` | HTTP: 8428 |
| **日志引擎** | VictoriaLogs | `victoria-logs-single` | `victoria-logs-cluster` | HTTP: 9428 |
| **链路引擎** | Elasticsearch | 单节点 (1 CPU / 1.5GB) | 分布式多节点 (8+ CPU / 16GB+) | HTTP: 9200 |
| **图拓扑引擎** | NebulaGraph | 单节点容器 | Nebula Operator 集群版 | nGQL: 9669 |
| **流处理与事件** | Apache Kafka | 单副本 KRaft (1 CPU / 1GB) | 3 副本分布式集群 | TCP: 9092 |

---

## 4. 采集侧 Sidecar 架构与 Kubernetes Operator 演进设计

在生产环境的高吞吐微服务架构中，指标、日志与 Trace 的就近采集深度依赖 **Sidecar 模式**：

```mermaid
flowchart LR
    subgraph AppPod["业务应用 Pod (Kubernetes)"]
        subgraph AppContainer["应用主容器"]
            App["业务微服务\n(Java / Go / Python / Node)"]
            SDK["OTel SDK / JavaAgent"]
            App -->|OTLP localhost:4317| CollectorSidecar
            App -.->|共享临时日志卷 /var/log| SharedVolume[(EmptyDir Volume)]
        end
        subgraph SidecarContainer["采集 Sidecar 容器"]
            CollectorSidecar["otel-collector (Sidecar)\n内存环形缓冲 / 就近聚合 / 日志采集"]
            SharedVolume -.-> CollectorSidecar
        end
    end

    subgraph OperatorControl["Kubernetes 控制平面"]
        OmniOperator["OmniTracing Operator / OTel Operator\n(Mutating Webhook + CRD)"]
        OmniOperator -.->|1. 监听 Pod 标注\nsidecar.omnitracing.io/inject: true| AppPod
        OmniOperator -.->|2. 自动注入 Sidecar 容器与配置卷| SidecarContainer
    end

    CollectorSidecar -->|批处理压缩压缩传输| CentralGateway["公网 / IDC 统一接入网关 Ingress"]
```

### 社区版 Operator 核心价值：
1. **零侵入自动注入**：业务方仅需在 Deployment 加上注解 `sidecar.omnitracing.io/inject: "true"`，无需手动配置复杂的 Collector 容器参数。
2. **统一配置下发**：通过 CRD（如 `OpenTelemetryCollector`）统一管理 Sidecar 的采集配置，自动分发更新，免去逐个业务 Pod 重启或手动改写 YAML 的运维负担。

---

## 5. 链路存储 Elasticsearch Mapping 调优与 Rollover 滚动策略

OmniTracing 默认关闭 Jaeger 内置模板自动创建（`--es.create-index-templates=false`），改为通过 composable `_index_template` + ILM Rollover 管理链路索引生命周期（详见 [ADR 0006](adr/0006-elasticsearch-trace-mapping-and-rollover-strategy.md)）。

```mermaid
flowchart LR
    Ingester["jaeger-ingester\n(--es.use-aliases=true)"] --> WriteAlias["jaeger-span-write\n(is_write_index: true)"]
    WriteAlias --> ActiveIdx["jaeger-span-000001\n(Hot: rollover max_size/max_age)"]
    ActiveIdx -- "Rollover" --> NextIdx["jaeger-span-000002..N\n(Warm: forcemerge max_num_segments=1)"]
    NextIdx -- "min_age" --> Delete["Delete Phase\n(过期清理)"]

    ActiveIdx --> ReadAlias["jaeger-span-read"]
    NextIdx --> ReadAlias
    LegacyIdx["历史按日索引 jaeger-span-20*\n(迁移平滑挂载)"] -.-> ReadAlias

    ReadAlias --> JaegerQuery["jaeger-query\n(--es.use-aliases=true)"]
    ReadAlias --> UIConsole["ui-console\n(jaeger-span-read)"]
    ReadAlias --> ObserveData["observe-data-server\n(ELASTICSEARCH_TRACE_INDEX=jaeger-span-read)"]
```

| 策略项 | Demo 默认值 | 生产建议值 | 对应文件 / 参数 |
| :--- | :--- | :--- | :--- |
| **`eager_global_ordinals`** | `traceID` / `operationName` / `process.serviceName` 开启；`spanID` / `parentSpanID` / `references.*` 保持关闭 | 同左（仅对高频 `terms` 聚合字段空间换时间） | [jaeger-span-index-template.json](../deploy/helm/omnitracing/files/elasticsearch/jaeger-span-index-template.json) |
| **`tags.value.ignore_above`** | `1024`（官方默认 `256`） | `1024`（如开启 `tags-as-fields`，需同步放宽 `tag.*`） | [jaeger-span-index-template.json](../deploy/helm/omnitracing/files/elasticsearch/jaeger-span-index-template.json) |
| **Rollover / ILM** | `max_size: 512mb`, `max_age: 1d`, `retention: 3d`, `warm forcemerge: 1` | `max_size: 30gb–50gb`, `max_age: 1d`, `retention: 7d–14d` | [jaeger-span-ilm-policy.json](../deploy/helm/omnitracing/files/elasticsearch/jaeger-span-ilm-policy.json) |
| **服务索引模板** | `jaeger-service-write` / `jaeger-service-read` → `jaeger-service-000001` | 同左（复用 `jaeger-span-ilm-policy`） | [jaeger-service-index-template.json](../deploy/helm/omnitracing/files/elasticsearch/jaeger-service-index-template.json) |
| **幂等初始化脚本** | 自动清理冲突 legacy 模板、创建 `*-000001` 并挂载历史 `*-20*` 索引 | 通过 `ES_URL` / `ES_NUM_SHARDS` / `ES_NUM_REPLICAS` / `ES_ROLLOVER_MAX_SIZE` 覆盖 | [init-es-jaeger-rollover.sh](../deploy/helm/omnitracing/scripts/init-es-jaeger-rollover.sh) |
