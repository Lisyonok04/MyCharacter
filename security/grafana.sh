#!/bin/sh
set -eu
PROM_CA=$(cat /client/ca.crt)
PROM_CERT=$(cat /client/cert.pem)
PROM_KEY=$(cat /client/key.pem)
export PROM_CA PROM_CERT PROM_KEY
exec /run.sh
