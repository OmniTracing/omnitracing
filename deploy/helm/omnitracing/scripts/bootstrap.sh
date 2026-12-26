#!/usr/bin/env bash
set -euo pipefail

NS="${NAMESPACE:-omnitracing}"
REPO_ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
CHART_DIR="$REPO_ROOT/deploy/helm/omnitracing"
VALUES_FILE="${VALUES_FILE:-$CHART_DIR/values-demo.yaml}"

echo "[1/6] Ensuring namespace $NS and Grafana dashboard ConfigMaps..."
kubectl create namespace "$NS" --dry-run=client -o yaml | kubectl apply -f -

TMP_APM="$(mktemp -d)"
TMP_INFRA="$(mktemp -d)"
trap 'rm -rf "$TMP_APM" "$TMP_INFRA"' EXIT
for f in "$REPO_ROOT"/dashboards/grafana/apm/*.json; do
  sed 's/\${DS_PROMETHEUS}/victoriametrics/g' "$f" > "$TMP_APM/$(basename "$f")"
done
kubectl create configmap grafana-dashboards-apm \
  --from-file="$TMP_APM/" \
  -n "$NS" --dry-run=client -o yaml | kubectl apply --server-side --force-conflicts -f -

# Keep infra ConfigMap comfortably under etcd 1 MiB limit by staging core infra JSONs
for f in otel_collector_dashboard.json span_count_dashboard.json tail_sampling_dashboard.json nebula_graph_dashboard.json alert_notify_dashboard.json vm_cluster_dashboard.json vl_cluster_dashboard.json; do
  if [ -f "$REPO_ROOT/dashboards/grafana/infra/$f" ]; then
    sed 's/\${DS_PROMETHEUS}/victoriametrics/g' "$REPO_ROOT/dashboards/grafana/infra/$f" > "$TMP_INFRA/$f"
  fi
done
kubectl create configmap grafana-dashboards-infra \
  --from-file="$TMP_INFRA/" \
  -n "$NS" --dry-run=client -o yaml | kubectl apply --server-side --force-conflicts -f -

echo "[2/6] Installing/upgrading Helm release omnitracing..."
helm upgrade --install omnitracing "$CHART_DIR" \
  -n "$NS" -f "$VALUES_FILE"

echo "[3/6] Waiting for MySQL and Redis readiness..."
kubectl rollout status deployment/mysql -n "$NS" --timeout=180s
kubectl rollout status deployment/redis -n "$NS" --timeout=120s

echo "[4/6] Seeding MySQL schemas into database 'omnitracing'..."
MYSQL_ROOT_PASS="$(kubectl get secret omnitracing-secrets -n "$NS" -o jsonpath='{.data.mysql-root-password}' | base64 -d)"
MYSQL_POD="$(kubectl get pod -n "$NS" -l app=mysql -o jsonpath='{.items[0].metadata.name}')"

strip_db() {
  grep -viE '^[[:space:]]*(drop|create)[[:space:]]+database|^[[:space:]]*drop[[:space:]]+table|^[[:space:]]*use[[:space:]]+[`]?[a-zA-Z0-9_]+[`]?[[:space:]]*;' "$1"
}

TMP_SQL="$(mktemp)"
{
  echo "SET NAMES utf8mb4;"
  echo "CREATE DATABASE IF NOT EXISTS omnitracing DEFAULT CHARACTER SET utf8mb4;"
  echo "USE omnitracing;"
  strip_db "$REPO_ROOT/server/ui-console/docker/initsql/a-n9e.sql"
  echo ""
  strip_db "$REPO_ROOT/server/ui-console/docker/initsql/migrate.sql"
  echo ""
  strip_db "$REPO_ROOT/server/ui-console/docker/initsql/n9e_20250924.sql"
  echo ""
  strip_db "$REPO_ROOT/server/ui-console/docker/initsql/n9e_20260806.sql"
  echo ""
  for f in "$REPO_ROOT"/server/ui-console/docker/sql/*.sql; do
    strip_db "$f"
    echo ""
  done
  strip_db "$REPO_ROOT/server/alerthub/init.sql"
  echo ""
  for f in "$REPO_ROOT"/server/alerthub/src/main/resources/sql/*.sql; do
    strip_db "$f"
    echo ""
  done
  for f in "$REPO_ROOT"/server/data-collector/data-collector-web/src/main/resources/sql/*.sql; do
    strip_db "$f"
    echo ""
  done
  strip_db "$REPO_ROOT/server/observation-ai/observation-ai-service/src/main/resources/init/init.sql"
} > "$TMP_SQL"

kubectl exec -i -n "$NS" "$MYSQL_POD" -- mysql --default-character-set=utf8mb4 --force -uroot -p"$MYSQL_ROOT_PASS" omnitracing < "$TMP_SQL" >/dev/null
rm -f "$TMP_SQL"
echo "MySQL schema table count:"
kubectl exec -n "$NS" "$MYSQL_POD" -- mysql -uroot -p"$MYSQL_ROOT_PASS" -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='omnitracing';"

NOW_TS="$(date +%s)"
kubectl exec -i -n "$NS" "$MYSQL_POD" -- mysql --default-character-set=utf8mb4 -uroot -p"$MYSQL_ROOT_PASS" omnitracing <<EOF
INSERT IGNORE INTO datasource
  (name, description, category, plugin_id, plugin_type, plugin_type_name, cluster_name, settings, status, http, auth, created_at, created_by, updated_at, updated_by, is_default)
VALUES
  ('VictoriaMetrics', 'Default OmniTracing metrics store', 'timeseries', 0, 'prometheus', 'Prometheus', 'default', '{}', 'enabled', '{"url":"http://victoria-metrics:8428"}', '{}', $NOW_TS, 'root', $NOW_TS, 'root', 1),
  ('Elasticsearch', 'Default OmniTracing ES trace/log store', 'logging', 0, 'elasticsearch', 'Elasticsearch', 'default', '{"version":"8.0.0"}', 'enabled', '{"url":"http://elasticsearch:9200"}', '{}', $NOW_TS, 'root', $NOW_TS, 'root', 0),
  ('Jaeger', 'Default OmniTracing Jaeger query service', 'tracing', 0, 'jaeger', 'Jaeger', 'default', '{"version":"v3"}', 'enabled', '{"url":"http://jaeger-query:16686/jaeger"}', '{}', $NOW_TS, 'root', $NOW_TS, 'root', 0);

INSERT IGNORE INTO ob_targets
  (project_id, biz_group_id, target_id, target_type, language, alias, protocol, ingest_method, ingest_status, probe_type, git_url, create_by, update_by, deleted)
VALUES
  (1, 1, 'observe-data-server', 'backend', 'java', 'Observe Data Server (1.33.x Agent)', 'otel', 'push', 1, 'agent', '', 'root', 'root', 'n'),
  (1, 1, 'data-api-server', 'backend', 'java', 'Data API Server (1.33.x Agent)', 'otel', 'push', 1, 'agent', '', 'root', 'root', 'n'),
  (1, 1, 'frontend', 'backend', 'nodejs', 'Frontend Web', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n'),
  (1, 1, 'product-catalog', 'backend', 'golang', 'Product Catalog', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n'),
  (1, 1, 'recommendation', 'backend', 'python', 'Recommendation', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n'),
  (1, 1, 'ad', 'backend', 'java', 'Ad Service', 'otel', 'push', 1, 'agent', '', 'root', 'root', 'n'),
  (1, 1, 'currency', 'backend', 'other', 'Currency Service', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n'),
  (1, 1, 'payment', 'backend', 'nodejs', 'Payment Service', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n'),
  (1, 1, 'ai-assistant-service', 'backend', 'python', 'AI Assistant', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n'),
  (1, 1, 'omnitracing-web', 'frontend', 'typescript', 'OmniTracing Console', 'otel', 'push', 1, 'sdk', '', 'root', 'root', 'n');

INSERT IGNORE INTO t_paas_metric
  (usage_type, paas_type, namespace, metric_name, metric_cname, unit, period, stat_type, status, category, create_by, update_by, deleted)
VALUES
  ('DASHBOARD', 'CDB', 'OMNI/CDB', 'cpu_use_rate', 'CPU利用率', 'percent', 60, 'avg', 'enabled', '资源监控', 'root', 'root', 0),
  ('DASHBOARD', 'CDB', 'OMNI/CDB', 'memory_use_rate', '内存利用率', 'percent', 60, 'avg', 'enabled', '资源监控', 'root', 'root', 0),
  ('DASHBOARD', 'CDB', 'OMNI/CDB', 'mysql_connections', '连接数', 'count', 60, 'avg', 'enabled', '引擎监控', 'root', 'root', 0),
  ('DASHBOARD', 'CDB', 'OMNI/CDB', 'mysql_qps', 'QPS', 'qps', 60, 'avg', 'enabled', '性能指标', 'root', 'root', 0),
  ('DASHBOARD', 'CDB', 'OMNI/CDB', 'slow_queries', '慢查询数', 'count', 60, 'sum', 'enabled', '引擎监控', 'root', 'root', 0),
  ('DASHBOARD', 'REDIS', 'OMNI/REDIS', 'redis_used_memory', '已用内存', 'bytes', 60, 'avg', 'enabled', '资源监控', 'root', 'root', 0),
  ('DASHBOARD', 'REDIS', 'OMNI/REDIS', 'redis_qps', '命令QPS', 'qps', 60, 'avg', 'enabled', '性能指标', 'root', 'root', 0),
  ('DASHBOARD', 'ES', 'OMNI/ES', 'es_cluster_status', '集群健康', 'count', 60, 'last', 'enabled', '资源监控', 'root', 'root', 0),
  ('DASHBOARD', 'CKAFKA', 'OMNI/KAFKA', 'kafka_consumer_lag', '消费堆积', 'count', 60, 'max', 'enabled', '性能指标', 'root', 'root', 0);

INSERT IGNORE INTO t_paas_instance
  (group_id, name, instance_id, region, ip, port, type, status, env, create_by, update_by, deleted)
VALUES
  (1, 'mysql-demo', 'mysql-demo-01', 'local', 'mysql', 3306, 'CDB', 'enabled', 'demo', 'root', 'root', 0),
  (1, 'redis-demo', 'redis-demo-01', 'local', 'redis', 6379, 'REDIS', 'enabled', 'demo', 'root', 'root', 0),
  (1, 'es-demo', 'es-demo-01', 'local', 'elasticsearch', 9200, 'ES', 'enabled', 'demo', 'root', 'root', 0),
  (1, 'kafka-demo', 'kafka-demo-01', 'local', 'kafka', 9092, 'CKAFKA', 'enabled', 'demo', 'root', 'root', 0);

INSERT IGNORE INTO t_service_paas_instance_relation
  (group_id, service_name, instance_id, env, create_by, update_by, deleted)
VALUES
  (1, 'frontend', 'mysql-demo-01', 'demo', 'root', 'root', 0),
  (1, 'frontend', 'redis-demo-01', 'demo', 'root', 'root', 0),
  (1, 'frontend', 'es-demo-01', 'demo', 'root', 'root', 0),
  (1, 'frontend', 'kafka-demo-01', 'demo', 'root', 'root', 0);

INSERT IGNORE INTO board
  (group_id, name, ident, tags, public, built_in, hide, create_at, create_by, update_at, update_by)
VALUES
  (1, 'OmniTracing Demo Dashboard', 'omnitracing-demo-dashboard', 'demo apm', 1, 0, 0, $NOW_TS, 'root', $NOW_TS, 'root');

INSERT IGNORE INTO board_payload (id, payload)
SELECT id, '{"var":[],"panels":[]}' FROM board WHERE ident='omnitracing-demo-dashboard';
EOF

# Idempotently add hub_his_alerts composite index required by FORCE INDEX in /dataAnalysis
kubectl exec -n "$NS" "$MYSQL_POD" -- mysql --force -uroot -p"$MYSQL_ROOT_PASS" omnitracing -e \
  "ALTER TABLE hub_his_alerts ADD INDEX index_start_time_group_id_create_at (start_time, group_id, create_at);" >/dev/null 2>&1 || true

echo "[5/6] Seeding default & demo sampling policies (MySQL + Redis)..."
REDIS_POD="$(kubectl get pod -n "$NS" -l app=redis -o jsonpath='{.items[0].metadata.name}')"
START_DATE="$NOW_TS"
END_DATE="$((NOW_TS + 25 * 86400))"
DEFAULT_POLICY_JSON='[{"name":"trace-error-status-policy","type":"status_code","status_code":{"status_codes":["ERROR"]}},{"name":"slow-trace-latency-policy","type":"latency","latency":{"threshold_ms":200}},{"name":"rate-guarantee-default","type":"rate_guarantee","rate_guarantee":{"interval":600}},{"name":"probabilistic-default","type":"probabilistic","probabilistic":{"sampling_percentage":50}}]'
SVC_POLICY_JSON="[{\"name\":\"observe-slow-request-sampling\",\"type\":\"latency\",\"start_date\":${START_DATE},\"end_date\":${END_DATE},\"latency\":{\"threshold_ms\":100}},{\"name\":\"observe-http-5xx-sampling\",\"type\":\"status_code\",\"start_date\":${START_DATE},\"end_date\":${END_DATE},\"status_code\":{\"status_codes\":[\"ERROR\"]}}]"
DEFAULT_POLICY_YAML="$(cat <<'YAML'
policies:
  - name: trace-error-status-policy
    type: status_code
    status_code:
      status_codes:
        - ERROR
  - name: slow-trace-latency-policy
    type: latency
    latency:
      threshold_ms: 200
  - name: rate-guarantee-default
    type: rate_guarantee
    rate_guarantee:
      interval: 600
  - name: probabilistic-default
    type: probabilistic
    probabilistic:
      sampling_percentage: 50
YAML
)"
kubectl exec -i -n "$NS" "$MYSQL_POD" -- mysql -uroot -p"$MYSQL_ROOT_PASS" --default-character-set=utf8mb4 omnitracing <<EOF
INSERT INTO agent_collector_config (service_name, config_content, config_type, version, namespace, reload_update, modifier)
SELECT 'default', '${DEFAULT_POLICY_JSON}', 'active_default', 1, 'demo', 0, 'root'
WHERE NOT EXISTS (SELECT 1 FROM agent_collector_config WHERE config_type = 'active_default');

INSERT INTO agent_collector_config (service_name, config_content, config_type, version, namespace, reload_update, modifier)
SELECT 'observe-data-server', '${SVC_POLICY_JSON}', 'active_dynamic', 1, 'demo', 1, 'root'
WHERE NOT EXISTS (SELECT 1 FROM agent_collector_config WHERE service_name = 'observe-data-server' AND config_type = 'active_dynamic' AND namespace = 'demo');
EOF
kubectl exec -n "$NS" "$REDIS_POD" -- redis-cli DEL "collector:default:config" >/dev/null
kubectl exec -n "$NS" "$REDIS_POD" -- redis-cli HSET "collector:default:config" \
  dynamicConfig "$DEFAULT_POLICY_YAML" \
  dynamicVersion "1" \
  reloadUpdate "false" >/dev/null

echo "[6/6] Initializing NebulaGraph space 'common'..."
kubectl rollout status deployment/nebula-metad -n "$NS" --timeout=180s
kubectl rollout status deployment/nebula-graphd -n "$NS" --timeout=180s

NGQL='ADD HOSTS "nebula-storaged":9779; CREATE SPACE IF NOT EXISTS common(partition_num=1, replica_factor=1, vid_type=FIXED_STRING(128));'
kubectl run nebula-init --rm -i --restart=Never -n "$NS" \
  --image=vesoft/nebula-console:v3.8.0 \
  -- -addr nebula-graphd -port 9669 -u root -p nebula -e "$NGQL" || true
kubectl rollout status deployment/nebula-storaged -n "$NS" --timeout=120s || true
sleep 5
NGQL_SCHEMA='USE common; CREATE TAG IF NOT EXISTS service_node(name string, type string, attrs string, namespace string); CREATE TAG IF NOT EXISTS api_endpoint(endpoint_id string, type string, service_name string, attrs string, namespace string, lastRequestTime int64); CREATE EDGE IF NOT EXISTS call(lastRequestTime int64, flow double); CREATE TAG INDEX IF NOT EXISTS idx_service_node_name ON service_node(name(64));'
kubectl run nebula-schema --rm -i --restart=Never -n "$NS" \
  --image=vesoft/nebula-console:v3.8.0 \
  -- -addr nebula-graphd -port 9669 -u root -p nebula -e "$NGQL_SCHEMA" || true

# Ensure Elasticsearch ILM policy, composable Jaeger templates (eager_global_ordinals +
# tags.value.ignore_above=1024 + tagType), and rollover aliases are installed
kubectl rollout status deployment/elasticsearch -n "$NS" --timeout=180s || true
NAMESPACE="$NS" bash "$CHART_DIR/scripts/init-es-jaeger-rollover.sh"

echo "=== BOOTSTRAP COMPLETE ==="
