"""One-shot demo setup inside the isolated Compose networks."""
import json
import os
import secrets
import ssl
from http.client import RemoteDisconnected
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from uuid import UUID

KEYCLOAK = "https://keycloak:8443"
ANTICHEAT = "https://anticheat:8000"
BACKEND = "https://backend:8080"
DEMO = Path("/demo")
TLS = ssl.create_default_context(cafile="/tls/ca.crt")
TLS.load_cert_chain("/tls/cert.pem", "/tls/key.pem")


def secret(name):
    return Path("/run/secrets", name).read_text().strip()


def token(realm, **fields):
    endpoint = f"{KEYCLOAK}/realms/{realm}/protocol/openid-connect/token"
    with urlopen(endpoint, urlencode(fields).encode(), context=TLS, timeout=10) as response:
        return json.load(response)["access_token"]


def require_tls():
    anonymous = ssl.create_default_context(cafile="/tls/ca.crt")
    for url in (ANTICHEAT + "/healthz", BACKEND + "/actuator/health", KEYCLOAK + "/realms/mycharacter"):
        with urlopen(url, context=TLS, timeout=5) as response:
            if response.status != 200:
                raise RuntimeError(f"Unhealthy endpoint: {url}")
        try:
            with urlopen(url, context=anonymous, timeout=5):
                raise RuntimeError(f"Client certificate not required: {url}")
        except HTTPError:
            raise RuntimeError(f"Anonymous TLS connection succeeded: {url}") from None
        except URLError as error:
            if not isinstance(error.reason, (ssl.SSLError, ConnectionResetError)):
                raise
        except (ssl.SSLError, ConnectionResetError, RemoteDisconnected):
            pass
    print("mTLS OK: all three services rejected clients without certificates")


def expect_unauthorized(request):
    try:
        with urlopen(request, context=TLS, timeout=5):
            raise RuntimeError(f"Expected HTTP 401: {request.full_url}")
    except HTTPError as error:
        if error.code != 401:
            raise


def check_jwt():
    action = Request(ANTICHEAT + "/api/v1/security/validate-action",
                     data=json.dumps({"playerId": 2**60 + secrets.randbits(59),
                                      "actionType": "DEMO_CHECK"}).encode(),
                     headers={"Content-Type": "application/json"})
    expect_unauthorized(action)
    jwt = token("mycharacter", client_id="backend-service", client_secret=secret("backend_client"),
                grant_type="client_credentials")
    auth = {"Authorization": "Bearer " + jwt}
    expect_unauthorized(Request(BACKEND + "/api/v1/character/me", headers=auth))
    action.add_header("Authorization", auth["Authorization"])
    with urlopen(action, context=TLS, timeout=10) as response:
        if json.load(response)["decision"] != "ALLOW":
            raise RuntimeError("Anticheat rejected demo action")
    print("JWT OK: 401 without token, 401 for wrong audience, ALLOW for backend-service")


def prepare_account():
    subject = DEMO / "subject"
    username = DEMO / "username"
    password = DEMO / "password"
    if not subject.exists():
        # Never adopt an existing account or change its password, even after a failed run.
        admin = token("master", grant_type="password", client_id="admin-cli",
                      username="admin", password=secret("keycloak_admin"))
        login = "demo-" + secrets.token_hex(6)
        value = secrets.token_urlsafe(18)
        login += "@example.test"
        payload = {"username": login, "email": login, "attributes": {"characterName": ["Путник"]}, "enabled": True,
                   "credentials": [{"type": "password", "value": value, "temporary": False}]}
        request = Request(KEYCLOAK + "/admin/realms/mycharacter/users", data=json.dumps(payload).encode(),
                          headers={"Authorization": "Bearer " + admin, "Content-Type": "application/json"})
        with urlopen(request, context=TLS, timeout=10) as response:
            if response.status != 201:
                raise RuntimeError("Could not create demo account")
            user_id = UUID(response.headers["Location"].rsplit("/", 1)[-1])
        username.write_text(login)
        password.write_text(value)
        subject.write_text(str(user_id))
    if not password.stat().st_size or str(UUID(subject.read_text())) != subject.read_text():
        raise RuntimeError("Incomplete demo credentials in .secure/demo")
    print(f"Login: {username.read_text()}  Password file: .secure/demo/password")


if __name__ == "__main__":
    os.umask(0o077)
    require_tls()
    check_jwt()
    prepare_account()
