#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "$0")/.." && pwd)"
runtime_root="$repo_root/nexum-runtime"
runtime_tmp="$(mktemp -d "${TMPDIR:-/tmp}/nexum-craft-smoke.XXXXXX")"
runtime_log="$runtime_tmp/runtime.log"
runtime_pid=""
: "${NEXUM_DATABASE_URL:?Set NEXUM_DATABASE_URL before running delivery-poc-smoke.sh}"

cleanup() {
  if [[ -n "$runtime_pid" ]] && kill -0 "$runtime_pid" 2>/dev/null; then
    kill -INT "$runtime_pid" 2>/dev/null || true
    wait "$runtime_pid" 2>/dev/null || true
  fi
  rm -rf "$runtime_tmp"
}
trap cleanup EXIT

echo "[1/5] start Nexum Runtime with model bound before runtime creation"
(
  cd "$runtime_root"
  NEXUM_MODEL_ID=smoke-model \
  NEXUM_MODEL_BASE_URL=http://127.0.0.1:9999/v1 \
  NEXUM_MODEL_NAME=smoke-model \
  NEXUM_AUTH_TOKEN=smoke-token \
  NEXUM_DATABASE_URL="$NEXUM_DATABASE_URL" \
  NEXUM_PORT=0 \
  exec bun run src/server.ts
) >"$runtime_log" 2>&1 &
runtime_pid=$!

runtime_url=""
for _ in $(seq 1 50); do
  if grep -q "Nexum Runtime listening at" "$runtime_log"; then
    runtime_url="$(sed -n 's/.*Nexum Runtime listening at \(http:\/\/[^/]*\).*/\1/p' "$runtime_log" | head -n 1)"
    break
  fi
  sleep 0.1
done
test -n "$runtime_url"
grep -q "model=smoke-model" "$runtime_log"
grep -q "storage=postgres" "$runtime_log"

echo "[2/5] verify Runtime authentication and protocol"
unauthenticated_status="$(curl -sS -o /dev/null -w '%{http_code}' "$runtime_url/api/nexum/capabilities")"
test "$unauthenticated_status" = "401"
capabilities="$(curl -fsS -H 'Authorization: Bearer smoke-token' "$runtime_url/api/nexum/capabilities")"
grep -q '"events":"sse"' <<<"$capabilities"
session="$(curl -fsS -H 'Authorization: Bearer smoke-token' \
  -H 'Content-Type: application/json' \
  -d '{"directory":"/tmp","name":"delivery-smoke","mode":"build"}' \
  "$runtime_url/api/nexum/session")"
grep -q '"name":"delivery-smoke"' <<<"$session"

echo "[3/5] verify PostgreSQL/runtime recovery"
(
  cd "$runtime_root"
  npm test
  npm run typecheck
)

echo "[4/5] verify Spring delivery workflow and deployment health check"
(
  cd "$repo_root/backend"
  mvn -q -Dtest='DeliveryWorkflowEndToEndTest,DeliveryNexumBridgeServiceTest,DeliveryNexumBridgeControllerContractTest' test
)

echo "[5/5] verify frontend contract and production build"
(
  cd "$repo_root/frontend"
  npm run typecheck
  npm run test:unit
  npm run build
)

echo "delivery POC smoke passed"
