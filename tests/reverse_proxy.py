"""HTTP smoke tests for a disposable MyCharacter dev or TLS stack."""
import argparse
from http.client import HTTPConnection, HTTPSConnection
import json
import ssl
from urllib.parse import urlsplit


def check(app, auth, ca_file, check_limits):
    tls = app.startswith("https://")
    context = ssl.create_default_context(cafile=ca_file)

    def request(origin, path, expected, method="GET", body=None):
        target = urlsplit(origin)
        if target.scheme == "https":
            conn = HTTPSConnection(target.netloc, timeout=10, context=context)
        else:
            conn = HTTPConnection(target.netloc, timeout=10)
        try:
            conn.request(method, path, body)
            response = conn.getresponse()
            data = response.read()
            if expected is None:
                return response.status
            assert response.status == expected, (path, response.status, expected)
            return response.headers, data
        finally:
            conn.close()

    headers, page = request(app, "/", 200)
    assert b'id="root"' in page and request(app, "/profile", 200)[1] == page
    assert headers["X-Request-ID"] and auth in headers["Content-Security-Policy"]
    assert headers["X-Content-Type-Options"] == "nosniff"
    request(app, "/api/v1/character/me", 401)
    assert request(app, "/admin", 200)[1] == page
    request(app, "/api/v1/admin", 401)
    request(app, "/api/v1/dev/reset", 404, "POST")
    request(app, "/api/v1/character/me", 413, "POST", b"x" * (8192 + 1))
    for path in ("/actuator/health", "/swagger-ui/index.html", "/v3/api-docs", "/status", "/metrics"):
        request(app, path, 404)
    realm = "/realms/mycharacter"
    document = json.loads(request(auth, realm + "/.well-known/openid-configuration", 200)[1])
    assert document["issuer"] == auth + realm
    assert document["token_endpoint"] == auth + realm + "/protocol/openid-connect/token"
    if tls:
        assert headers["Strict-Transport-Security"]
        for path in ("/admin/", "/realms/master/", "/metrics", "/health/ready", "/status"):
            request(auth, path, 404)
        for origin in (app, auth):
            redirect, _ = request(origin.replace("https:", "http:"), "/a?b=c", 308)
            assert redirect["Location"] == origin + "/a?b=c"
    else:
        request(auth, "/realms/master/.well-known/openid-configuration", 200)
    if check_limits:
        # Empty form submissions on a disposable stack. Do this after browser tests.
        for action in ("authenticate", "registration"):
            path = realm + "/login-actions/" + action
            codes = [request(auth, path, None, "POST") for _ in range(8)]
            assert 429 in codes, (action, codes)
    print("Reverse proxy OK", app, auth)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--app", default="http://localhost:3000")
    parser.add_argument("--auth", default="http://localhost:8180")
    parser.add_argument("--ca-file")
    parser.add_argument("--check-limits", action="store_true")
    check(**vars(parser.parse_args()))
