"""
lists-service (Pessoa C): listas de favoritos com nome próprio.
Documentação interativa: http://localhost:8005/docs
"""
import sqlite3

from fastapi import Depends, FastAPI, HTTPException, Response
from pydantic import BaseModel, Field

from common.auth import CurrentUser, require_user
from common.database import get_db, init_db

from . import db

app = FastAPI(title="lists-service", description="Listas de favoritos")


@app.on_event("startup")
def startup():
    init_db(db.SCHEMA)


class CreateListRequest(BaseModel):
    name: str = Field(min_length=1, max_length=60)


class AddToListRequest(BaseModel):
    post_id: str


def own_list_or_404(conn, list_id, user_id):
    found = db.get_list(conn, list_id, user_id)
    if found is None:
        raise HTTPException(404, "Lista não encontrada")
    return found


@app.get("/lists")
def my_lists(user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    return db.get_lists(conn, user.id)


@app.post("/lists")
def create_list(body: CreateListRequest, user: CurrentUser = Depends(require_user),
                conn: sqlite3.Connection = Depends(get_db)):
    return db.create_list(conn, user.id, body.name.strip())


@app.post("/lists/{list_id}/posts")
def add_to_list(list_id: str, body: AddToListRequest, user: CurrentUser = Depends(require_user),
                conn: sqlite3.Connection = Depends(get_db)):
    own_list_or_404(conn, list_id, user.id)
    db.add_post(conn, list_id, body.post_id)
    return db.get_list(conn, list_id, user.id)


@app.delete("/lists/{list_id}/posts/{post_id}")
def remove_from_list(list_id: str, post_id: str, user: CurrentUser = Depends(require_user),
                     conn: sqlite3.Connection = Depends(get_db)):
    own_list_or_404(conn, list_id, user.id)
    db.remove_post(conn, list_id, post_id)
    return db.get_list(conn, list_id, user.id)


@app.delete("/lists/{list_id}", status_code=204)
def delete_list(list_id: str, user: CurrentUser = Depends(require_user), conn: sqlite3.Connection = Depends(get_db)):
    if not db.delete_list(conn, list_id, user.id):
        raise HTTPException(404, "Lista não encontrada")
    return Response(status_code=204)


@app.get("/health")
def health():
    return {"status": "ok", "service": "lists"}
