# ADR 0004: Open-Source Purification Decisions (D-01 – D-08)

- **Status**: Accepted & Implemented
- **Date**: 2026-12-23

## Context

OmniTracing was extracted from an internal enterprise observability stack containing
proprietary dependencies (Polaris/L5, Apollo, Dubbo, Pulsar, internal CMDB/CloudCenter,
internal identity/governance menus, and private Maven/npm registries).

## Decisions

- **D-01 — Replace Pulsar with Redis Pub/Sub**: Remove Apache Pulsar from `server/coordinator`,
  `server/observe-data-server`, and `pipeline/flink-jobs`. `coordinator` synchronizes sampled
  trace IDs across replicas via Redis Pub/Sub channel `coordinator:sampled-trace-ids` using
  compact binary framing with self-echo suppression.
- **D-02 — Retain Trace Write Path**: Keep `otelcol-omni-gateway` → Kafka (`jaeger_proto`) →
  `jaeger-ingester` → Elasticsearch (`jaeger-span-*`), plus Kafka → Flink topology jobs → NebulaGraph.
- **D-03 — Retain `spancountprocessor`, Exclude `aegisreceiver`**: Include `span_count` in
  `otelcol-omni-gateway` (`v0.135.0`) to protect against runaway trace sizes; omit internal
  `aegisreceiver`.
- **D-04 — Implement Missing Data Endpoints**: Keep `data-api-server` synchronized and implement
  `POST /v2/api_server/log/queryLogs` (VictoriaLogs) and
  `POST /v1/api_server/trace/query_llm_conversation_ids` (Elasticsearch) in `observe-data-server`.
- **D-05 — Delete `/governance/api` from `web/console`**: Remove legacy governance pages, routes,
  services, docs, scripts, and Vite proxy rules completely.
- **D-06 — Single Clean Open-Source Monorepo**: Retire the 12 legacy staging `.git` repositories
  after backups are confirmed (`../omnitracing-rescue/`), initialize a clean root git repository,
  and enable `.githooks`.
- **D-07 — Unify Java Runtime to Java 17 LTS**: Standardize all 6 Java modules on `release=17`
  (`eclipse-temurin:17-jre-jammy` multi-arch runtime). Spring Boot 2.x services run on `2.7.18`;
  `data-api-server` runs on `4.0.7`; `pipeline/flink-jobs` runs on Apache Flink `1.20.1`.
- **D-08 — Eradicate CMDB / CloudCenter Completely**: Delete all CMDB/CloudCenter/`ob.tme.ops`
  integrations, routes, and MCP `eventTools` with no compatibility SPI or stub layers.

## Verification

All 22 containers run live on Rancher Desktop Kubernetes (`deploy/helm/omnitracing/` with
`values-demo.yaml`, ~5.5 GiB RAM / 9% CPU steady state). End-to-end metrics, logs, traces
(with `span_count` + `jaeger_proto`), NebulaGraph topology, AlertHub incidents, Grafana
dashboards, Jaeger UI, Redis Pub/Sub, D-04 endpoints, and MCP `/mcp` are verified empirically.
