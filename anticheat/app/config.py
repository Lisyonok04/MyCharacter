import os
from dataclasses import dataclass
from functools import lru_cache


def _read_int(name: str, default: int) -> int:
    raw = os.getenv(name)
    if raw is None or not raw.strip():
        return default
    try:
        value = int(raw)
    except ValueError:
        return default
    return value if value > 0 else default


@dataclass(frozen=True)
class Settings:
    min_interval_ms: int
    window_seconds: int
    max_actions: int


@lru_cache
def get_settings() -> Settings:
    return Settings(
        min_interval_ms=_read_int("ANTI_CHEAT_MIN_INTERVAL_MS", 3000),
        window_seconds=_read_int("ANTI_CHEAT_WINDOW_SECONDS", 60),
        max_actions=_read_int("ANTI_CHEAT_MAX_ACTIONS", 10),
    )
