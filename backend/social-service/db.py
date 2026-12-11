"""Modelo de dados e consultas do social-service (Pessoa C): mensagens, partilhas e notificações."""
from common.utils import new_id, now_ms

SCHEMA = """
CREATE TABLE IF NOT EXISTS messages (
    id             TEXT PRIMARY KEY,
    from_user_id   TEXT NOT NULL,
    from_username  TEXT NOT NULL,
    to_user_id     TEXT NOT NULL,
    text           TEXT NOT NULL,
    shared_post_id TEXT,              -- preenchido quando a mensagem é uma partilha de publicação
    created_at     INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_messages_to ON messages(to_user_id);
CREATE INDEX IF NOT EXISTS idx_messages_from ON messages(from_user_id);

CREATE TABLE IF NOT EXISTS notifications (
    id         TEXT PRIMARY KEY,
    user_id    TEXT NOT NULL,         -- quem recebe
    title      TEXT NOT NULL,
    body       TEXT NOT NULL,
    post_id    TEXT,
    created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(user_id, created_at);
"""


def message_dto(row) -> dict:
    return {key: row[key] for key in
            ("id", "from_user_id", "from_username", "to_user_id", "text", "shared_post_id", "created_at")}


def get_user_messages(conn, user_id, limit=100):
    limit = max(1, min(limit, 100))

    rows = conn.execute(
        """
        WITH conversations AS (
            SELECT
                *,
                ROW_NUMBER() OVER (
                    PARTITION BY
                        CASE
                            WHEN from_user_id < to_user_id
                            THEN from_user_id
                            ELSE to_user_id
                        END,
                        CASE
                            WHEN from_user_id < to_user_id
                            THEN to_user_id
                            ELSE from_user_id
                        END
                    ORDER BY created_at DESC, id DESC
                ) AS position
            FROM messages
            WHERE from_user_id = ? OR to_user_id = ?
        )
        SELECT *
        FROM conversations
        WHERE position = 1
        ORDER BY created_at DESC, id DESC
        LIMIT ?
        """,
        (user_id, user_id, limit),
    ).fetchall()

    return [message_dto(row) for row in rows]


def get_messages(
        conn,
        user_id,
        other_user_id,
        limit=15,
        before_created_at=None,
        before_id=None,
        after_created_at=None,
        after_id=None,
):
    limit = max(1, min(limit, 15))

    # Não aceitar cursores incompletos ou paginação simultânea.
    if (before_created_at is None) != (before_id is None):
        raise ValueError("Cursor before incompleto")

    if (after_created_at is None) != (after_id is None):
        raise ValueError("Cursor after incompleto")

    if before_created_at is not None and after_created_at is not None:
        raise ValueError("Não podes usar before e after simultaneamente")

    query = """
        SELECT *
        FROM messages
        WHERE (
            (from_user_id = ? AND to_user_id = ?)
            OR
            (from_user_id = ? AND to_user_id = ?)
        )
    """

    params = [user_id, other_user_id, other_user_id, user_id]

    if after_created_at is not None:
        query += """
            AND (
                created_at > ?
                OR (created_at = ? AND id > ?)
            )
        """
        params.extend([
            after_created_at,
            after_created_at,
            after_id
        ])

        query += " ORDER BY created_at ASC, id ASC"

    elif before_created_at is not None:
        query += """
            AND (
                created_at < ?
                OR (created_at = ? AND id < ?)
            )
        """
        params.extend([
            before_created_at,
            before_created_at,
            before_id
        ])

        query += " ORDER BY created_at DESC, id DESC"

    else:
        query += " ORDER BY created_at DESC, id DESC"

    query += " LIMIT ?"
    params.append(limit)

    rows = conn.execute(query, params).fetchall()

    if after_created_at is not None:
        return [message_dto(row) for row in rows]

    return [message_dto(row) for row in reversed(rows)]


def send_message(conn, from_id, from_username, to_id, text, shared_post_id=None) -> dict:
    message_id = new_id()
    conn.execute(
        """INSERT INTO messages (id, from_user_id, from_username, to_user_id, text, shared_post_id, created_at)
           VALUES (?, ?, ?, ?, ?, ?, ?)""",
        (message_id, from_id, from_username, to_id, text, shared_post_id, now_ms()),
    )
    return message_dto(conn.execute("SELECT * FROM messages WHERE id = ?", (message_id,)).fetchone())


def add_notifications(conn, user_ids, title, body, post_id=None):
    created = now_ms()
    conn.executemany(
        "INSERT INTO notifications (id, user_id, title, body, post_id, created_at) VALUES (?, ?, ?, ?, ?, ?)",
        [(new_id(), uid, title, body, post_id, created) for uid in user_ids],
    )


def get_notifications(conn, user_id, since=0, limit=50):
    rows = conn.execute(
        "SELECT * FROM notifications WHERE user_id = ? AND created_at > ? ORDER BY created_at DESC LIMIT ?",
        (user_id, since, limit),
    ).fetchall()
    return [{key: r[key] for key in ("id", "title", "body", "post_id", "created_at")} for r in rows]
