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

## 4. Kubernetes 生产部署最佳实践

### 方案 A：通过 InitContainer 共享卷挂载（推荐）

通过 InitContainer 将社区原生 JavaAgent 复制到共享的 `emptyDir` 存储卷中，业务主容器挂载并启动：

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
              value: "http://omnitracing-collector.omnitracing.svc.cluster.local:4317"
            - name: OTEL_EXPORTER_OTLP_PROTOCOL
              value: "grpc"
            - name: OTEL_RESOURCE_ATTRIBUTES
              value: "k8s.namespace.name=$(POD_NAMESPACE),k8s.pod.name=$(POD_NAME)"
            - name: POD_NAMESPACE
              valueFrom:
                fieldRef:
                  fieldPath: metadata.namespace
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
