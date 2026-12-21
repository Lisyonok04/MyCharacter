#!/usr/bin/env bash
# Rotate only the four service roles. The owner passwords stay unchanged.
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
compose=(docker compose -f docker-compose.yml)
"${compose[@]}" config --quiet
for name in db_app db_worker db_monitor keycloak_db db_admin kc_admin_db; do
    test -s ".secure/secrets/$name"
done
stage=$(mktemp -d .secure/secrets/stage.XXXXXXXX)
trap 'rmdir "$stage" 2>/dev/null || true' EXIT
for name in db_app db_worker db_monitor keycloak_db; do
    openssl rand -hex 32 | tr -d '\n' >"$stage/$name"
    chmod 444 "$stage/$name"
done
"${compose[@]}" stop reverse-proxy frontend backend worker keycloak postgres-exporter
for name in db_app db_worker db_monitor keycloak_db; do
    mv "$stage/$name" ".secure/secrets/$name"
done
# Recreate mounts after atomic file replacement and run the provisioning jobs.
"${compose[@]}" up -d --force-recreate --wait
