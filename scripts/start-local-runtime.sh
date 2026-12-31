#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "$0")/.." && pwd)"
: "${SPRING_DATASOURCE_URL:?Set SPRING_DATASOURCE_URL to the platform PostgreSQL URL before starting Runtime}"
: "${NEXUM_DATABASE_URL:?Set NEXUM_DATABASE_URL to the same PostgreSQL database before starting Runtime}"
: "${NEXUM_AUTH_TOKEN:?Set NEXUM_AUTH_TOKEN before starting Runtime}"
: "${NEXUM_PLATFORM_ID:?Set NEXUM_PLATFORM_ID before starting Runtime}"
: "${NEXUM_PLATFORM_API_URL:=http://127.0.0.1:8080}"
: "${NEXUM_PORT:?Set NEXUM_PORT before starting Runtime}"

cd "$repo_root/nexum-runtime"
exec env NEXUM_PLATFORM_DATABASE_URL="$SPRING_DATASOURCE_URL" NEXUM_PLATFORM_API_URL="$NEXUM_PLATFORM_API_URL" NEXUM_PLATFORM_ID="$NEXUM_PLATFORM_ID" bun run src/server.ts "$@"
