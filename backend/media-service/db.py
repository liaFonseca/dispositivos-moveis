"""Modelo de dados do media-service (Pessoa B): registo dos ficheiros enviados."""
from common.utils import new_id, now_ms

SCHEMA = """
CREATE TABLE IF NOT EXISTS media (
    id           TEXT PRIMARY KEY,
    owner_id     TEXT NOT NULL,
    filename     TEXT NOT NULL,      -- nome do ficheiro guardado em /data/files
    content_type TEXT NOT NULL,
    size_bytes   INTEGER NOT NULL,
    created_at   INTEGER NOT NULL
);
"""


def add_media(conn, owner_id, extension, content_type, size_bytes):
    media_id = new_id()
    filename = f"{media_id}{extension}"
    conn.execute(
        "INSERT INTO media (id, owner_id, filename, content_type, size_bytes, created_at) VALUES (?, ?, ?, ?, ?, ?)",
        (media_id, owner_id, filename, content_type, size_bytes, now_ms()),
    )
    return media_id, filename


def get_by_filename(conn, filename):
    return conn.execute("SELECT * FROM media WHERE filename = ?", (filename,)).fetchone()
