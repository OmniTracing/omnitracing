# Dual-Mode Topology Stream Computing & AlertHub ES Sync Architecture

We decided to decouple runtime execution from business logic across deployment tiers: in Lite/Demo deployments (`< 8 GiB` RAM), run **zero Flink runtimes**—using a standalone zero-Flink Kafka topology runner (`< 150 MiB` RSS) built from the exact same core logic as the Flink job, plus AlertHub's built-in async ES sync replacing Flink MySQL-CDC. In scale/production deployments, run Apache Flink jobs on TaskManager clusters.

## Status

Accepted (Implemented)

## Context

Service dependency topology extraction parses caller-callee span relationships from Kafka streams and writes vertices and edges into NebulaGraph. AlertHub historical incident/event search and aggregation read from Elasticsearch with `nested` `labels` and `responders` mappings. Running a full Apache Flink cluster (JobManager, TaskManager, StateBackend) or even Flink Table/SQL MiniClusters consumes 1–4 GiB+ RAM and requires MySQL binlog configuration—far too heavy for a single-node community/demo stack. However, duplicating topology logic in two separate codebases causes silent drift between Lite and Prod environments.

## Decision

1. **Single-Source Topology Core + Dual Packaging (`pipeline/flink-jobs/jaeger-trace-processor`)**:
   - Core parsing, window processing, cache deduplication, and NebulaGraph batch nGQL writing live in Flink-free classes (`core/JaegerSpanParser`, `core/TopologyWindowProcessor`, `core/NebulaTopologyWriter`).
   - **Lite Mode (`topology.mode: lightweight`, default)**: `maven-shade-plugin` produces an attached `jaeger-trace-processor-*-lite.jar` excluding all `org.apache.flink:*`, Scala, Pekko/Akka, and Flink-only operator classes. Its standalone entrypoint (`lite/JaegerTopologyLiteMain`) uses `kafka-clients`, a bounded in-memory tumbling window (`lite/TraceWindowBuffer`), a JDK `HttpServer` health check (`/healthz`), and tuned JVM flags (`-Xmx64m -XX:MaxMetaspaceSize=48m -XX:+UseSerialGC`) to stay strictly under `150 MiB` RSS.
   - **Prod Mode (`topology.mode: flink`)**: The main `jaeger-trace-processor-*.jar` retains the Apache Flink DataStream shell (`JaegerProtocolParseToTraceDataMain`) for submission to Flink TaskManager clusters.
2. **AlertHub Async ES Flush Replacing Lite CDC (`server/alerthub`)**:
   - `AlertHubAsyncEsSyncService` is controlled via `alerthub.es.sync.mode: async | cdc` (`ALERTHUB_ES_SYNC_MODE`).
   - **Lite Mode (`async`, default)**: Hooks all MySQL write paths (`AlertIntegrationService`, `AlertService`, `IncidentService`, `AlertStrategyNotifyUserRelationServiceImpl`) and dispatches asynchronous Elasticsearch upserts (via `TransactionSynchronization.afterCommit` when inside a transaction) using the exact Flink CDC document schema and idempotent `nested` index mappings (`alerthub-incident`, `alerthub-event`). Zero extra Pod, zero MySQL binlog requirement.
   - **Prod Mode (`cdc`)**: All async hooks become no-ops; external Flink CDC jobs (`alerthub-event-cdc`, `alerthub-incident-cdc`) stream MySQL binlogs to Elasticsearch.
3. **Helm Toggle (`deploy/helm/omnitracing`)**:
   - `topology.mode: lightweight | flink` toggles the `topology-processor` Deployment (`templates/app-topology.yaml`).
   - `apps.alerthub.esSyncMode: "async" | "cdc"` injects `ALERTHUB_ES_SYNC_MODE` into `alerthub`.

## Consequences

- Lite/Demo deployments run real-time service topology and AlertHub ES search/aggregations with zero Flink runtime overhead (`topology-processor` capped at `150 MiB`, AlertHub CDC at `0` extra Pods).
- Business logic for Jaeger topology extraction and ES document schemas stays single-source between Lite and Prod.
- High-throughput enterprise deployments retain full Flink TaskManager scalability and decoupled CDC pipelines via configuration toggles.
