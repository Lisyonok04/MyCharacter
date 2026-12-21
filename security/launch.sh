#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mode=$1
compose=(docker compose -p mcsecure -f docker-compose.yml)
job=("${compose[@]}" -f security/tools.yaml run --rm --no-deps -T)
user="$(id -u):$(id -g)"

die() { echo "$*" >&2; exit 1; }

if ! docker compose version >/dev/null || ! docker info >/dev/null; then
    die "Start Docker Desktop or Docker Engine with Compose v2 and retry."
fi
if [[ $mode == stop ]]; then
    exec "${compose[@]}" down
fi
command -v curl >/dev/null || die "Install curl first."
volumes=$(docker volume ls --quiet --filter label=com.docker.compose.project=mcsecure)
if [[ $volumes == *"_game-data"* || $volumes == *"_identity-data"* ]]; then
    [[ -s .secure/secrets/db_admin && -s .secure/secrets/kc_admin_db ]] ||
        die "Existing databases found. Use the original checkout or restore its .secure directory."
fi
umask 077
mkdir -p .secure
"${job[@]}" --user "$user" bootstrap </dev/null

# Install only the public browser CA. The internal CA is never a host trust anchor.
ca=.secure/ca/browser.crt
trust=$PWD/.secure/trust
if [[ ${MC_HEADLESS:-0} != 1 ]] && ! cmp -s "$ca" "$trust/installed.crt"; then
    command -v mkcert >/dev/null || die "Install mkcert first (see security/README.md)."
    if [[ $(uname) == Linux ]]; then
        command -v certutil >/dev/null || die "Install certutil (libnss3-tools or nss) first."
    fi
    echo "Trust the local MyCharacter browser CA above? This may require your OS password."
    read -r -p "Install with mkcert [y/N]? " answer || answer=
    [[ $answer == y || $answer == Y ]] || die "Trust was not changed. See security/README.md."
    mkdir -p "$trust"
    cp -f "$ca" "$trust/rootCA.pem"
    CAROOT="$trust" TRUST_STORES="${TRUST_STORES:-system,nss}" mkcert -install
    cp -f "$ca" "$trust/installed.crt"
    echo "Restart running browsers to pick up the new CA."
fi

options=(-d --wait --wait-timeout 300)
if [[ $mode == start ]] || ! docker image inspect mcsecure-backend:local >/dev/null 2>&1; then
    options+=(--build)
fi
if [[ -f .secure/reload-required ]]; then options+=(--force-recreate); fi
"${compose[@]}" up "${options[@]}"
rm -f .secure/reload-required

app=https://localhost:3443
login=https://localhost:8443
grafana=https://localhost:3444
for url in "$app/" "$login/realms/mycharacter/.well-known/openid-configuration" "$grafana/api/health"; do
    curl --noproxy localhost --cacert "$ca" --retry 8 --retry-delay 2 --retry-connrefused \
        --max-time 8 -fsS -o /dev/null "$url"
done

open_page() {
    echo "$1"
    if [[ ${MC_HEADLESS:-0} == 1 ]]; then return; fi
    if [[ $(uname) == Darwin ]]; then
        open "$1" || echo "Open this URL in your browser."
    else
        xdg-open "$1" || echo "Open this URL in your browser."
    fi
}

if [[ $mode == demo ]]; then
    "${job[@]}" --user "$user" demo-account
    "${job[@]}" demo-player
    "${compose[@]}" exec -T prometheus sh /wait-metrics.sh
    echo "Admin passwords: .secure/secrets/grafana_admin and .secure/secrets/keycloak_admin"
    open_page "$grafana/d/mc-security"
    open_page "$login/admin/"
fi
open_page "$app/"
