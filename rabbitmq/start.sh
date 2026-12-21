#!/bin/sh
set -eu
if [ -f /run/secrets/rabbit_publish ]; then
    RABBIT_PUBLISH_PASSWORD=$(cat /run/secrets/rabbit_publish)
    RABBIT_CONSUME_PASSWORD=$(cat /run/secrets/rabbit_consume)
fi
: "${RABBIT_PUBLISH_PASSWORD:?}" "${RABBIT_CONSUME_PASSWORD:?}"

# RabbitMQ SHA-256 credentials contain a four-byte salt followed by SHA256(salt || password).
password_hash() {
    openssl rand 4 > /tmp/rabbit-salt
    {
        cat /tmp/rabbit-salt
        { cat /tmp/rabbit-salt; printf %s "$1"; } | openssl dgst -sha256 -binary
    } | openssl base64 -A
}

cat >/tmp/definitions.json <<JSON
{
  "vhosts": [{"name":"game"}],
  "users": [
    {"name":"gateway","password_hash":"$(password_hash "$RABBIT_PUBLISH_PASSWORD")","tags":[]},
    {"name":"worker","password_hash":"$(password_hash "$RABBIT_CONSUME_PASSWORD")","tags":[]}
  ],
  "permissions": [
    {"user":"gateway","vhost":"game","configure":"^$","write":"^game.commands$","read":"^$"},
    {"user":"worker","vhost":"game","configure":"^$","write":"^$","read":"^commands$"}
  ],
  "exchanges": [
    {"name":"game.commands","vhost":"game","type":"direct","durable":true,"auto_delete":false,"internal":false,"arguments":{}}
  ],
  "queues": [
    {"name":"commands","vhost":"game","durable":true,"auto_delete":false,"arguments":{
      "x-queue-type":"quorum","x-max-length":500,"x-max-length-bytes":1048576,
      "x-overflow":"reject-publish","x-delivery-limit":3,
      "x-dead-letter-exchange":"","x-dead-letter-routing-key":"commands.dlq"
    }},
    {"name":"commands.dlq","vhost":"game","durable":true,"auto_delete":false,"arguments":{
      "x-queue-type":"quorum","x-max-length":1000,"x-message-ttl":604800000
    }}
  ],
  "bindings": [
    {"source":"game.commands","vhost":"game","destination":"commands","destination_type":"queue","routing_key":"execute","arguments":{}}
  ]
}
JSON
unset RABBIT_PUBLISH_PASSWORD RABBIT_CONSUME_PASSWORD
exec docker-entrypoint.sh rabbitmq-server
