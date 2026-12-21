import logging
from uuid import UUID, uuid4

from fastapi import Depends, FastAPI, Request, Response
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from prometheus_client import CONTENT_TYPE_LATEST, Counter, generate_latest
from pydantic import BaseModel, Field
from starlette.exceptions import HTTPException

from .config import get_settings
from .ratelimit import RateLimiter
from .security import require_backend, tls

settings = get_settings()
rate_limiter = RateLimiter(
    min_interval_ms=settings.min_interval_ms,
    window_seconds=settings.window_seconds,
    max_actions=settings.max_actions,
)

app = FastAPI(
    docs_url=None if tls else "/docs",
    redoc_url=None if tls else "/redoc",
    openapi_url=None if tls else "/openapi.json",
    title="My Character Anti-Cheat",
    version="0.1.0",
    description="Проверка частоты действий игрока перед начислением опыта.",
)


audit = logging.getLogger("uvicorn.error")
failures = Counter("mc_security_responses", "Security and availability errors", ["status"])
FAILURE_CODES = (401, 403, 429, 500, 503)
for status in FAILURE_CODES:
    failures.labels(str(status))


@app.middleware("http")
async def audit_request(request: Request, call_next):
    try:
        request_id = str(UUID(request.headers.get("X-Request-ID", "")))
    except ValueError:
        request_id = str(uuid4())
    try:
        response = await call_next(request)
    except Exception as exc:
        audit.error("Unexpected failure type=%s requestId=%s", type(exc).__name__, request_id)
        response = JSONResponse({"status": 500, "message": "Internal server error"}, 500)
    response.headers["X-Request-ID"] = request_id
    if response.status_code in FAILURE_CODES:
        failures.labels(str(response.status_code)).inc()
        audit.warning("audit action=request status=%s requestId=%s", response.status_code, request_id)
    return response


@app.exception_handler(HTTPException)
async def http_error(request: Request, exc: HTTPException):
    return JSONResponse({"status": exc.status_code, "message": exc.detail}, exc.status_code, headers=exc.headers)


@app.exception_handler(RequestValidationError)
async def invalid_input(request: Request, exc: RequestValidationError):
    return JSONResponse({"status": 422, "message": "Invalid action"}, 422)


if tls:
    @app.get("/metrics", include_in_schema=False)
    def metrics():
        return Response(generate_latest(), headers={"Content-Type": CONTENT_TYPE_LATEST})


class ValidateActionRequest(BaseModel):
    playerId: int = Field(..., ge=1, description="ID игрока")
    actionType: str = Field(
        ..., min_length=1, max_length=64, description="Тип действия, например COMPLETE_TASK"
    )
    actionId: int | None = Field(None, description="ID объекта действия (квест), для логов")
    clientTs: int | None = Field(None, description="Момент действия на клиенте, мс")
    minIntervalMs: int | None = Field(None, ge=1)


class DecisionResponse(BaseModel):
    decision: str = Field(..., description="ALLOW или BLOCK")
    reason: str | None = Field(None, description="Причина отказа")
    retryAfterMs: int = Field(0, description="Через сколько мс можно повторить")
    message: str | None = Field(None, description="Сообщение для пользователя")


@app.get("/healthz")
def healthz() -> dict[str, str]:
    return {"status": "ok"}


@app.post(
    "/api/v1/security/validate-action",
    response_model=DecisionResponse,
    dependencies=[Depends(require_backend)],
    summary="Проверить частоту действия игрока",
)
def validate_action(payload: ValidateActionRequest) -> JSONResponse:
    decision = rate_limiter.check(payload.playerId, payload.actionType, payload.minIntervalMs)

    body = DecisionResponse(
        decision="ALLOW" if decision.allowed else "BLOCK",
        reason=decision.reason,
        retryAfterMs=decision.retry_after_ms,
        message=decision.message,
    )

    if decision.allowed:
        return JSONResponse(status_code=200, content=body.model_dump())

    retry_after_seconds = max((decision.retry_after_ms + 999) // 1000, 1)
    return JSONResponse(
        status_code=429,
        content={"status": 429, **body.model_dump()},
        headers={"Retry-After": str(retry_after_seconds)},
    )
