from fastapi import Depends, FastAPI
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field

from .config import get_settings
from .security import require_backend
from .ratelimit import RateLimiter

settings = get_settings()
rate_limiter = RateLimiter(
    min_interval_ms=settings.min_interval_ms,
    window_seconds=settings.window_seconds,
    max_actions=settings.max_actions,
)

app = FastAPI(
    title="My Character Anti-Cheat",
    version="0.1.0",
    description="Проверка частоты действий игрока перед начислением опыта.",
)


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
        content=body.model_dump(),
        headers={"Retry-After": str(retry_after_seconds)},
    )
