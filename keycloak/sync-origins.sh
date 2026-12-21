#!/bin/bash
# Run inside Keycloak with bash -s. Changes only mycharacter-web's browser URLs.
set -eu
umask 077
config="/tmp/kcadm-$$.config"
trap 'rm -f "$config"' EXIT
admin() {
    /opt/keycloak/bin/kcadm.sh "$@" --config "$config"
}
admin config credentials --server http://127.0.0.1:8080 --realm master \
    --user "$KC_BOOTSTRAP_ADMIN_USERNAME" --password "$KC_BOOTSTRAP_ADMIN_PASSWORD"
id=$(admin get clients -r mycharacter -q clientId=mycharacter-web --fields id --format csv --noquotes)
[[ "$id" =~ ^[0-9a-f-]+$ ]] || exit 1
origins="\"$WEB_ORIGIN\""
redirects="\"$WEB_ORIGIN/\""
logout="$WEB_ORIGIN/"
if [[ "$VITE_ORIGIN" != "$WEB_ORIGIN" ]]; then
    origins+=",\"$VITE_ORIGIN\""
    redirects+=",\"$VITE_ORIGIN/\""
    logout+="##$VITE_ORIGIN/"
fi
admin update "clients/$id" -r mycharacter -s "webOrigins=[$origins]" \
    -s "redirectUris=[$redirects]" -s "attributes.\"post.logout.redirect.uris\"=$logout"
admin get "clients/$id" -r mycharacter --fields 'webOrigins,redirectUris,attributes(*)'
