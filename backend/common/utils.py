import json
import time
import uuid


def now_ms() -> int:
    """Data/hora atual em milissegundos (o mesmo formato que a app usa: epoch millis)."""
    return int(time.time() * 1000)


def new_id() -> str:
    return str(uuid.uuid4())


def to_json(value) -> str:
    return json.dumps(value)


def from_json(text, default=None):
    try:
        return json.loads(text) if text else default
    except (TypeError, ValueError):
        return default
