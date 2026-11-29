"""Modelo de dados e consultas do lists-service (Pessoa C)."""
from common.utils import new_id, now_ms

SCHEMA = """
CREATE TABLE IF NOT EXISTS lists (
    id         TEXT PRIMARY KEY,
    owner_id   TEXT NOT NULL,
    name       TEXT NOT NULL,
    created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_lists_owner ON lists(owner_id);

CREATE TABLE IF NOT EXISTS list_posts (
    list_id  TEXT NOT NULL REFERENCES lists(id) ON DELETE CASCADE,
    post_id  TEXT NOT NULL,
    added_at INTEGER NOT NULL,
    PRIMARY KEY (list_id, post_id)
);
"""


def list_dto(conn, row) -> dict:
    post_ids = [r[0] for r in conn.execute(
        "SELECT post_id FROM list_posts WHERE list_id = ? ORDER BY added_at DESC", (row["id"],))]
    return {"id": row["id"], "name": row["name"], "post_ids": post_ids}


def get_lists(conn, owner_id):
    rows = conn.execute("SELECT * FROM lists WHERE owner_id = ? ORDER BY created_at", (owner_id,)).fetchall()
    return [list_dto(conn, r) for r in rows]


def get_list(conn, list_id, owner_id):
    """Só devolve a lista se pertencer a esta pessoa."""
    row = conn.execute("SELECT * FROM lists WHERE id = ? AND owner_id = ?", (list_id, owner_id)).fetchone()
    return list_dto(conn, row) if row else None


def create_list(conn, owner_id, name) -> dict:
    list_id = new_id()
    conn.execute("INSERT INTO lists (id, owner_id, name, created_at) VALUES (?, ?, ?, ?)",
                 (list_id, owner_id, name, now_ms()))
    return get_list(conn, list_id, owner_id)


def add_post(conn, list_id, post_id):
    conn.execute("INSERT OR IGNORE INTO list_posts (list_id, post_id, added_at) VALUES (?, ?, ?)",
                 (list_id, post_id, now_ms()))


def remove_post(conn, list_id, post_id):
    conn.execute("DELETE FROM list_posts WHERE list_id = ? AND post_id = ?", (list_id, post_id))


def delete_list(conn, list_id, owner_id) -> bool:
    return conn.execute("DELETE FROM lists WHERE id = ? AND owner_id = ?", (list_id, owner_id)).rowcount > 0
