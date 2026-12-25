# Replace Apollo Configuration Center with Kubernetes ConfigMap and Secret

We decided to replace the Apollo Configuration Center across all microservices (Spring Boot Java and Kratos Go) with native Kubernetes ConfigMaps for non-sensitive configurations and Secrets for sensitive credentials, mounted as files and environment variables. This eliminates external Apollo server dependencies, avoids requiring in-cluster Kubernetes API RBAC permissions for workloads, and adheres strictly to cloud-native open-source standards.

## Status

Accepted

## Considered Options

1. **Native Kubernetes ConfigMap & Secret File Mount (Chosen)**: Mount ConfigMap YAML files into standard container config directories and inject secrets via environment variables. Zero client SDK overhead, no K8s API permissions needed for pods.
2. **Spring Cloud Kubernetes Client**: In-process SDK querying the K8s API server directly. Rejected due to security risks and the requirement for cluster RBAC RoleBindings on every pod.
3. **Keep Apollo as a Helm Subchart**: Deploying an open-source Apollo cluster (Config Service, Admin Service, Portal, MySQL). Rejected due to severe deployment weight and operational complexity for open-source users.

## Consequences

- All Apollo client libraries (`com.ctrip.framework.apollo:apollo-client`, `github.com/apolloconfig/agollo`) and annotations (`@EnableApolloConfig`, `@ApolloJsonValue`, `@ApolloConfigChangeListener`) will be removed.
- Configuration updates will trigger standard Kubernetes Pod rolling restarts rather than in-process hot reload.
- Sensitive credentials (tokens, passwords, AES keys) are strictly separated from ConfigMaps and managed exclusively through Kubernetes Secrets.
