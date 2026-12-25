#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
MANIFEST="$ROOT_DIR/deploy/e2e/otel-demo.yaml"
RUNNER="$ROOT_DIR/scripts/e2e/run-otel-demo-e2e.py"

DO_DEPLOY=0
DO_CLEANUP=0

for arg in "$@"; do
  case "$arg" in
    --deploy) DO_DEPLOY=1 ;;
    --cleanup) DO_CLEANUP=1 ;;
    --help|-h)
      echo "Usage: $0 [--deploy] [--cleanup]"
      exit 0
      ;;
    *)
      echo "Unknown option: $arg" >&2
      exit 2
      ;;
  esac
done

if [[ "$DO_DEPLOY" -eq 1 ]]; then
  echo "[e2e] Deploying official OpenTelemetry Demo slice..."
  kubectl apply -f "$MANIFEST"
  for deploy in product-catalog currency recommendation payment ad frontend; do
    kubectl -n otel-demo rollout status "deploy/$deploy" --timeout=240s
  done
fi

echo "[e2e] Running OmniTracing E2E verification suite..."
set +e
python3 "$RUNNER"
RC=$?
set -e

if [[ "$DO_CLEANUP" -eq 1 ]]; then
  echo "[e2e] Cleaning up otel-demo namespace..."
  kubectl delete ns otel-demo --ignore-not-found --wait=false
fi

exit "$RC"
