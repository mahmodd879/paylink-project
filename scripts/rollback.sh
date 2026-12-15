#!/usr/bin/env bash
# Restores the version that was deployed before the current one.
set -euo pipefail

PREVIOUS_FILE=".deploy-state.previous"
HEALTH_URL="${HEALTH_URL:-http://localhost:${APP_PORT:-8080}/actuator/health}"

if [ ! -f "$PREVIOUS_FILE" ]; then
  echo "No previous deployment recorded, cannot roll back." >&2
  exit 1
fi

PREVIOUS_SHA="$(cat "$PREVIOUS_FILE")"
echo "Rolling back to $PREVIOUS_SHA ..."

git checkout "$PREVIOUS_SHA"
docker compose up -d --build

for i in $(seq 1 30); do
  if curl -fsS "$HEALTH_URL" | grep -q '"status":"UP"'; then
    echo "$PREVIOUS_SHA" > .deploy-state
    echo "Rolled back to $PREVIOUS_SHA successfully."
    exit 0
  fi
  sleep 5
done

echo "Health check failed after rollback to $PREVIOUS_SHA" >&2
exit 1
