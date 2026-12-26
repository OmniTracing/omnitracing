# ADR 0006: Elasticsearch Trace Mapping Tuning & Alias-Based Rollover Strategy

- **Status**: Accepted & Implemented
- **Date**: 2026-12-25

## Context

Under high-volume trace ingestion, default Jaeger Elasticsearch storage (`jaeger-span-YYYY-MM-DD` daily indices, lazy global ordinals, `ignore_above: 256` on `tags.value`, and auto-created legacy templates) exhibits three operational issues:

1. **Query-time P99 latency spikes**: `FindTraces` and `composite`/`terms` aggregations on `traceID`, `operationName`, and `process.serviceName` rebuild global ordinals lazily after every index refresh, causing tail latency spikes under concurrent queries.
2. **Unbounded shard growth under traffic bursts**: Fixed calendar-based daily indices can swell past the 30–50 GB shard sweet spot during traffic spikes or leave undersized shards during quiet periods.
3. **Truncated long tag values & template shadowing**: Tag values between 256 and 1024 bytes (e.g., long `http.url`, `db.statement`, or error summaries) are silently dropped from indexing, and ES 7.14+ composable `_index_template` definitions shadow legacy `_template/jaeger-span` templates (also exposing a prior `type` vs `tagType` typo in `bootstrap.sh`).

Production deployments already adopted `eager_global_ordinals` (space-for-time trade-off) and alias-based rollover (`jaeger-span-write` / `jaeger-span-read` → `jaeger-span-000001`). This ADR formalizes that hardened strategy in OmniTracing's Helm chart and scripts.

## Decision

1. **Typeless Composable Templates (ES 7.14+ / 8.x Ready)**
   - Store canonical templates and ILM policy under `deploy/helm/omnitracing/files/elasticsearch/`:
     - `jaeger-span-ilm-policy.json`
     - `jaeger-span-index-template.json`
     - `jaeger-service-index-template.json`
   - Drop the legacy `_doc` mapping wrapper so templates apply cleanly on ES 7.14+ and ES 8.x via `_index_template`.
   - Disable Jaeger's built-in template auto-creation (`--es.create-index-templates=false`) so manually managed templates are never shadowed or drifted.
   - Standardize the nested tag type field name to `tagType` across `tags`, `process.tags`, and `logs.fields` (fixing the prior `type` mismatch in `bootstrap.sh`).

2. **Targeted `eager_global_ordinals` (Space-for-Time Where Aggregations Happen)**
   - Compare official Jaeger defaults vs the production baseline vs OmniTracing's hardened template:

     | Field / Setting | Official Jaeger | Production Baseline | OmniTracing Hardened Template | Rationale |
     | :--- | :--- | :--- | :--- | :--- |
     | Top-level wrapper | Typeless (ES 7/8) | `_doc` (ES 6 / legacy 7) | Typeless (`_index_template`) | ES 7.14+ / 8.x compatibility |
     | `traceID` | default (`false`) | `eager_global_ordinals: true` | **`true`** | High-frequency `terms`/`composite` aggregation in `FindTraces` & `TraceEsStorage` |
     | `operationName` | default (`false`) | `eager_global_ordinals: true` | **`true`** | Low/medium-cardinality aggregation for service/endpoint lists |
     | `process.serviceName` | default (`false`) | `eager_global_ordinals: true` | **`true`** | Low-cardinality aggregation for service lists & filters |
     | `spanID`, `parentSpanID`, `references.spanID`, `references.traceID` | default (`false`) | `eager_global_ordinals: true` | **default (`false`)** | Global ordinals only accelerate aggregations, not `term` point lookups; keeping `false` saves JVM heap & refresh CPU for ~1:1 cardinality IDs |
     | `tags.value.ignore_above` | `256` | `1024` (+ explicit keyword defaults) | **`1024`** | Preserves longer tag values (URLs, SQL, error summaries) in index & doc values |
     | `tags`/`process.tags`/`logs.fields` type field | `tagType` | `tagType` | **`tagType`** | Aligns with Jaeger schema (fixes `type` typo in old `bootstrap.sh`) |

   - **Caveat on `tags-as-fields`**: If `--es.tags-as-fields.all=true` is enabled in the future, flattened attributes land under `tag.*` / `process.tag.*`, whose `dynamic_templates` still use `ignore_above: 256`. Raise those templates explicitly if long flattened tag values must remain searchable.

3. **Alias-Based Rollover & ILM Lifecycle**
   - Manage `jaeger-span-*` and `jaeger-service-*` through write/read aliases backed by sequential rollover indices (`jaeger-span-000001`, `jaeger-service-000001`, ...):
     - Write alias: `jaeger-span-write` / `jaeger-service-write` (`is_write_index: true` on active index)
     - Read alias: `jaeger-span-read` / `jaeger-service-read` (covers active + historical indices, including migrated dated indices)
   - Apply `jaeger-span-ilm-policy`:
     - **`hot`**: `rollover` on `max_size` / `max_age`
     - **`warm`**: `forcemerge` (`max_num_segments: 1`) so rolled-over immutable indices freeze segments, maximize global ordinal cache reuse, and cut `jaeger-span-read` fan-out cost
     - **`delete`**: expire old indices after `min_age`
   - **Recommended sizing (Demo vs Prod)** via `init-es-jaeger-rollover.sh` env overrides:

     | Parameter | Demo Default | Prod Recommendation |
     | :--- | :--- | :--- |
     | `ES_NUM_SHARDS` | `1` | Scaled to cluster data nodes (target 30–50 GB/shard) |
     | `ES_NUM_REPLICAS` | `0` | `1` |
     | `ES_ROLLOVER_MAX_SIZE` | `512mb` | `30gb` – `50gb` |
     | `ES_ROLLOVER_MAX_AGE` | `1d` | `1d` |
     | `ES_RETENTION_MIN_AGE` | `3d` | `7d` – `14d` |

4. **Unified Read-Alias Alignment Across Query Services**
   - `jaeger-ingester` & `jaeger-query`: `--es.use-aliases=true`, `--es.create-index-templates=false` (configured via `infra.jaeger.es.*` in `values.yaml`).
   - `ui-console`: already queries `jaeger-span-read`.
   - `observe-data-server`: explicitly wired to `ELASTICSEARCH_TRACE_INDEX=jaeger-span-read` (via `apps.observeDataServer.esTraceIndex` in `values.yaml`).
   - `deploy/helm/omnitracing/scripts/init-es-jaeger-rollover.sh` idempotently applies the ILM policy, cleans conflicting legacy templates, installs the composable templates, bootstraps `*-000001` indices when missing, and attaches any pre-existing `*-20*` dated indices to `*-read`.

## Consequences

- **Query speed & bounded memory**: Pre-built global ordinals eliminate refresh-induced P99 spikes on `FindTraces` aggregations, while rollover caps active shard size and cardinality.
- **Lower heap/refresh waste**: Disabling `eager_global_ordinals` on non-aggregated 1:1 ID fields (`spanID`, `parentSpanID`, `references.*`) reserves JVM heap and page cache for active query paths.
- **Operational note**: Sequential rollover indices cannot be date-pruned by index name alone; time-bounded queries rely on `startTimeMillis` min/max pruning (`can_match`), and `traceID` point lookups fan out across all indices under `jaeger-span-read`. Keeping `warm.actions.forcemerge` enabled limits segment overhead on historical indices.

## Verification

- Static validation of JSON templates (`jq empty`), shell syntax (`bash -n`), and `helm template` rendering.
- Live cluster rollout on Rancher Desktop K8s (`omnitracing` namespace): ILM policy installed, composable templates active, `jaeger-span-write`/`jaeger-span-read` and `jaeger-service-write`/`jaeger-service-read` aliases bootstrapped (with historical `2026-*` indices attached), `POST /jaeger-span-write/_rollover?dry_run` acknowledged, and `jaeger-ingester`, `jaeger-query`, and `observe-data-server` operating cleanly on aliases.
