import os
import ssl
from typing import Annotated

import jwt
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

issuer = os.environ["OIDC_ISSUER"]
tls = None
if directory := os.getenv("TLS_DIR"):
    tls = ssl.create_default_context(cafile=f"{directory}/ca.crt")
    tls.load_cert_chain(f"{directory}/cert.pem", f"{directory}/key.pem")

keys = jwt.PyJWKClient(os.environ["OIDC_JWKS_URL"], timeout=3, ssl_context=tls)
bearer = HTTPBearer(auto_error=False)


def require_backend(credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer)]) -> None:
    unauthorized = HTTPException(401, "Invalid access token", headers={"WWW-Authenticate": "Bearer"})
    if credentials is None:
        raise unauthorized
    try:
        token = credentials.credentials
        key = keys.get_signing_key_from_jwt(token)
        claims = jwt.decode(token, key.key, algorithms=["RS256"], issuer=issuer,
                            audience="anticheat-api", options={"require": ["exp", "sub"]})
    except jwt.PyJWKClientConnectionError as exc:
        raise HTTPException(503, "Signing keys unavailable") from exc
    except jwt.PyJWTError as exc:
        raise unauthorized from exc

    if claims.get("azp") != "backend-service" or "anticheat.validate" not in claims.get("scope", "").split():
        raise HTTPException(403, "Service permission required")
