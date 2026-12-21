"""Smoke test for the local Compose stack, after at least two Prometheus scrapes."""
import base64
import getpass
import json
import math
import os
from urllib.parse import urlencode
from urllib.request import Request, urlopen


def check_dashboard():
    user = os.getenv("GRAFANA_ADMIN_USER", "admin")
    password = os.getenv("GRAFANA_ADMIN_PASSWORD") or getpass.getpass("Grafana password: ")
    token = base64.b64encode(f"{user}:{password}".encode()).decode()
    port = int(os.getenv("GRAFANA_PORT", "3001"))
    database = os.getenv("DB_NAME", "mycharacter")

    def get(path):
        url = f"http://127.0.0.1:{port}/api/{path}"
        with urlopen(Request(url, headers={"Authorization": f"Basic {token}"}), timeout=10) as response:
            return json.load(response)

    def query(expr):
        params = urlencode({"query": expr})
        return get(f"datasources/proxy/uid/prometheus/api/v1/query?{params}")["data"]["result"]

    activity = query('pg_stat_activity_count{usename="mc_exporter"}')
    assert database in {series["metric"]["datname"] for series in activity}, database
    for uid in ("postgresql-overview", "nginx-overview", "rabbitmq-commands"):
        dashboard = get(f"dashboards/uid/{uid}")["dashboard"]
        assert dashboard["panels"], uid
        for panel in dashboard["panels"]:
            for target in panel["targets"]:
                expr = target["expr"].replace('"$database"', json.dumps(database))
                results = query(expr)
                assert results and all(math.isfinite(float(r["value"][1])) for r in results), expr
                if uid == "rabbitmq-commands" and panel["id"] in (1, 2):
                    assert float(results[0]["value"][1]) >= 1, expr
                elif panel["id"] == 1:
                    assert float(results[0]["value"][1]) == 1, f"{uid} unavailable"
        print(f"{uid} OK ({len(dashboard['panels'])} panels, {database})")


if __name__ == "__main__":
    check_dashboard()
