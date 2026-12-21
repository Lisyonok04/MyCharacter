#!/usr/bin/env bash
# Pin just this test gateway's public key in a temporary Chromium session.
set -euo pipefail
cd "$(dirname "$0")/.."
openssl verify -CAfile .secure/ca/browser.crt -verify_hostname localhost .secure/web/cert.pem
TEST_WEB_SPKI=$(openssl x509 -in .secure/web/cert.pem -noout -pubkey \
    | openssl pkey -pubin -outform DER | openssl dgst -sha256 -binary | openssl base64)
export TEST_WEB_SPKI
exec uv run tests/player_journey.py https://localhost:3443 "$@"
