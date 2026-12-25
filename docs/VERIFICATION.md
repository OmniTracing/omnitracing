# OmniTracing 质量验证体系（`braces v1.1.0`）

本仓库基于 `braces v1.1.0` 构建了三层确定性质量验证体系：

1. **静态棘轮门禁（Static Ratchet）**：`braces gate`（74 条内置规则、基线棘轮、防测试跳过与断言下降）。
2. **原生 TLA+ / TLC 形式化验证（Formal Verification）**：覆盖核心分布式协议与状态机，包含 `smoke` / `deep` 模型、`-coverage 1` 反空洞检查、负向不变量测试与 JSONL 执行迹精化验证。
3. **差分突变测试（Diff-Scoped Mutation Testing）**：通过 `braces mutate` Unix 协议接入 `gremlins`（Go）、`PITest`（Java）、`Stryker`（TS/JS），支持 `blind-tdd` 角色下的公开符号投影脱敏。

---

## 1. TLA+ / TLC 形式化验证

### 安装 TLC 工具链
```bash
bash scripts/formal/install-tlc.sh
```
脚本会将 `tla2tools.jar`（`v1.8.0`）幂等下载到 `.braces/tools/tla2tools.jar`（`braces formal` 自动发现路径）。

### 规范目录结构（`specs/`）
- `specs/CoordinatorSampling.tla`（D-01 分布式回溯尾采样 + Redis Pub/Sub `coordinator:sampled-trace-ids`）
  - 模型配置：`specs/CoordinatorSampling.cfg`（`smoke`: 2 traces）、`specs/CoordinatorSampling.deep.cfg`（`deep`: 3 traces）
  - 负向用例：`specs/tests/CoordinatorSampling_neg_unsampled_flush.cfg`（验证未发布 trace 被 flush 时精确命中 `FlushedImpliesPublished`）
  - 执行迹：`specs/traces/CoordinatorSampling_valid.jsonl`
- `specs/AlertIncidentLifecycle.tla`（AlertHub 故障生命周期状态机：`idle -> triggered -> processing -> closed` 与静默/认领/恢复约束）
  - 模型配置：`specs/AlertIncidentLifecycle.cfg`（`smoke`: `MaxAlerts = 2`）、`specs/AlertIncidentLifecycle.deep.cfg`（`deep`: `MaxAlerts = 4`）
  - 负向用例：`specs/tests/AlertIncidentLifecycle_neg_closed_snooze.cfg`（验证静默状态下直接关闭精确命中 `ClosedNotSnoozed`）
  - 执行迹：`specs/traces/AlertIncidentLifecycle_valid.jsonl`

### 常用命令
```bash
braces formal inspect
braces formal check --profile smoke
braces formal check --profile deep
braces formal test
braces formal verify-traces --spec CoordinatorSampling --traces specs/traces/CoordinatorSampling_valid.jsonl
braces formal verify-traces --spec AlertIncidentLifecycle --traces specs/traces/AlertIncidentLifecycle_valid.jsonl
```

---

## 2. 突变测试（`braces mutate` + `gremlins`）

### 安装 Go 突变引擎
```bash
go install github.com/go-gremlins/gremlins/cmd/gremlins@v0.9.2
```

### 运行 Go 包突变测试并导入报告
```bash
python3 scripts/mutate/run-diff-mutants.py \
  --target server/coordinator/internal/process \
  --out .braces/reports/coordinator-process-mutants.jsonl

braces mutate import-report \
  --report .braces/reports/coordinator-process-mutants.jsonl \
  --format braces-jsonl \
  --min-kill-ratio 0.85
```

### Unix 协议差分突变（配合 `braces mutate diff`）
[run-diff-mutants.py](../scripts/mutate/run-diff-mutants.py) 同时支持 `braces mutate diff` 注入的环境变量 `BRACES_MUTATE_CHANGED_FILES` 与 `BRACES_MUTATE_OUT_DIR`，自动定位变更 `.go` 文件所属模块并输出标准 `braces-jsonl`：
```bash
# 仅针对当前 diff 运行突变门禁
braces mutate diff --diff-file changes.diff

# blind-tdd 视角（幸存与未覆盖突变按公开符号桶聚合，不泄露行号与算子）
BRACES_SANDBOX_ROLE=blind-tdd braces mutate diff --diff-file changes.diff
```

### Java（PITest）与 TypeScript（Stryker）导入示例
```bash
# Java (alerthub / observe-data-server / data-api-server 等)
braces mutate import-report --report target/pit-reports/mutations.xml --format pitest-xml --min-kill-ratio 0.85

# TypeScript (web/console)
braces mutate import-report --report reports/mutation/mutation.json --format stryker-json --min-kill-ratio 0.85
```

---

## 3. 在 `braces.toml` 中启用配置片段

因 `braces.toml` 受 `braces` pre-tool 保护，请按需在本地将其追加至 `braces.toml` 末尾：

```toml
[mutation]
command = ["python3", "scripts/mutate/run-diff-mutants.py"]
report_format = "braces-jsonl"
min_kill_ratio = 0.85
timeout_secs = 180
idle_timeout_secs = 90

[formal]
spec_dirs = ["specs"]
default_profile = "smoke"
require_action_coverage = true
timeout_secs = 120
idle_timeout_secs = 60
```

---

## 4. 端到端 E2E 功能完备性验证（官方 OpenTelemetry Demo v2.0.2）

为避免纯 mock/合成数据掩盖真实采集与存储链路问题，仓库内置了面向官方 **OpenTelemetry Demo (Astronomy Shop `v2.0.2`)** 的轻量级多语言微服务集群与自动化 E2E 校验套件，覆盖 **指标 / 链路 / 日志 / 元数据编译 / MCP / 告警中心 / 控制面健康** 全链路闭环。

### 架构与资源开销（本地 Rancher Desktop K8s 实测）
清单 [deploy/e2e/otel-demo.yaml](../deploy/e2e/otel-demo.yaml) 部署在独立命名空间 `otel-demo`，共 6 个官方多语言 `linux/arm64` 微服务，统一通过 OTLP/gRPC 写入 `otelcol-omni-agent.omnitracing.svc.cluster.local:4317`：
- `frontend`（Node.js / Next.js 15，HTTP `:8080`，`97 MiB`）：调用 `product-catalog` / `recommendation` / `currency` / `ad` 形成多跳分布式链路。
- `product-catalog`（Go，gRPC `:3550`，`11 MiB`）：挂载内置 `product-catalog-data` ConfigMap（6 个官方商品）。
- `recommendation`（Python，gRPC `:9001`，`51 MiB`）：调用 `product-catalog` 形成 3 跳链路。
- `currency`（C++，gRPC `:7001`，`6 MiB`）：货币换算服务。
- `ad`（Java 21 + `opentelemetry-javaagent 2.13.3`，gRPC `:9555`，`241 MiB`）：上报真实 JVM 指标（`51` 条序列）、gRPC Trace 与结构化日志。
- `payment`（Node.js，gRPC `:50051`，`63 MiB`）：支付服务。

合计仅约 **469 MiB 内存 / 34m CPU**（整节点实测 `6284 MiB / 79%`、`499m / 12%`）。

### 一键运行与清理
```bash
# 仅运行 E2E（已部署 otel-demo 时）
bash scripts/e2e/run.sh

# 首次部署并运行
bash scripts/e2e/run.sh --deploy

# 运行后清理 otel-demo 命名空间
bash scripts/e2e/run.sh --cleanup
```

### 8 组自动化验证项（[run-otel-demo-e2e.py](../scripts/e2e/run-otel-demo-e2e.py)，零第三方依赖）
| 套件 | 校验内容 | 最新实测结果 |
| :--- | :--- | :--- |
| `cluster_readiness` | `omnitracing` (22/22) 与 `otel-demo` (6/6) Deployment 就绪 | `PASS` (`134 ms`) |
| `otel_demo_traffic` | 5 轮 × 6 个 `frontend` 接口真实流量（含 3 跳调用） | `PASS` (`9558 ms`) |
| `traces_e2e` | Jaeger Query 多跳 Trace（`3 svcs, 17 spans`）、`ui-console` 与 `observe-data-server` 链路接口 | `PASS` (`550 ms`) |
| `metrics_e2e` | VictoriaMetrics `service_name` 标签转换（5 个 Demo 服务、`ad` JVM 51 序列）、14 组系统指标、PromQL 编译与查询 | `PASS` (`104 ms`) |
| `logs_e2e` | VictoriaLogs（`ad`/`currency`/`recommendation` 20 条）与 `observe-data-server` v2 `queryLogs`（10 条） | `PASS` (`89 ms`) |
| `mcp_data_api_e2e` | `data-api-server` Streamable HTTP `/mcp`（15 个工具）+ 4 个真实工具调用 | `PASS` (`296 ms`) |
| `alerthub_e2e` | Webhook 推送、故障列表（`data.items`）、故障详情与关联告警（`inc-demo-001`） | `PASS` (`221 ms`) |
| `control_plane_health` | `web-console` / `ui-console` / `observe-data-server` / `data-api-server` / `coordinator` / `observation-ai` / `data-collector` 健康状态 | `PASS` (`574 ms`) |

### 本次 E2E 暴露并修复的真实管线问题
1. **`otelcol-omni-gateway` 缺少 `resource_to_telemetry_conversion`**：在 [app-configmaps.yaml](../deploy/helm/omnitracing/templates/app-configmaps.yaml) 的 `prometheusremotewrite` 导出器中开启 `resource_to_telemetry_conversion.enabled: true`，确保 OTLP `service.name` / `service.namespace` 完整保留为 VictoriaMetrics 标签（Helm Revision 13）。
2. **ES 7.14+ composable `_index_template` 遮蔽 Jaeger mapping**：[bootstrap.sh](../deploy/helm/omnitracing/scripts/bootstrap.sh) 中 `jaeger-span-read-alias`（priority 500）遮蔽了 legacy `_template/jaeger-span`，导致新按日索引将 `traceID` / `process.serviceName` 映射为 `text` 并触发 `jaeger-query` HTTP 500。已将完整 Jaeger span settings 与 mappings 合并进 `_index_template/jaeger-span-read-alias` 并验证当日索引自动重建正常。
