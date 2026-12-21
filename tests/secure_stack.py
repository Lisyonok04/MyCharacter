"""Integration checks for docker-compose.yml. Run from the repository root."""
import base64
import json
import ssl
import subprocess
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

context = ssl.create_default_context(cafile=".secure/ca/browser.crt")


def inside(service, *command, script=None):
    return subprocess.run(
        ["docker", "compose", "-f", "docker-compose.yml", "exec", "-T", service, *command],
        input=script, stdout=subprocess.PIPE, text=True, check=True,
    ).stdout.strip()


def check_resource_limits():
    compose = ["docker", "compose", "-f", "docker-compose.yml"]
    services = set(subprocess.check_output([*compose, "config", "--services"], text=True).split())
    services -= {"migrate", "roles", "keycloak-role"}
    ids = subprocess.check_output([*compose, "ps", "-q", *sorted(services)], text=True).split()
    assert len(ids) == len(services), "Missing running services"
    containers = json.loads(subprocess.check_output(["docker", "inspect", *ids]))
    memory = cpu = 0
    for container in containers:
        limits = container["HostConfig"]
        assert limits["Memory"] > 0 and limits["NanoCpus"] > 0, container["Name"]
        assert container["State"]["Running"] and not container["State"]["OOMKilled"], container["Name"]
        memory += limits["Memory"]
        cpu += limits["NanoCpus"]
    # Leave at least 1.5 GiB for Linux, Docker and occasional helper processes.
    assert memory <= 6656 * 1024**2, memory
    assert cpu <= 4_000_000_000, cpu
    print(f"{len(ids)} services: {memory // 1024**2} MiB, {cpu / 1e9:g} vCPU")


def check_gateway():
    with urlopen("https://localhost:3443/", context=context, timeout=5) as response:
        policy = response.headers["Content-Security-Policy"]
        assert "script-src 'self'" in policy and "'unsafe-inline'" not in policy
        assert response.headers["X-Frame-Options"] == "DENY"
    for path, code in [("/api/v1/character/me", 401), ("/api/v1/admin", 401),
                       ("/actuator/prometheus", 404), ("/api/v1/dev/reset", 404)]:
        try:
            urlopen("https://localhost:3443" + path, context=context, timeout=5)
        except HTTPError as error:
            assert error.code == code
            if code == 401:
                assert error.headers["X-Request-ID"]
                assert json.load(error)["status"] == code
        else:
            raise AssertionError(path)
    with urlopen("https://localhost:8443/realms/mycharacter/.well-known/openid-configuration",
                 context=context, timeout=5) as response:
        assert json.load(response)["issuer"] == "https://localhost:8443/realms/mycharacter"


def check_service_token():
    form = urlencode({
        "grant_type": "client_credentials",
        "client_id": "backend-service",
        "client_secret": Path(".secure/secrets/backend_client").read_text().strip(),
    }).encode()
    endpoint = "https://localhost:8443/realms/mycharacter/protocol/openid-connect/token"
    with urlopen(endpoint, form, context=context, timeout=5) as response:
        token = json.load(response)["access_token"]
    request = Request("https://localhost:3443/api/v1/character/me",
                      headers={"Authorization": "Bearer " + token})
    try:
        urlopen(request, context=context, timeout=5)
    except HTTPError as error:
        assert error.code == 401
    else:
        raise AssertionError("Service token must not grant access to player profiles")


def check_mutual_tls():
    # The same URLs must work with a trusted identity and reject a missing certificate.
    inside("anticheat", "python", "-", script="""
import ssl
from http.client import RemoteDisconnected
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen
from app.security import tls

anonymous = ssl.create_default_context(cafile="/tls/ca.crt")
for url in ("https://backend:8080/actuator/health", "https://keycloak:8443/realms/mycharacter",
            "https://anticheat:8000/healthz"):
    with urlopen(url, context=tls, timeout=5) as result:
        assert result.status == 200
    try:
        urlopen(url, context=anonymous, timeout=5)
    except HTTPError:
        raise AssertionError("TLS accepted anonymous client: " + url)
    except URLError as error:
        assert isinstance(error.reason, (ssl.SSLError, ConnectionResetError))
    except (ssl.SSLError, ConnectionResetError, RemoteDisconnected):
        pass
    else:
        raise AssertionError(url)
request = Request("https://anticheat:8000/api/v1/security/validate-action",
                  data=b'{"playerId":1,"actionType":"COMPLETE_TASK"}',
                  headers={"Content-Type": "application/json"})
try:
    urlopen(request, context=tls, timeout=5)
except HTTPError as error:
    assert error.code == 401 and error.headers["WWW-Authenticate"] == "Bearer"
else:
    raise AssertionError("mTLS alone must not grant access")
""")


def check_database():
    query = """
    SELECT NOT EXISTS (
        SELECT FROM information_schema.columns
        WHERE table_schema='mc' AND table_name='players' AND column_name='password_hash'
    )
    """
    assert inside("db", "psql", "-U", "postgres", "-d", "mycharacter", "-Atc", query) == "t"
    query = """
    SELECT NOT rolsuper AND NOT rolcreatedb AND NOT rolcreaterole
       AND NOT has_schema_privilege('mc_app','mc','CREATE')
       AND NOT has_column_privilege('mc_app','mc.players','oidc_subject','UPDATE')
       AND NOT has_table_privilege('mc_exporter','mc.players','SELECT')
       AND has_column_privilege('mc_app','mc.players','total_xp','UPDATE')
    FROM pg_roles WHERE rolname='mc_app'
    """
    assert inside("db", "psql", "-U", "postgres", "-d", "mycharacter", "-Atc", query) == "t"
    query = """
    SELECT NOT rolsuper AND NOT rolcreatedb AND NOT rolcreaterole
       AND NOT has_column_privilege('mc_worker','mc.players','oidc_subject','UPDATE')
       AND NOT has_table_privilege('mc_worker','mc.sanctions','UPDATE')
       AND NOT has_table_privilege('mc_worker','mc.commands','INSERT')
       AND has_column_privilege('mc_worker','mc.commands','result','UPDATE')
    FROM pg_roles WHERE rolname='mc_worker'
    """
    assert inside("db", "psql", "-U", "postgres", "-d", "mycharacter", "-Atc", query) == "t"
    for service, role in [("db", "mc_app"), ("db", "mc_worker"), ("keycloak-db", "kc_app")]:
        sql = f"""SELECT bool_and(ssl) FROM pg_stat_ssl JOIN pg_stat_activity USING(pid)
                  WHERE usename='{role}'"""
        assert inside(service, "psql", "-U", "postgres", "-Atc", sql) == "t"


def check_metrics():
    inside("prometheus", "sh", "/wait-metrics.sh")
    password = Path(".secure/secrets/grafana_admin").read_bytes().strip()
    token = base64.b64encode(b"admin:" + password).decode()

    def get(path):
        request = Request("https://localhost:3444/api/" + path, headers={"Authorization": "Basic " + token})
        with urlopen(request, context=context, timeout=10) as response:
            return json.load(response)

    def query(expr):
        params = urlencode({"query": expr})
        return get(f"datasources/proxy/uid/prometheus/api/v1/query?{params}")["data"]["result"]

    jobs = {r["metric"]["job"] for r in query("up == 1")}
    assert {"backend", "anticheat", "postgres", "prometheus", "rabbitmq", "nginx"} <= jobs, jobs
    assert query("pg_up == 1")
    for job in ("backend", "anticheat"):
        rows = query('mc_security_responses_total{job="' + job + '"}')
        assert {r["metric"]["status"] for r in rows} == {"401", "403", "429", "500", "503"}
    for uid in ("mc-security", "postgresql-overview", "nginx-overview", "rabbitmq-commands"):
        panels = get(f"dashboards/uid/{uid}")["dashboard"]["panels"]
        assert panels
        for panel in panels:
            for target in panel["targets"]:
                expr = target["expr"].replace("$database", "mycharacter")
                assert query(expr), expr


if __name__ == "__main__":
    for check in (check_resource_limits, check_gateway, check_service_token, check_mutual_tls, check_database, check_metrics):
        check()
        print(check.__name__, "OK")
