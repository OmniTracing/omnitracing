# Java 应用接入专属指南 (OpenTelemetry JavaAgent Guide)

本文档介绍如何在 Java (Spring Boot / Dubbo / Undertow / Tomcat 等) 应用程序中使用**社区官方纯净版 OpenTelemetry JavaAgent**，实现零代码侵入式的指标、链路与日志自动关联上报。

---

## 1. 获取官方标准 JavaAgent

OmniTracing 完全兼容官方社区原生 JavaAgent，直接从 GitHub Release 下载官方二进制包，无需任何私有魔改或定制编译：

```bash
# 下载最新稳定版 JavaAgent (以 v1.33.0 为例)
curl -L -O https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/latest/download/opentelemetry-javaagent.jar
```

---

## 2. 基础启动配置

JavaAgent 支持通过 **JVM 系统属性 (`-D`)** 或 **操作系统环境变量** 进行配置。在容器化与 Kubernetes 部署中，推荐使用环境变量。

### 常用核心参数对照表

| 配置项 (System Property) | 环境变量 (Environment Variable) | 默认值 / 推荐值 | 作用描述 |
| :--- | :--- | :--- | :--- |
| `otel.service.name` | `OTEL_SERVICE_NAME` | `unknown_service:java` | 应用服务唯一名称（必填） |
| `otel.exporter.otlp.endpoint` | `OTEL_EXPORTER_OTLP_ENDPOINT` | `http://omnitracing-collector:4317` | OTLP 采集接收端地址 |
| `otel.exporter.otlp.protocol` | `OTEL_EXPORTER_OTLP_PROTOCOL` | `grpc` | 上报协议 (`grpc` 或 `http/protobuf`) |
| `otel.traces.sampler` | `OTEL_TRACES_SAMPLER` | `parentbased_always_on` | 采样策略（建议由采集网关/回溯采样统一控制） |
| `otel.instrumentation.common.default-enabled` | `OTEL_INSTRUMENTATION_COMMON_DEFAULT_ENABLED` | `true` | 是否启用内置主流框架自动插桩 |
| `otel.logs.exporter` | `OTEL_LOGS_EXPORTER` | `otlp` | 日志导出协议（若仅采链路指标可设为 `none`） |
| `otel.metrics.exporter` | `OTEL_METRICS_EXPORTER` | `otlp` | 运行时指标（JVM/GC/线程池）导出协议 |
| `otel.resource.attributes` | `OTEL_RESOURCE_ATTRIBUTES` | `service.namespace=prod,service.instance.id=<POD_IP>` | **控制台对齐必填属性**：`service.namespace` 固定枚举（`uat` / `pre` / `grey` / `prod`，Lite 演示为 `demo`），`service.instance.id` 填 Pod IP（`status.podIP`）对齐 APM 实例 IP 筛选 |

---

## 3. 本地与单机启动示例

在启动 Java 进程时，通过 `-javaagent` 参数引入 jar 包：

```bash
java -javaagent:/opt/agents/opentelemetry-javaagent.jar \
     -Dotel.service.name=order-center \
     -Dotel.exporter.otlp.endpoint=http://127.0.0.1:4317 \
     -Dotel.exporter.otlp.protocol=grpc \
     -Dotel.resource.attributes=deployment.environment=staging,service.version=1.0.0 \
     -jar order-center.jar
```

---

## 4. 双模式部署最佳实践：Lite 直报 vs 生产 Sidecar 异步卸载

OmniTracing 严格区分 **Lite（轻量/本地演示）** 与 **生产（高吞吐抗背压）** 两种采集拓扑：

| 维度 | Lite 模式（POC / 本地开发 / 低流量） | 生产模式（高并发 / 严格 SLA） |
| :--- | :--- | :--- |
| **Helm 配置** | `telemetry.mode: lite`（`values-demo.yaml`） | `telemetry.mode: production`（`values-prod.yaml`） |
| **Pod 内 Sidecar** | **无需 Sidecar**，直接 OTLP RPC 上报远端 Gateway/Collector | Pod 内注入 `otelcol-omni-agent` Sidecar（`127.0.0.1:4317`） |
| **Logs 上报方式** | `OTEL_LOGS_EXPORTER=otlp`（OTLP gRPC/HTTP 直推） | `OTEL_LOGS_EXPORTER=experimental-otlp/stdout` 输出标准 OTLP JSON → 启动脚本重定向至共享卷 `/data/log/shared-logs/app.log` + `logrotate` 滚动 → Sidecar `filelog/json_stdout` + `otlpjson` 解析 → `kafka/log`（`otlp_proto` + `snappy` + `file_storage` 持久化发送队列） |
| **Traces / Metrics** | OTLP 直推 | 本机 loopback OTLP → Sidecar 执行 `retroactive_sampling`（分布式回溯采样）与 `file_storage` 断网续传队列 |
| **优势** | 部署极简、零额外 Sidecar 资源开销 | 应用零网络阻塞、日志异步落盘防丢、支持断点续传（`tailing_offset`）与反压缓冲 |

### 方案 A：Lite 模式 — InitContainer 挂载 JavaAgent + OTLP 直报

无需在业务 Pod 内注入 Sidecar，通过 InitContainer 将社区原生 JavaAgent 复制到共享 `emptyDir` 卷并直接 OTLP RPC 上报：

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: order-center
  namespace: default
spec:
  replicas: 2
  template:
    metadata:
      labels:
        app: order-center
    spec:
      initContainers:
        - name: otel-agent-init
          image: ghcr.io/open-telemetry/opentelemetry-java-instrumentation/agent:1.33.0
          command: ["cp", "/javaagent.jar", "/shared-agent/opentelemetry-javaagent.jar"]
          volumeMounts:
            - name: agent-volume
              mountPath: /shared-agent
      containers:
        - name: order-center
          image: mycompany/order-center:1.0.0
          env:
            - name: JAVA_TOOL_OPTIONS
              value: "-javaagent:/shared-agent/opentelemetry-javaagent.jar"
            - name: OTEL_SERVICE_NAME
              value: "order-center"
            - name: OTEL_EXPORTER_OTLP_ENDPOINT
              value: "http://otelcol-omni-gateway.omnitracing.svc.cluster.local:4317"
            - name: OTEL_EXPORTER_OTLP_PROTOCOL
              value: "grpc"
            - name: OTEL_LOGS_EXPORTER
              value: "otlp"
            - name: OTEL_RESOURCE_ATTRIBUTES
              value: "service.namespace=demo,deployment.environment=demo,service.instance.id=$(POD_IP),k8s.pod.name=$(POD_NAME)"
            - name: POD_IP
              valueFrom:
                fieldRef:
                  fieldPath: status.podIP
            - name: POD_NAME
              valueFrom:
                fieldRef:
                  fieldPath: metadata.name
          volumeMounts:
            - name: agent-volume
              mountPath: /shared-agent
      volumes:
        - name: agent-volume
          emptyDir: {}
```

### 方案 B：生产模式 — `experimental-otlp/stdout` + `logrotate` + Sidecar Collector (`filelog` → `otlpjson` → `kafka`)

生产环境建议采用**日志本地异步卸载**，彻底避免高流量日志阻塞业务 JVM 线程：

1. **应用容器**：启动脚本 `entrypoint.sh` 校验并注入固定环境枚举（`uat` / `pre` / `grey` / `prod`）到 `service.namespace`（同步写入 `deployment.environment`），并采集 Pod IP（优先 K8s Downward API `status.podIP`，兜底容器主网卡 IP）写入 `service.instance.id`；同时设置 `OTEL_LOGS_EXPORTER=experimental-otlp/stdout`，将标准 OTLP `LogRecord` JSON（含 `resourceLogs`）重定向至共享 `emptyDir` 卷（`/data/log/shared-logs/app.log`），由标准 `logrotate`（`copytruncate` 模式）按大小滚动清理。
2. **Sidecar Collector（`otelcol-omni-agent`）**：
   - `filelog/json_stdout` 监听 `/data/log/shared-logs/app.log`（`file_storage/tailing_offset` 记录消费偏移量），过滤仅保留含 `resourceLogs` 的标准 OTLP JSON 行；
   - `otlpjson` Connector 将原始 JSON 行还原为原生 OTLP Logs，汇入 `logs` Pipeline；
   - `kafka/log` Exporter 以 `otlp_proto` + `snappy` 压缩批量写入 Kafka，并通过 `file_storage/send_queue` 持久化发送队列抗下游抖动；
   - `traces` 与 `metrics` 通过 `127.0.0.1:4317` 进入 Sidecar，分别执行分布式回溯采样（`retroactive_sampling`）与持久化队列上报。

完整可直接复用的生产资产已内置在仓库中：
- Helm 生产配置与 ConfigMap 模板：`deploy/helm/omnitracing/values-prod.yaml`、`deploy/helm/omnitracing/templates/app-sidecar-configmap.yaml`
- 业务容器启动脚本与 `logrotate` 配置：`deploy/production/sidecar-log-pipeline/entrypoint.sh`、`deploy/production/sidecar-log-pipeline/logrotate.conf`
- 完整 Sidecar Pod 部署示例：`deploy/production/sidecar-log-pipeline/deployment-example.yaml`

---

## 5. 日志与 Trace 关联 (Logback MDC 自动透传)

官方社区 JavaAgent **原生支持**各大日志框架（Logback, Log4j2, java.util.logging）。当请求经过任何被插桩的 HTTP/RPC 入口时，Agent 会自动将当前上下文的 `trace_id` 和 `span_id` 注入到 MDC 中。

在 `logback.xml` 中直接引用 `%X{trace_id}` 和 `%X{span_id}` 即可：

```xml
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} [traceId=%X{trace_id:-} spanId=%X{span_id:-}] - %msg%n</pattern>
        </encoder>
    </appender>

    <root level="INFO">
        <appender-ref ref="STDOUT" />
    </root>
</configuration>
```

---

## 6. 高性能优化与按需裁剪 (Tuning)

在大规模高并发生产环境中，可通过以下参数关闭不需要的框架插桩以最小化 CPU 与内存损耗：

```bash
# 关闭不必要的插件以节省内存和降低开销
-Dotel.instrumentation.quartz.enabled=false \
-Dotel.instrumentation.kafka.enabled=true \
-Dotel.instrumentation.spring-webmvc.enabled=true \
-Dotel.instrumentation.jdbc.enabled=true \
# 调整 Span 批量导出队列大小
-Dotel.bsp.schedule.delay=1000 \
-Dotel.bsp.max.queue.size=4096 \
-Dotel.bsp.max.export.batch.size=1024
```
