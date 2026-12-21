#!/bin/sh
set -eu
install -m 600 -o postgres /tls/key.pem /var/lib/postgresql/server.key
exec docker-entrypoint.sh postgres -c ssl=on -c ssl_cert_file=/tls/cert.pem \
    -c ssl_key_file=/var/lib/postgresql/server.key -c hba_file=/security/pg_hba.conf
