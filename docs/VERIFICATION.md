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
