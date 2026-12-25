# Dual-Mode Topology Stream Computing Architecture (Lightweight Processor & Enterprise Flink)

We decided to adopt a dual-mode pluggable stream computing architecture for real-time service topology calculation: providing a default lightweight standalone consumer service (`topology-processor`) for community and demo deployments (<8GB RAM), alongside native Apache Flink jobs (`flink-cdc`) for enterprise-scale high-throughput environments.

## Status

Accepted

## Context

Service dependency topology extraction requires parsing caller-callee span relationships in real-time from Kafka message streams and writing vertices and edges into NebulaGraph. Deploying a full Apache Flink cluster (JobManager, TaskManager, ZooKeeper/K8s leader election, StateBackend) incurs heavy memory and operational overhead (2~4GB+ RAM), which would break the community requirement for a frictionless single-node demo profile. However, enterprise production scenarios with massive trace volumes (hundreds of thousands of QPS) still require Flink's distributed stateful streaming, backpressure handling, and horizontal scaling.

## Decision

1. **Default Lightweight Mode (`topology-processor`)**:
   - Provide a lightweight, stateless microservice consuming Kafka `omnitracing_trace_data`.
   - Utilizes an in-memory sliding/tumbling window (e.g., Caffeine/RingBuffer, 5s micro-batch) to extract caller-callee service relations and execute batch nGQL upserts to NebulaGraph.
   - Memory footprint is ~200-300MB, enabling one-click deployment in the Demo Profile without any external stream computing platform.
2. **Enterprise Flink Mode (`flink-cdc`)**:
   - Maintain the Flink streaming jobs (`otlp-trace-processor`, `alerthub-*-cdc`) in the repository.
   - Packaged and orchestrated via Flink Kubernetes Operator or enterprise Flink clusters in the Production Profile (`values-prod.yaml`).
3. **Pluggable Toggle**:
   - The Helm chart and deployment configurations allow toggling between the lightweight topology processor (default) and the Flink operator pipeline via a simple `topology.mode: lightweight | flink` property.

## Consequences

- Community users achieve an out-of-the-box topology view with near-zero operational friction.
- Enterprise customers retain industrial-grade Flink scalability for ultra-high-throughput streaming workloads.
