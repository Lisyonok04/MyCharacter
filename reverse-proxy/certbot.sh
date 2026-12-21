#!/bin/sh
set -eu
case "$1" in
    issue)
        : "${CERT_EMAIL:?Set CERT_EMAIL}"
        exec certbot certonly --standalone --non-interactive --agree-tos \
            --email "$CERT_EMAIL" --cert-name mycharacter --keep-until-expiring \
            -d "${WEB_ORIGIN#https://}" -d "${AUTH_ORIGIN#https://}"
        ;;
    renew)
        trap 'exit 0' TERM INT
        while :; do
            certbot renew --webroot -w /var/www/acme --non-interactive ||
                echo "Certbot renewal failed" >&2
            sleep 43200 &
            wait $!
        done
        ;;
    *) exec certbot "$@" ;;
esac
