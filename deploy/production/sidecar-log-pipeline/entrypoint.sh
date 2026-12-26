#!/usr/bin/env sh
# Production entrypoint:
# 1. Enforces standard OTEL_RESOURCE_ATTRIBUTES aligned with OmniTracing Console:
#    - service.namespace / deployment.environment: fixed enum (uat | pre | grey | prod)
#    - service.instance.id: Pod IP (status.podIP, fallback to container primary IP)
# 2. Redirects OTLP JSON stdout (OTEL_LOGS_EXPORTER=experimental-otlp/stdout) into the shared volume
#    tailed by the otelcol-omni-agent sidecar, with periodic logrotate.
set -eu

SHARED_LOG_FILE="${SHARED_LOG_FILE:-/data/log/shared-logs/app.log}"
LOGROTATE_CONF="${LOGROTATE_CONF:-/etc/logrotate.d/app-otlp.conf}"
LOGROTATE_STATE="${LOGROTATE_STATE:-/tmp/logrotate.status}"
LOGROTATE_INTERVAL="${LOGROTATE_INTERVAL:-60}"

SERVICE_NAMESPACE="${SERVICE_NAMESPACE:-${OTEL_ENV:-${DEPLOY_ENV:-prod}}}"
case "$SERVICE_NAMESPACE" in
  uat|pre|grey|prod) ;;
  *)
    echo "[entrypoint] invalid SERVICE_NAMESPACE='$SERVICE_NAMESPACE', expected one of: uat, pre, grey, prod" >&2
    exit 1
    ;;
esac

detect_pod_ip() {
  if [ -n "${POD_IP:-}" ]; then
    printf '%s' "$POD_IP"
    return
  fi
  if command -v hostname >/dev/null 2>&1; then
    ip="$(hostname -i 2>/dev/null | awk '{print $1}' || true)"
    if [ -n "$ip" ]; then
      printf '%s' "$ip"
      return
    fi
  fi
  if command -v ip >/dev/null 2>&1; then
    ip="$(ip route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<=NF;i++) if($i=="src") {print $(i+1); exit}}' || true)"
    if [ -n "$ip" ]; then
      printf '%s' "$ip"
      return
    fi
  fi
  printf '127.0.0.1'
}

append_resource_attr() {
  key="$1"
  val="$2"
  [ -n "$val" ] || return 0
  case ",${OTEL_RESOURCE_ATTRIBUTES:-}," in
    *",${key}="*) return 0 ;;
  esac
  if [ -n "${OTEL_RESOURCE_ATTRIBUTES:-}" ]; then
    OTEL_RESOURCE_ATTRIBUTES="${OTEL_RESOURCE_ATTRIBUTES},${key}=${val}"
  else
    OTEL_RESOURCE_ATTRIBUTES="${key}=${val}"
  fi
}

RESOLVED_POD_IP="$(detect_pod_ip)"

append_resource_attr "service.namespace" "$SERVICE_NAMESPACE"
append_resource_attr "deployment.environment" "$SERVICE_NAMESPACE"
append_resource_attr "service.instance.id" "$RESOLVED_POD_IP"
append_resource_attr "k8s.pod.name" "${POD_NAME:-}"

export OTEL_ENV="$SERVICE_NAMESPACE"
export POD_IP="$RESOLVED_POD_IP"
export OTEL_RESOURCE_ATTRIBUTES

mkdir -p "$(dirname "$SHARED_LOG_FILE")"
touch "$SHARED_LOG_FILE"

if command -v logrotate >/dev/null 2>&1 && [ -f "$LOGROTATE_CONF" ]; then
  (
    while true; do
      sleep "$LOGROTATE_INTERVAL"
      logrotate -s "$LOGROTATE_STATE" "$LOGROTATE_CONF" || true
    done
  ) &
  ROTATE_PID=$!
else
  ROTATE_PID=""
fi

cleanup() {
  if [ -n "$ROTATE_PID" ]; then
    kill "$ROTATE_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT INT TERM

# Redirect stdout/stderr to shared volume file; otelcol sidecar filters lines containing "resourceLogs".
exec "$@" >>"$SHARED_LOG_FILE" 2>&1
