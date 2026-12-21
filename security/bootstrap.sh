#!/usr/bin/env bash
# The offline bootstrap job is the only container with access to CA keys.
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
mkdir -p .secure
chmod 700 .secure
cd .secure
mkdir -p secrets ca demo
for name in kc_admin_db db_admin db_app db_monitor db_worker rabbit_publish rabbit_consume keycloak_db keycloak_admin backend_client grafana_admin; do
    if [[ ! -e secrets/$name ]]; then
        openssl rand -hex 32 | tr -d '\n' >"secrets/$name"
    fi
    test -s "secrets/$name"
    # Compose bind mounts file secrets under different service UIDs.
    chmod 444 "secrets/$name"
done

for ca in browser internal; do
    if [[ ! -e ca/$ca.key ]]; then
        test ! -e ca/$ca.crt
        openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes \
            -keyout ca/$ca.key -out ca/$ca.crt -days 1825 -subj "/CN=MyCharacter $ca development CA" \
            -addext 'basicConstraints=critical,CA:TRUE,pathlen:0' -addext 'keyUsage=critical,keyCertSign,cRLSign'
    fi
    chmod 444 ca/$ca.crt
    openssl x509 -in ca/$ca.crt -checkend 7776000 -noout
done

issue() {
    local service=$1 ca=$2 san=$3 usage=$4
    mkdir -p "$service"
    chmod 755 "$service"
    if [[ $renew != yes && -s $service/key.pem && -s $service/cert.pem ]] &&
        openssl x509 -in "$service/cert.pem" -checkend 604800 -noout >/dev/null; then
        return
    fi
    touch reload-required
    if [[ -e "$service/key.pem" ]]; then chmod u+w "$service"/*; fi
    openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes \
        -keyout "$service/key.pem" -subj "/CN=$service" |
        openssl x509 -req -CA "ca/$ca.crt" -CAkey "ca/$ca.key" -days 90 \
            -extfile <(printf 'basicConstraints=critical,CA:FALSE\nauthorityKeyIdentifier=keyid:always\nsubjectKeyIdentifier=hash\nkeyUsage=critical,digitalSignature\nextendedKeyUsage=%s\nsubjectAltName=%s\n' "$usage" "$san") \
            -out "$service/cert.pem"
    cp ca/internal.crt "$service/ca.crt"
    chmod 444 "$service"/*
}

renew=no
case "${1:-}" in
    --renew) renew=yes ;;
    "") ;;
    *) echo "Usage: $0 [--renew]" >&2; exit 2 ;;
esac
for service in web grafana; do
    issue "$service" browser 'DNS:localhost,IP:127.0.0.1' serverAuth
done
for service in backend worker anticheat prometheus; do
    issue "$service" internal "DNS:$service,IP:127.0.0.1" serverAuth,clientAuth
done
for service in rabbitmq keycloak db keycloak-db postgres-exporter; do
    issue "$service" internal "DNS:$service" serverAuth
done
for service in gateway grafana-client; do
    issue "$service" internal "DNS:$service" clientAuth
done

openssl x509 -in ca/browser.crt -noout -fingerprint -sha256
