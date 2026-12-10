"""
Chamadas HTTP entre micro-serviços, com DEGRADAÇÃO GRACIOSA:
se o outro serviço estiver em baixo ou demorar, devolve None em vez de rebentar.
Quem chama decide o que fazer sem essa informação (ex.: feed sem personalização).
"""
import json
import logging
import os
import urllib.error
import urllib.request

log = logging.getLogger("services")

USERS_URL = os.getenv("USERS_URL", "http://users-service:8000")
POSTS_URL = os.getenv("POSTS_URL", "http://posts-service:8000")
INTERACTIONS_URL = os.getenv("INTERACTIONS_URL", "http://interactions-service:8000")
SOCIAL_URL = os.getenv("SOCIAL_URL", "http://social-service:8000")


def call(method: str, url: str, body=None, timeout: float = 2.0):
    data = json.dumps(body).encode() if body is not None else None
    request = urllib.request.Request(url, data=data, method=method)
    request.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            raw = response.read()
            return json.loads(raw) if raw else {}
    except (urllib.error.URLError, TimeoutError, ValueError, OSError) as error:
        log.warning("Serviço indisponível (%s %s): %s", method, url, error)
        return None


def notify(user_ids, title: str, body: str, post_id=None) -> None:
    """Cria notificações no social-service (usado por outros serviços)."""
    ids = [u for u in set(user_ids) if u]
    if ids:
        call("POST", f"{SOCIAL_URL}/internal/notifications",
             {"user_ids": ids, "title": title, "body": body, "post_id": post_id})

