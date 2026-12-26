# OmniTracing

An open-source, cloud-native observability platform covering **metrics, logs, traces,
topology, alerts, and AI-assisted diagnosis** — a single deployable stack with zero
dependencies on private registries, private configuration centers, or proprietary CMDBs.

Configuration comes from Kubernetes `ConfigMap`/`Secret` and environment variables,
service discovery from cluster DNS, and authentication from standard JWT/OIDC.

---

## Status

All core modules have been migrated, purified, unified to **Java 17 LTS** / **Go** /
**TypeScript**, packaged with Helm (`deploy/helm/omnitracing/`), and verified live on
Rancher Desktop Kubernetes (`22/22` pods Running, `< 6 GiB` RAM on the `demo` profile).

| Service | Path | Stack | State |
| --- | --- | --- | --- |
| Sampling coordinator | `server/coordinator` | Go (Kratos), Redis Pub/Sub | migrated, verified live |
| UI console backend | `server/ui-console` | Go (Nightingale-derived) | migrated, verified live |
| Data API server + MCP | `server/data-api-server` | Spring Boot 4.0.7, Java 17 | migrated, verified live |
| Observe data server | `server/observe-data-server` | Spring Boot 2.7.18, Java 17 | migrated, verified live |
| Alert hub | `server/alerthub` | Spring Boot 2.7.18, Java 17 | migrated, verified live |
| Data collector | `server/data-collector` | Spring Boot 2.7.18, Java 17 | migrated, verified live |
| AI diagnosis control plane | `server/observation-ai` | Spring Boot 2.7.18, Java 17 | migrated, verified live |
| Davis SRE agent | `ai/davis-agent` | Go, Google ADK v2, MCP + Skills | implemented, verified |
| Web console | `web/console` | React, TypeScript, Vite, shadcn/ui | migrated, verified live |
| Stream jobs | `pipeline/flink-jobs` | Apache Flink 1.20.1, Java 17 | migrated, compile-verified |
| OTel components | `collector/` | OTel Collector v0.135.0 (OCB) | migrated, verified live |

---

## Architecture

### Control plane

- **`server/coordinator`** — retrospective-sampling control plane. Uses **Redis Pub/Sub**
  (`coordinator:sampled-trace-ids`) for cross-replica sampled trace ID sync (Pulsar removed).
- **`server/ui-console`** — user, tenant, alert rule, dashboard, and web-API backend
  (derived from Nightingale; Apollo, Polaris/L5, and CMDB removed).
- **`server/data-api-server`** — unified query gateway and Streamable HTTP **MCP** server
  (`/mcp`, 15 observability tools). Spring Boot 4.0.7, Java 17.
- **`server/observe-data-server`** — storage query layer over VictoriaMetrics (metrics),
  VictoriaLogs (logs, including `POST /v2/api_server/log/queryLogs`), Elasticsearch (traces,
  including `POST /v1/api_server/trace/query_llm_conversation_ids`), and NebulaGraph (topology).
- **`server/alerthub`** — alert aggregation, de-duplication, incidents, and dispatch (CMDB removed).
- **`server/observation-ai`** — AI diagnosis control plane (incident deduplication, trigger rules, GCRA rate limiting, session persistence, and AG-UI SSE relay).
- **`ai/davis-agent`** — cloud-native observability SRE agent built with Google ADK Go (`google.golang.org/adk/v2`), progressive-disclosure SRE Skills (`skills/`), semantic metric metadata grounding, Redis session store, and `data-api-server` Streamable HTTP MCP (`/mcp`), defaulting to DeepSeek (`deepseek-chat`).

### Data plane

- **`collector/`** — custom OpenTelemetry Collector components and OCB distributions (`v0.135.0`):
  - `processor/spancountprocessor` — per-trace span count guard (`span_count`) in gateway.
  - `processor/retroactivesamplingprocessor` — sliding-window retrospective sampling buffer.
  - `confmap/provider/coordinatorprovider` — pulls sampling policy from `coordinator`.
  - `internal/coordinatorclient` — coordinator gRPC client.
  - `distributions/otelcol-omni-agent` & `distributions/otelcol-omni-gateway`.
- **`pipeline/flink-jobs`** — Apache Flink 1.20.1 jobs (`alerthub-event-cdc`,
  `alerthub-incident-cdc`, `jaeger-trace-processor`, `otlp-trace-processor`).
- **`server/data-collector`** — pull-based collector with Spring HTTP internal facade (Dubbo removed).

### Frontend, dashboards, API and deployment

- **`web/console`** — web console UI (TypeScript / React / Vite / Nginx).
- **`dashboards/grafana/`** — sanitized Grafana dashboards provisioned automatically (`apm/`, `infra/`).
- **`api/openapi/`** — REST contracts (`data-api.yaml`).
- **`deploy/helm/omnitracing/`** — umbrella Helm chart (`values.yaml`, `values-demo.yaml`,
  `scripts/bootstrap.sh`, `scripts/seed-demo.py`).
- **`tools/scrub/`** — de-internalization gate (`scrub.sh`, `gitleaks.toml`, `denylist.txt`).

---

## Quick start (Kubernetes / Rancher Desktop demo profile)

```bash
# 1. Deploy full stack (~5.5 GiB RAM on single-node Rancher Desktop K8s)
./deploy/helm/omnitracing/scripts/bootstrap.sh

# 2. Inject demo OTLP metrics, logs, and traces into otelcol-omni-gateway
kubectl port-forward -n omnitracing svc/otelcol-omni-gateway 4318:4318 &
python3 deploy/helm/omnitracing/scripts/seed-demo.py

# 3. Open UIs via Traefik Ingress
#   Web Console : http://localhost/          (default user: root / root.2020)
#   Grafana     : http://localhost/grafana/
#   Jaeger UI   : http://localhost/jaeger/
#   MCP Server  : http://localhost/mcp
```

Per-service local builds:

```bash
# Go services
cd server/coordinator && GOWORK=off go build -buildvcs=false ./cmd/coordinator
cd server/ui-console  && GOWORK=off go build ./cmd/center/main.go
cd ai/davis-agent     && GOWORK=off go test -race ./... && GOWORK=off go build -buildvcs=false ./cmd/davis-agent ./cmd/davis-cli

# OTel components — one build per module
cd collector/processor/spancountprocessor            && GOWORK=off go test ./...
cd collector/processor/retroactivesamplingprocessor  && GOWORK=off go vet ./...
cd collector/confmap/provider/coordinatorprovider    && GOWORK=off go vet ./...
cd collector/internal/coordinatorclient              && GOWORK=off go vet ./...

# Java 17 services (Maven)
cd server/data-api-server     && mvn -B test
cd server/observe-data-server && mvn -B test
cd server/alerthub            && mvn -B test
cd server/data-collector      && mvn -B test
cd server/observation-ai      && mvn -B test
cd pipeline/flink-jobs        && mvn -B test-compile

# Web console
cd web/console && pnpm install && pnpm run build
```

---

## Contributing

### The scrub gate

Every change is checked for leaked internal identifiers:

```bash
tools/scrub/scrub.sh              # scan the open-source tree (default scope)
tools/scrub/scrub.sh --all        # scan everything
tools/scrub/scrub.sh --verbose    # print file:line for every finding
tools/scrub/scrub.sh --only gitleaks
```

Exit codes: `0` clean, `1` blockers found, `2` missing required tool (never treat `2` as pass).

Run the gate's own test suite when modifying rules:

```bash
bash tools/scrub/test_scrub.sh
bash tools/scrub/test_gitignore.sh
bash tools/scrub/test_readme.sh
```

### Coding conventions

See [`CONTEXT.md`](CONTEXT.md) for domain vocabulary and [`docs/adr/`](docs/adr/) for
architecture decision records.

---

## License

Apache License 2.0. See [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE) for third-party
attribution. Individual subdirectories may carry their own `LICENSE` file, which governs
that subdirectory.
