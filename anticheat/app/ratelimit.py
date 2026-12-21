import threading
import time
from collections import defaultdict, deque
from dataclasses import dataclass
from typing import Callable, DefaultDict, Deque


@dataclass(frozen=True)
class Decision:
    allowed: bool
    retry_after_ms: int = 0
    reason: str | None = None
    message: str | None = None


class RateLimiter:

    def __init__(
        self,
        min_interval_ms: int,
        window_seconds: int,
        max_actions: int,
        clock: Callable[[], float] = time.monotonic,
    ) -> None:
        self._min_interval_ms = min_interval_ms
        self._window_ms = window_seconds * 1000
        self._max_actions = max_actions
        self._clock = clock
        self._history: DefaultDict[str, Deque[float]] = defaultdict(deque)
        self._lock = threading.Lock()
        self._last_cleanup_ms = 0.0

    def check(self, player_id: int, action_type: str, min_interval_ms: int | None = None) -> Decision:
        interval = min_interval_ms if min_interval_ms is not None else self._min_interval_ms
        key = f"{player_id}:{action_type}"
        now_ms = self._clock() * 1000

        with self._lock:
            self._cleanup_if_stale(now_ms)
            history = self._history[key]

            if history:
                elapsed_ms = now_ms - history[-1]
                if elapsed_ms < interval:
                    return Decision(
                        allowed=False,
                        retry_after_ms=int(interval - elapsed_ms),
                        reason="RATE_LIMIT",
                        message="Слишком часто: делайте паузу между действиями",
                    )

            while history and now_ms - history[0] >= self._window_ms:
                history.popleft()

            if len(history) >= self._max_actions:
                wait_ms = int(self._window_ms - (now_ms - history[0]))
                return Decision(
                    allowed=False,
                    retry_after_ms=max(wait_ms, 0),
                    reason="RATE_LIMIT",
                    message="Слишком часто: лимит действий в минуту исчерпан",
                )

            history.append(now_ms)

        return Decision(allowed=True)

    def _cleanup_if_stale(self, now_ms: float) -> None:
        if now_ms - self._last_cleanup_ms < self._window_ms:
            return
        self._last_cleanup_ms = now_ms
        for key in list(self._history):
            history = self._history[key]
            while history and now_ms - history[0] >= self._window_ms:
                history.popleft()
            if not history:
                del self._history[key]
