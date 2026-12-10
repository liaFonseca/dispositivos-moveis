"""
users-service (Pessoa A): registo, login, perfis, pesquisa de utilizadores e seguir.
Documentação interativa: http://localhost:8001/docs
"""
import sqlite3
from typing import List, Optional

from fastapi import Depends, FastAPI, HTTPException, Response
from pydantic import BaseModel, Field

from common.auth import CurrentUser, optional_user, require_user
from common.database import get_db, init_db
from common.security import create_token, hash_password, verify_password
from common import services

from . import db

app = FastAPI(title="users-service", description="Utilizadores, autenticação e seguidores")


@app.on_event("startup")
def startup():
    init_db(db.SCHEMA)


# ---------- Modelos dos pedidos (validação automática do JSON) ----------

class RegisterRequest(BaseModel):
    username: str = Field(min_length=3, max_length=30)
    password: str = Field(min_length=4)
    description: str = ""
    interests: List[str] = []


class LoginRequest(BaseModel):
    username: str
    password: str


class UpdateProfileRequest(BaseModel):
    description: str = ""
    interests: List[str] = []


def auth_response(conn, user_id, username):
    return {"token": create_token(user_id, username), "user": db.get_user(conn, user_id, user_id)}


# ---------- Autenticação ----------

@app.post("/auth/register")
def register(body: RegisterRequest, conn: sqlite3.Connection = Depends(get_db)):
    username = body.username.strip()
    if db.get_by_username(conn, username):
        raise HTTPException(409, "Esse username já existe")
    user_id = db.create_user(conn, username, hash_password(body.password), body.description.strip(), body.interests)
    return auth_response(conn, user_id, username)


@app.post("/auth/login")
def login(body: LoginRequest, conn: sqlite3.Connection = Depends(get_db)):
    row = db.get_by_username(conn, body.username.strip())
    if row is None or not verify_password(body.password, row["password_hash"]):
        raise HTTPException(401, "Username ou password errados")
    return auth_response(conn, row["id"], row["username"])


# ---------- Utilizadores ----------
# NOTA: /users/me tem de vir ANTES de /users/{user_id}, senão "me" seria tratado como um id.

@app.get("/users/me")
def me(user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    found = db.get_user(conn, user.id, user.id)
    if found is None:
        raise HTTPException(404, "Utilizador não encontrado")
    return found

@app.get("/users/me/following")
def get_my_following(
        user: CurrentUser = Depends(require_user),
        conn: sqlite3.Connection = Depends(get_db),
):
    return db.get_following_users(conn, user.id, user.id)


@app.put("/users/me")
def update_me(body: UpdateProfileRequest, user: CurrentUser = Depends(require_user),
              conn: sqlite3.Connection = Depends(get_db)):
    db.update_profile(conn, user.id, body.description.strip(), body.interests)
    return db.get_user(conn, user.id, user.id)


@app.get("/users")
def search_users(q: str = "", viewer: Optional[CurrentUser] = Depends(optional_user),
                 conn: sqlite3.Connection = Depends(get_db)):
    return db.search(conn, q.strip(), viewer.id if viewer else None)


@app.get("/users/{user_id}")
def get_user(user_id: str, viewer: Optional[CurrentUser] = Depends(optional_user),
             conn: sqlite3.Connection = Depends(get_db)):
    found = db.get_user(conn, user_id, viewer.id if viewer else None)
    if found is None:
        raise HTTPException(404, "Utilizador não encontrado")
    return found


@app.post("/users/{user_id}/follow", status_code=204)
def follow(user_id: str, user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    if user_id == user.id:
        raise HTTPException(400, "Não te podes seguir a ti próprio")
    if not db.exists(conn, user_id):
        raise HTTPException(404, "Utilizador não encontrado")
    is_new_follow = db.follow(conn, user.id, user_id)

    if is_new_follow:
        services.notify(
            [user_id],
            "Novo seguidor",
            f"@{user.username} começou a seguir-te"
        )

    return Response(status_code=204)


@app.delete("/users/{user_id}/follow", status_code=204)
def unfollow(user_id: str, user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    db.unfollow(conn, user.id, user_id)
    return Response(status_code=204)


# ---------- Endpoints internos (só para os outros serviços; o gateway não os expõe) ----------

@app.get("/internal/users/{user_id}/context")
def user_context(user_id: str, conn: sqlite3.Connection = Depends(get_db)):
    """Usado pelo posts-service (feed personalizado e notificar seguidores)."""
    return db.context(conn, user_id)


@app.get("/health")
def health():
    return {"status": "ok", "service": "users"}
