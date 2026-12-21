#!/bin/sh
set -eu

case "$MODE" in
    dev|secure)
        APP_HOST=localhost
        AUTH_HOST=localhost
        API_RATE=30r/s LOGIN_RATE=60r/m REGISTER_RATE=30r/m
        ;;
    prod)
        for origin in "$WEB_ORIGIN" "$AUTH_ORIGIN"; do
            echo "$origin" | grep -Eq '^https://[a-z0-9-]+(\.[a-z0-9-]+)+$' ||
                { echo "Expected HTTPS origin without port or path" >&2; exit 1; }
        done
        APP_HOST=${WEB_ORIGIN#https://}
        AUTH_HOST=${AUTH_ORIGIN#https://}
        [ "$APP_HOST" != "$AUTH_HOST" ] || exit 1
        API_RATE=20r/s LOGIN_RATE=10r/m REGISTER_RATE=5r/m
        ;;
    *) exit 1 ;;
esac
export APP_HOST AUTH_HOST API_RATE LOGIN_RATE REGISTER_RATE
for file in common "$MODE"; do
    # Pass a literal allowlist to envsubst so Nginx variables survive.
    # shellcheck disable=SC2016
    envsubst '$APP_HOST $AUTH_HOST $AUTH_ORIGIN $APP_PORT $AUTH_PORT $API_RATE $LOGIN_RATE $REGISTER_RATE' \
        < "/etc/nginx/templates/$file.conf" > "/etc/nginx/conf.d/$file.conf"
done
if [ -n "${SYSLOG_HOST:-}" ]; then
    echo "access_log syslog:server=$SYSLOG_HOST:1514,tag=nginx safe;" >> /etc/nginx/conf.d/common.conf
fi

# Certbot atomically replaces symlink targets in the read-only certificate mount.
if [ "$MODE" = prod ] && [ "$1" = nginx ] && [ "${2:-}" = -g ]; then
    (
        cert=/etc/letsencrypt/live/mycharacter/fullchain.pem
        current=$(readlink -f "$cert")
        while sleep 60; do
            next=$(readlink -f "$cert")
            if [ "$next" != "$current" ] && nginx -t && nginx -s reload; then
                current=$next
            fi
        done
    ) &
fi
exec "$@"
