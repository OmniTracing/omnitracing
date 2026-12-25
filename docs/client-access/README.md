# OmniTracing 客户端无侵入接入指南 (Client Instrumentation Guide)

本文档面向业务开发者与系统运维人员，说明如何使用**社区官方原生、未分叉的标准 OpenTelemetry Agent 与多语言 SDK** 将应用程序的可观测数据（Traces、Metrics、Logs）无侵入地上报至 **OmniTracing** 平台。

---

## 核心设计原则

1. **纯净标准社区 SDK/Agent**：坚决不维护定制分叉（Fork）版本，业务应用可直接使用 OpenTelemetry 官方发布的预编译二进制包或标准包。
2. **标准 OTLP 协议**：支持原生 OpenTelemetry Protocol（gRPC `:4317` 与 HTTP/protobuf `:4318`），兼容业内所有主流可观测生态。
3. **零代码侵入（Zero Code Modification）**：以 Java 字节码注入（JavaAgent）与容器挂载为主，无须修改业务业务逻辑代码。

---

## 接入端点速查表 (Endpoint Quick Reference)

| 协议 | 端口 | 路径 | 适用场景 |
| :--- | :--- | :--- | :--- |
| **OTLP / gRPC** | `4317` | `/` | 默认推荐，高性能二进制传输，适合内网长连接微服务 |
| **OTLP / HTTP (Protobuf)** | `4318` | `/v1/traces`, `/v1/metrics`, `/v1/logs` | 适合云原生边缘节点、Serverless、跨网络边界或受防火墙限制场景 |

> 在 Kubernetes 集群内部，默认采集器服务地址为：  
> `http://omnitracing-collector.omnitracing.svc.cluster.local:4317`

---

## 多语言接入指引

### 1. Java 应用（无侵入 JavaAgent）

无需修改代码，只需在 JVM 启动参数中挂载官方预编译的 `opentelemetry-javaagent.jar`。

详细使用说明与高级调优参数请参考：
👉 [Java 应用接入专属指南 (opentelemetry-javaagent-guide.md)](./opentelemetry-javaagent-guide.md)

**快速启动命令：**
```bash
java -javaagent:/path/to/opentelemetry-javaagent.jar \
     -Dotel.service.name=order-service \
     -Dotel.exporter.otlp.endpoint=http://omnitracing-collector:4317 \
     -Dotel.exporter.otlp.protocol=grpc \
     -jar order-service.jar
```

---

### 2. Go 应用（标准 OpenTelemetry Go SDK）

在 Go 服务入口处初始化标准 OTLP Exporter：

```go
package main

import (
	"context"
	"log"

	"go.opentelemetry.io/otel"
	"go.opentelemetry.io/otel/exporters/otlp/otlptrace/otlptracegrpc"
	"go.opentelemetry.io/otel/sdk/resource"
	sdktrace "go.opentelemetry.io/otel/sdk/trace"
	semconv "go.opentelemetry.io/otel/semconv/v1.24.0"
	"google.golang.org/grpc"
	"google.golang.org/grpc/credentials/insecure"
)

func initTracer(ctx context.Context) (*sdktrace.TracerProvider, error) {
	exporter, err := otlptracegrpc.New(ctx,
		otlptracegrpc.WithInsecure(),
		otlptracegrpc.WithEndpoint("omnitracing-collector:4317"),
		otlptracegrpc.WithDialOption(grpc.WithTransportCredentials(insecure.NewCredentials())),
	)
	if err != nil {
		return nil, err
	}

	res, err := resource.New(ctx,
		resource.WithAttributes(
			semconv.ServiceNameKey.String("user-service-go"),
			semconv.DeploymentEnvironmentKey.String("production"),
		),
	)
	if err != nil {
		return nil, err
	}

	tp := sdktrace.NewTracerProvider(
		sdktrace.WithSampler(sdktrace.AlwaysSample()),
		sdktrace.WithBatcher(exporter),
		sdktrace.WithResource(res),
	)
	otel.SetTracerProvider(tp)
	return tp, nil
}
```

---

### 3. Python 应用（自动插桩模式）

安装官方自动化插桩工具包：
```bash
pip install opentelemetry-distro \
            opentelemetry-exporter-otlp
opentelemetry-bootstrap -a install
```

使用 `opentelemetry-instrument` 命令直接启动，零代码改动：
```bash
export OTEL_SERVICE_NAME="payment-service-py"
export OTEL_EXPORTER_OTLP_ENDPOINT="http://omnitracing-collector:4317"
export OTEL_EXPORTER_OTLP_PROTOCOL="grpc"

opentelemetry-instrument uvicorn app.main:app --host 0.0.0.0 --port 8000
```

---

### 4. Node.js 应用

安装社区标准 SDK：
```bash
npm install @opentelemetry/sdk-node \
            @opentelemetry/auto-instrumentations-node \
            @opentelemetry/exporter-trace-otlp-grpc
```

创建 `tracer.js` 作为启动脚本前置加载：
```javascript
const { NodeSDK } = require('@opentelemetry/sdk-node');
const { getNodeAutoInstrumentations } = require('@opentelemetry/auto-instrumentations-node');
const { OTLPTraceExporter } = require('@opentelemetry/exporter-trace-otlp-grpc');

const sdk = new NodeSDK({
  serviceName: 'frontend-bff-node',
  traceExporter: new OTLPTraceExporter({
    url: 'http://omnitracing-collector:4317',
  }),
  instrumentations: [getNodeAutoInstrumentations()],
});

sdk.start();
```

启动命令：
```bash
node -r ./tracer.js server.js
```

---

## 常见问题与排错 (FAQ)

1. **上报失败或网络连通超时？**
   - 检查 Pod 之间是否能够正常解析 `omnitracing-collector` 域名，并执行 `nc -zv omnitracing-collector 4317` 测试端口可达性。
2. **需要自定义元数据（如租户、集群、组织）？**
   - 通过标准环境变量 `OTEL_RESOURCE_ATTRIBUTES` 注入：
     ```bash
     OTEL_RESOURCE_ATTRIBUTES="service.name=my-app,deployment.environment=prod,tenant.id=workspace-01"
     ```
