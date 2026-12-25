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
  grep -viE '^[[:space:]]*(drop|create)[[:space:]]+database|^[[:space:]]*use[[:space:]]+[`]?[a-zA-Z0-9_]+[`]?[[:space:]]*;' "$1"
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

kubectl exec -i -n "$NS" "$MYSQL_POD" -- mysql --force -uroot -p"$MYSQL_ROOT_PASS" omnitracing < "$TMP_SQL" >/dev/null
rm -f "$TMP_SQL"
echo "MySQL schema table count:"
kubectl exec -n "$NS" "$MYSQL_POD" -- mysql -uroot -p"$MYSQL_ROOT_PASS" -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='omnitracing';"

NOW_TS="$(date +%s)"
kubectl exec -i -n "$NS" "$MYSQL_POD" -- mysql -uroot -p"$MYSQL_ROOT_PASS" omnitracing <<EOF
INSERT IGNORE INTO datasource
  (name, description, category, plugin_id, plugin_type, plugin_type_name, cluster_name, settings, status, http, auth, created_at, created_by, updated_at, updated_by, is_default)
VALUES
  ('VictoriaMetrics', 'Default OmniTracing metrics store', 'timeseries', 0, 'prometheus', 'Prometheus', 'default', '{}', 'enabled', '{"url":"http://victoria-metrics:8428"}', '{}', $NOW_TS, 'root', $NOW_TS, 'root', 1),
  ('Elasticsearch', 'Default OmniTracing ES trace/log store', 'logging', 0, 'elasticsearch', 'Elasticsearch', 'default', '{"version":"8.0.0"}', 'enabled', '{"url":"http://elasticsearch:9200"}', '{}', $NOW_TS, 'root', $NOW_TS, 'root', 0),
  ('Jaeger', 'Default OmniTracing Jaeger query service', 'tracing', 0, 'jaeger', 'Jaeger', 'default', '{"version":"v3"}', 'enabled', '{"url":"http://jaeger-query:16686/jaeger"}', '{}', $NOW_TS, 'root', $NOW_TS, 'root', 0);
EOF

echo "[5/6] Seeding Redis default collector config..."
REDIS_POD="$(kubectl get pod -n "$NS" -l app=redis -o jsonpath='{.items[0].metadata.name}')"
kubectl exec -n "$NS" "$REDIS_POD" -- redis-cli SET "collector:default:config" '{"sampling_rate":1.0,"env":"demo"}' >/dev/null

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

# Ensure Elasticsearch jaeger-span-read alias template includes full Jaeger mappings
# (a composable _index_template shadows legacy _template/jaeger-span in ES 7.14+)
kubectl rollout status deployment/elasticsearch -n "$NS" --timeout=180s || true
ES_POD="$(kubectl get pod -n "$NS" -l app=elasticsearch -o jsonpath='{.items[0].metadata.name}')"
kubectl exec -n "$NS" "$ES_POD" -- curl -sf -X PUT http://127.0.0.1:9200/_index_template/jaeger-span-read-alias \
  -H 'Content-Type: application/json' \
  -d '{"index_patterns":["jaeger-span-*"],"priority":500,"template":{"aliases":{"jaeger-span-read":{}},"settings":{"index":{"mapping":{"nested_fields":{"limit":50}},"requests":{"cache":{"enable":true}},"number_of_shards":1,"number_of_replicas":0}},"mappings":{"dynamic_templates":[{"span_tags_map":{"path_match":"tag.*","mapping":{"type":"keyword","ignore_above":256}}},{"process_tags_map":{"path_match":"process.tag.*","mapping":{"type":"keyword","ignore_above":256}}}],"properties":{"traceID":{"type":"keyword","ignore_above":256},"spanID":{"type":"keyword","ignore_above":256},"parentSpanID":{"type":"keyword","ignore_above":256},"operationName":{"type":"keyword","ignore_above":256},"startTime":{"type":"long"},"startTimeMillis":{"type":"date","format":"epoch_millis"},"duration":{"type":"long"},"flags":{"type":"integer"},"tag":{"type":"object"},"tags":{"type":"nested","dynamic":false,"properties":{"key":{"type":"keyword","ignore_above":256},"type":{"type":"keyword","ignore_above":256},"value":{"type":"keyword","ignore_above":256}}},"references":{"type":"nested","dynamic":false,"properties":{"traceID":{"type":"keyword","ignore_above":256},"spanID":{"type":"keyword","ignore_above":256},"refType":{"type":"keyword","ignore_above":256}}},"logs":{"type":"nested","dynamic":false,"properties":{"timestamp":{"type":"long"},"fields":{"type":"nested","dynamic":false,"properties":{"key":{"type":"keyword","ignore_above":256},"type":{"type":"keyword","ignore_above":256},"value":{"type":"keyword","ignore_above":256}}}}},"process":{"properties":{"serviceName":{"type":"keyword","ignore_above":256},"tag":{"type":"object"},"tags":{"type":"nested","dynamic":false,"properties":{"key":{"type":"keyword","ignore_above":256},"type":{"type":"keyword","ignore_above":256},"value":{"type":"keyword","ignore_above":256}}}}}}}}}' >/dev/null || true

echo "=== BOOTSTRAP COMPLETE ==="
