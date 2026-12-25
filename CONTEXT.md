# OmniTracing

An open-source cloud-native all-in-one observability platform covering metrics, logs, traces, topology, alerts, and AI-assisted diagnosis.

## Language

**Retrospective Sampling**:
A tail-based trace sampling mechanism that buffers spans in memory windows and selectively persists full traces upon detecting anomalies, errors, latency spikes, or receiving external coordination signals.
_Avoid_: Tail sampling, Head sampling, Post-sampling

**Sampling Coordinator**:
The control-plane service (`server/coordinator`) that aggregates retrospective sampling triggers, synchronizes sampled trace IDs across replicas via Redis Pub/Sub, and directs OpenTelemetry Collectors on trace persistence decisions.
_Avoid_: Sampling server, Trace coordinator, Decision engine

**Data API Server**:
The unified query gateway and Streamable HTTP MCP server (`server/data-api-server`) that aggregates and serves telemetry queries across metrics, logs, traces, topology, and incidents.
_Avoid_: Query service, Gateway, Observe-query

**Observe Data Server**:
The multi-dimensional storage query microservice (`server/observe-data-server`) backed by VictoriaMetrics, VictoriaLogs, Elasticsearch, and NebulaGraph.
_Avoid_: Storage proxy, Data backend

**UI Console**:
The centralized web backend (`server/ui-console`, derived from Nightingale) responsible for authentication, JWT issuance, alert rules, dashboards, and core web interaction.
_Avoid_: Portal, Web backend, Auth server

**Workload Profile**:
The pre-packaged deployment tier for Helm charts (`demo` profile with single-node stores fitting `< 8 GiB` RAM, versus `prod` profile with high-availability distributed clusters).
_Avoid_: Environment, Cluster flavor

**Notification Channel Plugin**:
A pluggable adapter in AlertHub for dispatching alerts to external notification targets (Webhooks, SMTP Email, Robot webhooks, Log fallback).
_Avoid_: Notifier, Push worker, Sender

**Topology Processor**:
The Apache Flink 1.20.1 stream processing jobs (`pipeline/flink-jobs`) that extract service-to-service and endpoint dependency edges from span streams and persist them into NebulaGraph.
_Avoid_: Graph builder, Stream sink, Topology worker
