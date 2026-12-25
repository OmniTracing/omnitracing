# Service Discovery and Message Queue Standardization

We decided to standardize internal service discovery on native Kubernetes Service DNS (replacing Polaris/L5) and message streaming on Apache Kafka (replacing Apache Pulsar/TDMQ) across all backend microservices.

## Status

Accepted

## Context

Previous implementations used Tencent-internal Polaris and L5 nameservice for RPC routing between `data-api-server`, `observe-data-server`, and `alerthub`. Additionally, `observe-data-server` consumed Flink sampled Trace IDs via a proprietary Pulsar/TDMQ cluster. These internal dependencies prevent standalone open-source deployments.

## Decision

1. **Service Discovery**: Microservices communicate over HTTP/gRPC via standard Kubernetes cluster DNS names (`http://observe-data-server:8080/v1/api_server`, `http://alerthub:8080`, `http://ui-console:17000`), completely removing `polaris-factory-shaded` and L5 code.
2. **Message Queue**: Consolidate all streaming data onto Apache Kafka (`omnitracing-kafka:9092`). Replace `STidPulsarClientConfig` and `SampledTraceIdConsumer` with Spring Kafka consumers listening to Kafka topics.
3. **Storage Sinks**: Standardize endpoints:
   - Metrics: VictoriaMetrics (`http://omnitracing-victoria-metrics:8428`)
   - Logs: VictoriaLogs (`http://omnitracing-victoria-logs:9428/select/logsql`)
   - Traces: Elasticsearch (`http://omnitracing-elasticsearch:9200`, index `omnitracing-traces`)
   - Topology: NebulaGraph (`omnitracing-nebula-graphd:9669`)
   - Metadata & Cache: MySQL (`omnitracing-mysql:3306`) and Redis (`omnitracing-redis:6379`)

## Consequences

- Removes non-standard messaging and service discovery protocols.
- Streamlines the Helm workload requirements to a single, battle-tested Kafka cluster for both event routing and sampled trace ID delivery.
