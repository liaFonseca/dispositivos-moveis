"""
posts-service (Pessoa B): publicações, feed, pesquisa, visualizações e estatísticas.
Documentação interativa: http://localhost:8002/docs
"""
import sqlite3
from typing import List, Optional

from fastapi import BackgroundTasks, Depends, FastAPI, HTTPException, Response
from pydantic import BaseModel, Field

from common import services
from common.auth import CurrentUser, optional_user, require_user
from common.database import add_column_if_missing, get_db, init_db

from . import db

app = FastAPI(title="posts-service", description="Publicações, feed, pesquisa e estatísticas")

CATEGORIES = {"MONTANHA", "PRAIA", "CIDADE", "TRILHO", "NATUREZA", "MONUMENTO"}
TYPES = {"FOTO", "CAMINHADA", "CORRIDA", "MIRADOURO"}
DIFFICULTIES = {"FACIL", "MEDIO", "DIFICIL"}

@app.on_event("startup")
def startup():
    init_db(db.SCHEMA)
    # Bases de dados criadas antes destas colunas existirem
    add_column_if_missing("posts", "location_name", "TEXT")
    add_column_if_missing("posts", "duration_seconds", "INTEGER")
    add_column_if_missing("posts", "difficulty", "TEXT")


class CreatePostRequest(BaseModel):
    title: str = Field(min_length=1, max_length=120)
    description: str = ""
    category: str
    type: str
    photo_url: Optional[str] = None
    latitude: Optional[float] = None
    longitude: Optional[float] = None
    location_name: Optional[str] = None
    distance_meters: Optional[float] = Field(default=None, ge=0)
    duration_seconds: Optional[int] = Field(default=None, ge=0)
    difficulty: Optional[str] = None


class InteractionSummary(BaseModel):
    likes: int
    comments_count: int
    rating_avg: float
    rating_count: int
    rating_histogram: List[int]

class PostsByIdsRequest(BaseModel):
    post_ids: List[str]

# ---------- Feed e pesquisa (abertos a visitantes) ----------
# NOTA: as rotas fixas (/posts/feed, /posts/by-user, /posts/stats) vêm ANTES de /posts/{post_id}.

@app.get("/posts/feed")
def get_feed(sort: str = "popular", category: Optional[str] = None,
             viewer: Optional[CurrentUser] = Depends(optional_user), conn: sqlite3.Connection = Depends(get_db)):
    interests, following = None, None
    if viewer:
        # Pede ao users-service os interesses e quem a pessoa segue.
        # Se o users-service estiver em baixo -> context = None -> feed por popularidade (degradação graciosa).
        context = services.call("GET", f"{services.USERS_URL}/internal/users/{viewer.id}/context")
        if context:
            interests, following = context.get("interests"), context.get("following")
    return db.feed(conn, sort, category, interests, following)


@app.get("/posts")
def search_posts(q: Optional[str] = None, category: Optional[str] = None, sort: str = "date",
                 conn: sqlite3.Connection = Depends(get_db)):
    return db.list_posts(conn, query=q, category=category, sort=sort)

@app.post("/posts/by-ids")
def posts_by_ids(body: PostsByIdsRequest,
                 conn: sqlite3.Connection = Depends(get_db)):
    return db.get_posts_by_ids(conn, body.post_ids)

@app.get("/posts/by-user/{user_id}")
def posts_by_user(user_id: str, conn: sqlite3.Connection = Depends(get_db)):
    return db.list_posts(conn, author_id=user_id, sort="date")


@app.get("/posts/stats/{user_id}")
def user_stats(user_id: str, conn: sqlite3.Connection = Depends(get_db)):
    return db.stats(conn, user_id)


@app.get("/posts/{post_id}")
def get_post(post_id: str, conn: sqlite3.Connection = Depends(get_db)):
    post = db.get_post(conn, post_id)
    if post is None:
        raise HTTPException(404, "Publicação não encontrada")
    return post


@app.post("/posts/{post_id}/view", status_code=204)
def register_view(post_id: str, viewer: Optional[CurrentUser] = Depends(optional_user),
                  conn: sqlite3.Connection = Depends(get_db)):
    """Uma visualização por utilizador registado (abrir a mesma publicação outra vez não conta)."""
    if not db.post_exists(conn, post_id):
        raise HTTPException(404, "Publicação não encontrada")
    db.add_view(conn, post_id, viewer.id if viewer else None)
    return Response(status_code=204)


# ---------- Publicar (só registados) ----------

@app.post("/posts")
def create_post(body: CreatePostRequest, background: BackgroundTasks,
                user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    if body.category.upper() not in CATEGORIES:
        raise HTTPException(422, f"Categoria inválida. Opções: {sorted(CATEGORIES)}")
    if body.type.upper() not in TYPES:
        raise HTTPException(422, f"Tipo inválido. Opções: {sorted(TYPES)}")

    if body.difficulty is not None and body.difficulty.upper() not in DIFFICULTIES:
        raise HTTPException(422, f"Dificuldade inválida. Opções: {sorted(DIFFICULTIES)}")

    post_id = db.create_post(conn, user.id, user.username, body.model_dump())
    conn.commit()
    # Depois de responder à app, avisa os seguidores (em background, não atrasa a publicação)
    background.add_task(notify_followers, user.id, user.username, post_id, body.title)
    return db.get_post(conn, post_id)


def notify_followers(author_id: str, author_username: str, post_id: str, title: str):
    context = services.call("GET", f"{services.USERS_URL}/internal/users/{author_id}/context")
    if context:
        services.notify(context.get("followers", []), "Nova publicação",
                        f"@{author_username} publicou \"{title}\"", post_id)


# ---------- Endpoints internos ----------

@app.put("/internal/posts/{post_id}/interactions", status_code=204)
def update_interactions(post_id: str, body: InteractionSummary, conn: sqlite3.Connection = Depends(get_db)):
    """Chamado pelo interactions-service sempre que há um comentário, like ou avaliação."""
    db.update_interactions(conn, post_id, body.model_dump())
    return Response(status_code=204)


@app.get("/health")
def health():
    return {"status": "ok", "service": "posts"}
