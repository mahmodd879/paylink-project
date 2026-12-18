#!/usr/bin/env bash
# Deploys the full PayLink stack locally and checks its health.
# Remembers the previous commit so rollback.sh can restore it.
set -euo pipefail

STATE_FILE=".deploy-state"
HEALTH_URL="${HEALTH_URL:-http://localhost:${APP_PORT:-8080}/actuator/health}"
CURRENT_SHA="$(git rev-parse --short HEAD)"

if [ -f "$STATE_FILE" ]; then
  cp "$STATE_FILE" "$STATE_FILE.previous"
fi

echo "Deploying commit $CURRENT_SHA ..."
docker compose up -d --build

echo "Waiting for health check at $HEALTH_URL ..."
for i in $(seq 1 30); do
  if curl -fsS "$HEALTH_URL" | grep -q '"status":"UP"'; then
    echo "$CURRENT_SHA" > "$STATE_FILE"
    echo "Deployed $CURRENT_SHA successfully."
    exit 0
  fi
  sleep 5
done

echo "Health check failed after deploy of $CURRENT_SHA" >&2
exit 1
