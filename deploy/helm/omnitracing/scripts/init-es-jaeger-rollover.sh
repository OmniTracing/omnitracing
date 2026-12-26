#!/usr/bin/env bash
set -euo pipefail

# Idempotently install Jaeger Elasticsearch ILM policy, composable index templates
# (eager_global_ordinals + tags.value.ignore_above=1024 + tagType), and rollover
# write/read aliases (jaeger-span-write / jaeger-span-read -> jaeger-span-000001,
# jaeger-service-write / jaeger-service-read -> jaeger-service-000001).
#
# Execution modes:
#   - Direct HTTP: ES_URL=http://127.0.0.1:9200 ./init-es-jaeger-rollover.sh
#   - K8s pod exec (default when ES_URL is unset): NAMESPACE=omnitracing ./init-es-jaeger-rollover.sh
#
# Tuning overrides (optional):
#   ES_NUM_SHARDS=1 ES_NUM_REPLICAS=0 ES_ROLLOVER_MAX_SIZE=512mb
#   ES_ROLLOVER_MAX_AGE=1d ES_RETENTION_MIN_AGE=3d

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
CHART_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
FILES_DIR="$CHART_DIR/files/elasticsearch"

NS="${NAMESPACE:-omnitracing}"
ES_URL="${ES_URL:-}"

ES_NUM_SHARDS="${ES_NUM_SHARDS:-1}"
ES_NUM_REPLICAS="${ES_NUM_REPLICAS:-0}"
ES_ROLLOVER_MAX_SIZE="${ES_ROLLOVER_MAX_SIZE:-512mb}"
ES_ROLLOVER_MAX_AGE="${ES_ROLLOVER_MAX_AGE:-1d}"
ES_RETENTION_MIN_AGE="${ES_RETENTION_MIN_AGE:-3d}"

if [ -n "$ES_URL" ]; then
  ES_BASE="${ES_URL%/}"
  es_curl() {
    curl -s "$@"
  }
else
  ES_BASE="http://127.0.0.1:9200"
  ES_POD="$(kubectl get pod -n "$NS" -l app=elasticsearch -o jsonpath='{.items[0].metadata.name}')"
  if [ -z "$ES_POD" ]; then
    echo "ERROR: could not find Elasticsearch pod in namespace $NS" >&2
    exit 1
  fi
  es_curl() {
    kubectl exec -i -n "$NS" "$ES_POD" -- curl -s "$@"
  }
fi

es_put_json() {
  local path="$1"
  local body="$2"
  local resp
  resp="$(printf '%s' "$body" | es_curl -f -X PUT "${ES_BASE}${path}" -H 'Content-Type: application/json' --data-binary @-)"
  echo "PUT ${path} -> ${resp}"
}

es_post_json() {
  local path="$1"
  local body="$2"
  local resp
  resp="$(printf '%s' "$body" | es_curl -f -X POST "${ES_BASE}${path}" -H 'Content-Type: application/json' --data-binary @-)"
  echo "POST ${path} -> ${resp}"
}

es_delete_ignore_404() {
  local path="$1"
  local status
  status="$(es_curl -o /dev/null -w '%{http_code}' -X DELETE "${ES_BASE}${path}")"
  if [ "$status" = "200" ] || [ "$status" = "204" ] || [ "$status" = "404" ]; then
    echo "DELETE ${path} -> HTTP ${status}"
  else
    echo "WARN: DELETE ${path} -> HTTP ${status}" >&2
  fi
}

patch_ilm_policy() {
  python3 - "$FILES_DIR/jaeger-span-ilm-policy.json" "$ES_ROLLOVER_MAX_SIZE" "$ES_ROLLOVER_MAX_AGE" "$ES_RETENTION_MIN_AGE" <<'PY'
import json, sys
path, max_size, max_age, min_age = sys.argv[1:5]
with open(path, "r", encoding="utf-8") as f:
    doc = json.load(f)
doc["policy"]["phases"]["hot"]["actions"]["rollover"]["max_size"] = max_size
doc["policy"]["phases"]["hot"]["actions"]["rollover"]["max_age"] = max_age
doc["policy"]["phases"]["delete"]["min_age"] = min_age
print(json.dumps(doc))
PY
}

patch_index_template() {
  local file="$1"
  python3 - "$file" "$ES_NUM_SHARDS" "$ES_NUM_REPLICAS" <<'PY'
import json, sys
path, shards, replicas = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
with open(path, "r", encoding="utf-8") as f:
    doc = json.load(f)
doc["template"]["settings"]["index"]["number_of_shards"] = shards
doc["template"]["settings"]["index"]["number_of_replicas"] = replicas
print(json.dumps(doc))
PY
}

echo "[es-rollover] 1/4 Installing ILM policy 'jaeger-span-ilm-policy'..."
ILM_BODY="$(patch_ilm_policy)"
es_put_json "/_ilm/policy/jaeger-span-ilm-policy" "$ILM_BODY"

echo "[es-rollover] 2/4 Removing conflicting legacy/old Jaeger templates (if any)..."
es_delete_ignore_404 "/_template/jaeger-span"
es_delete_ignore_404 "/_template/jaeger-service"
es_delete_ignore_404 "/_index_template/jaeger-span-read-alias"

echo "[es-rollover] 3/4 Installing composable index templates..."
SPAN_TPL="$(patch_index_template "$FILES_DIR/jaeger-span-index-template.json")"
SERVICE_TPL="$(patch_index_template "$FILES_DIR/jaeger-service-index-template.json")"
es_put_json "/_index_template/jaeger-span" "$SPAN_TPL"
es_put_json "/_index_template/jaeger-service" "$SERVICE_TPL"

echo "[es-rollover] 4/4 Bootstrapping rollover aliases and attaching historical dated indices..."
for prefix in jaeger-span jaeger-service; do
  write_alias="${prefix}-write"
  read_alias="${prefix}-read"
  init_index="${prefix}-000001"

  status="$(es_curl -o /dev/null -w '%{http_code}' "${ES_BASE}/_alias/${write_alias}")"
  if [ "$status" = "404" ]; then
    body="{\"aliases\":{\"${write_alias}\":{\"is_write_index\":true},\"${read_alias}\":{}}}"
    es_put_json "/${init_index}" "$body"
  elif [ "$status" = "200" ]; then
    echo "Alias ${write_alias} already exists (HTTP 200), skipping ${init_index} creation."
  else
    echo "ERROR: unexpected HTTP ${status} checking /_alias/${write_alias}" >&2
    exit 1
  fi

  # Attach pre-existing dated indices (e.g. jaeger-span-2026-12-25) to *-read alias
  dated_raw="$(es_curl "${ES_BASE}/_cat/indices/${prefix}-20*?h=index" 2>/dev/null || true)"
  actions_json="$(python3 - "$read_alias" "$dated_raw" <<'PY'
import json, sys
read_alias = sys.argv[1]
indices = [line.strip() for line in sys.argv[2].splitlines() if line.strip() and not line.startswith("{")]
if not indices:
    print("")
else:
    print(json.dumps({"actions": [{"add": {"index": idx, "alias": read_alias}} for idx in indices]}))
PY
)"
  if [ -n "$actions_json" ]; then
    es_post_json "/_aliases" "$actions_json"
  fi
done

echo "[es-rollover] DONE."
