#!/usr/bin/env bash
set -euo pipefail

override="$(mktemp)"
restore() {
  local result=$?
  trap - EXIT
  rm -f "$override"
  docker compose up -d --no-deps --no-build --force-recreate --wait --wait-timeout 90 frontend
  curl -fsS http://localhost:8080/api/health
  curl -fsS http://localhost:3000/api/v1/billers >/dev/null
  exit "$result"
}
trap restore EXIT

cat >"$override" <<'YAML'
services:
  frontend:
    environment:
      PAYLINK_API_ORIGIN: http://127.0.0.1:65534
YAML

docker compose -f docker-compose.yml -f "$override" up -d --no-deps --no-build --force-recreate frontend
for attempt in {1..20}; do
  status="$(curl -s -o /dev/null -w '%{http_code}' http://localhost:3000/api/v1/billers || true)"
  if [[ "$status" == "503" ]]; then
    echo "Observed failed frontend configuration; restoring the known-good Compose configuration."
    exit 0
  fi
  sleep 1
done
echo "Did not observe expected frontend failure" >&2
exit 1
