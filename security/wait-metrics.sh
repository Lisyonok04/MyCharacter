#!/bin/sh
# Give Prometheus time to scrape every service before showing the dashboard.
set -eu
# The dashboard's increase() queries require at least two samples per series.
query='count(up{job=~"backend|anticheat|postgres|prometheus|rabbitmq|nginx"} == 1) == 6
    and on() (pg_up == 1) and on() (nginx_up == 1)
    and on() (count_over_time(nginx_http_requests_total{job="nginx"}[2m]) >= 2)
    and on() (rabbitmq_queue_consumers{job="rabbitmq",queue="commands"} >= 1)
    and on() (count(min by (job) (count_over_time(mc_security_responses_total{job=~"anticheat|backend"}[1m])) >= 2) == 2)'
attempt=0
while [ "$attempt" -lt 30 ]; do
    if promtool query instant --http.config.file=/client.yml https://127.0.0.1:9090 "$query" | grep -q '=> 6 '; then
        echo "Prometheus OK: six targets and database metrics available"
        exit 0
    fi
    attempt=$((attempt + 1))
    sleep 2
done
echo "Missing metrics. Check docker compose logs prometheus postgres-exporter nginx-exporter rabbitmq worker" >&2
exit 1
