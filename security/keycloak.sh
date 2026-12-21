#!/bin/bash
set -eu
KC_DB_PASSWORD=$(cat /run/secrets/keycloak_db)
KC_BOOTSTRAP_ADMIN_PASSWORD=$(cat /run/secrets/keycloak_admin)
BACKEND_CLIENT_SECRET=$(cat /run/secrets/backend_client)
export KC_DB_PASSWORD KC_BOOTSTRAP_ADMIN_PASSWORD BACKEND_CLIENT_SECRET
exec /opt/keycloak/bin/kc.sh start --import-realm
