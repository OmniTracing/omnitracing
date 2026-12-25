#!/usr/bin/env bash
set -euo pipefail

TLC_VERSION="${TLC_VERSION:-v1.8.0}"
REPO_ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TARGET_DIR="$REPO_ROOT/.braces/tools"
TARGET_JAR="$TARGET_DIR/tla2tools.jar"
FORCE="${1:-}"

mkdir -p "$TARGET_DIR"

if [[ -f "$TARGET_JAR" && "$FORCE" != "--force" ]]; then
  echo "tla2tools.jar already installed at $TARGET_JAR"
else
  URL="https://github.com/tlaplus/tlaplus/releases/download/${TLC_VERSION}/tla2tools.jar"
  TMP_JAR="${TARGET_JAR}.tmp.$$"
  echo "Downloading $URL ..."
  curl -fSL --retry 3 -o "$TMP_JAR" "$URL"
  mv "$TMP_JAR" "$TARGET_JAR"
  echo "Saved $TARGET_JAR"
fi

java -cp "$TARGET_JAR" tlc2.TLC -h 2>&1 | sed -n '1,5p'
echo "TLC ready at $TARGET_JAR"
