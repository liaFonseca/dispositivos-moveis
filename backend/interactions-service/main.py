"""
interactions-service (Pessoa C): comentários, avaliações (0-5 estrelas) e likes.
Documentação interativa: http://localhost:8004/docs
"""
import sqlite3

from fastapi import BackgroundTasks, Depends, FastAPI, Response
from pydantic import BaseModel, Field

from common import services
from common.auth import CurrentUser, require_user
from common.database import connect, get_db, init_db

from . import db

app = FastAPI(title="interactions-service", description="Comentários, estrelas e likes")


@app.on_event("startup")
def startup():
    init_db(db.SCHEMA)


class CommentRequest(BaseModel):
    text: str = Field(min_length=1, max_length=1000)


class RatingRequest(BaseModel):
    stars: int = Field(ge=0, le=5)


def sync_with_posts(post_id: str):
    """
    Envia os novos totais ao posts-service (para o feed ordenar por rating/interações).
    Corre em background. Se o posts-service estiver em baixo, a interação fica guardada na mesma
    e os totais são corrigidos na próxima interação (degradação graciosa).
    """
    conn = connect()
    try:
        summary = db.summary(conn, post_id)
    finally:
        conn.close()
    services.call("PUT", f"{services.POSTS_URL}/internal/posts/{post_id}/interactions", summary)


def notify_author(post_id: str, actor_id: str, title: str, body: str):
    post = services.call("GET", f"{services.POSTS_URL}/posts/{post_id}")
    if post and post.get("author_id") != actor_id:
        services.notify([post["author_id"]], title, body, post_id)


# ---------- Comentários ----------

@app.get("/interactions/posts/{post_id}/comments")
def get_comments(post_id: str, conn: sqlite3.Connection = Depends(get_db)):
    return db.get_comments(conn, post_id)


@app.post("/interactions/posts/{post_id}/comments")
def add_comment(post_id: str, body: CommentRequest, background: BackgroundTasks,
                user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    comment = db.add_comment(conn, post_id, user.id, user.username, body.text.strip())
    conn.commit()
    background.add_task(sync_with_posts, post_id)
    background.add_task(notify_author, post_id, user.id, "Novo comentário",
                        f"@{user.username} comentou: {body.text.strip()[:60]}")
    return comment


# ---------- Avaliações e likes ----------

@app.put("/interactions/posts/{post_id}/rating", status_code=204)
def rate(post_id: str, body: RatingRequest, background: BackgroundTasks,
         user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    db.rate(conn, post_id, user.id, body.stars)
    conn.commit()
    background.add_task(sync_with_posts, post_id)
    if body.stars > 0:
        background.add_task(notify_author, post_id, user.id, "Nova avaliação", f"@{user.username} avaliou a tua publicação com {body.stars} estrelas")
    return Response(status_code=204)


@app.post("/interactions/posts/{post_id}/like", status_code=204)
def like(post_id: str, background: BackgroundTasks,
         user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    db.like(conn, post_id, user.id)
    conn.commit()
    background.add_task(sync_with_posts, post_id)
    background.add_task(notify_author, post_id, user.id, "Novo gosto", f"@{user.username} gostou da tua publicação")
    return Response(status_code=204)


@app.delete("/interactions/posts/{post_id}/like", status_code=204)
def unlike(post_id: str, background: BackgroundTasks,
           user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    db.unlike(conn, post_id, user.id)
    conn.commit()
    background.add_task(sync_with_posts, post_id)
    return Response(status_code=204)


@app.get("/interactions/posts/{post_id}/me")
def my_interaction(post_id: str, user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    """Se já dei gosto e quantas estrelas dei a esta publicação."""
    return db.my_interaction(conn, post_id, user.id)


@app.get("/interactions/posts/{post_id}/summary")
def summary(post_id: str, conn: sqlite3.Connection = Depends(get_db)):
    """Totais de uma publicação (útil para testar no /docs)."""
    return db.summary(conn, post_id)


@app.get("/health")
def health():
    return {"status": "ok", "service": "interactions"}
