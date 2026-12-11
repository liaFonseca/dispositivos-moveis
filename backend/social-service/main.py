"""
social-service (Pessoa C): mensagens entre utilizadores, partilha de publicações e notificações.
Documentação interativa: http://localhost:8006/docs
"""
import sqlite3
from typing import List, Optional

from fastapi import BackgroundTasks, Depends, FastAPI, HTTPException, Response
from pydantic import BaseModel, Field

from common.auth import CurrentUser, require_user
from common.database import get_db, init_db
from common import services

from . import db

app = FastAPI(title="social-service", description="Mensagens, partilhas e notificações")


@app.on_event("startup")
def startup():
    init_db(db.SCHEMA)


class SendMessageRequest(BaseModel):
    to_user_id: str
    text: str = Field(min_length=1, max_length=2000)
    shared_post_id: Optional[str] = None


class NotifyRequest(BaseModel):
    user_ids: List[str]
    title: str
    body: str
    post_id: Optional[str] = None

@app.get("/social/messages")
def my_messages(
        other_user_id: Optional[str] = None,
        limit: int = 100,
        before_created_at: Optional[int] = None,
        before_id: Optional[str] = None,
        after_created_at: Optional[int] = None,
        after_id: Optional[str] = None,
        user: CurrentUser = Depends(require_user),
        conn: sqlite3.Connection = Depends(get_db),
):
    if other_user_id is None:
        if (
                before_created_at is not None
                or before_id is not None
                or after_created_at is not None
                or after_id is not None
        ):
            raise HTTPException(400, "Cursor de paginação sem conversa")

        return db.get_user_messages(conn, user.id, limit)

    if other_user_id == user.id:
        raise HTTPException(
            400,
            "Não podes abrir uma conversa contigo próprio"
        )

    if (before_created_at is None) != (before_id is None):
        raise HTTPException(400, "Cursor anterior incompleto")

    if (after_created_at is None) != (after_id is None):
        raise HTTPException(400, "Cursor posterior incompleto")

    if before_created_at is not None and after_created_at is not None:
        raise HTTPException(400, "Não podes usar os dois cursores ao mesmo tempo")

    return db.get_messages(
        conn,
        user.id,
        other_user_id,
        limit,
        before_created_at,
        before_id,
        after_created_at,
        after_id,
    )

def notify_shared_post_author(
        post_id: str,
        actor_id: str,
        actor_username: str,
        recipient_id: str
):
    post = services.call("GET", f"{services.POSTS_URL}/posts/{post_id}")

    if not post:
        return

    author_id = post.get("author_id")

    if author_id and author_id != actor_id and author_id != recipient_id:
        services.notify(
            [author_id],
            "A tua publicação foi partilhada",
            f"@{actor_username} partilhou a tua publicação",
            post_id
        )

@app.post("/social/messages")
def send_message(body: SendMessageRequest, background: BackgroundTasks, user: CurrentUser = Depends(require_user),
                 conn: sqlite3.Connection = Depends(get_db)):
    """Mensagem normal ou partilha de uma publicação (quando traz shared_post_id)."""
    if body.to_user_id == user.id:
        raise HTTPException(400, "Não podes enviar mensagens a ti próprio")
    message = db.send_message(conn, user.id, user.username, body.to_user_id, body.text.strip(), body.shared_post_id)
    title = "Partilharam uma publicação contigo" if body.shared_post_id else "Nova mensagem"
    db.add_notifications(conn, [body.to_user_id], title, f"@{user.username}: {body.text.strip()[:60]}",
                         body.shared_post_id)
    if body.shared_post_id:
        background.add_task(notify_shared_post_author, body.shared_post_id,user.id,user.username,body.to_user_id)
    return message


@app.get("/social/notifications")
def my_notifications(since: int = 0, user: CurrentUser = Depends(require_user),
                     conn: sqlite3.Connection = Depends(get_db)):
    """Usado pelo NotificationWorker da app: devolve só o que é mais recente do que 'since' (epoch ms)."""
    return db.get_notifications(conn, user.id, since)


# ---------- Endpoint interno: os outros serviços criam notificações aqui ----------

@app.post("/internal/notifications", status_code=204)
def create_notifications(body: NotifyRequest, conn: sqlite3.Connection = Depends(get_db)):
    db.add_notifications(conn, body.user_ids, body.title, body.body, body.post_id)
    return Response(status_code=204)


@app.get("/health")
def health():
    return {"status": "ok", "service": "social"}
