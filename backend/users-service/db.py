"""Modelo de dados e consultas do users-service (Pessoa A)."""
from common.utils import from_json, new_id, now_ms, to_json

SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
    id            TEXT PRIMARY KEY,
    username      TEXT NOT NULL UNIQUE COLLATE NOCASE,
    password_hash TEXT NOT NULL,
    description   TEXT NOT NULL DEFAULT '',
    interests     TEXT NOT NULL DEFAULT '[]',   -- lista JSON de categorias, ex.: ["MONTANHA","PRAIA"]
    created_at    INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS follows (
    follower_id TEXT NOT NULL REFERENCES users(id),
    followed_id TEXT NOT NULL REFERENCES users(id),
    created_at  INTEGER NOT NULL,
    PRIMARY KEY (follower_id, followed_id)
);
"""


def create_user(conn, username, password_hash, description, interests):
    user_id = new_id()
    conn.execute(
        "INSERT INTO users (id, username, password_hash, description, interests, created_at) VALUES (?, ?, ?, ?, ?, ?)",
        (user_id, username, password_hash, description, to_json(interests), now_ms()),
    )
    return user_id


def get_by_username(conn, username):
    return conn.execute("SELECT * FROM users WHERE username = ?", (username,)).fetchone()


def exists(conn, user_id) -> bool:
    return conn.execute("SELECT 1 FROM users WHERE id = ?", (user_id,)).fetchone() is not None


def to_dto(conn, row, viewer_id=None) -> dict:
    """Converte uma linha da BD no JSON que a app espera (UserDto)."""
    followers = conn.execute("SELECT COUNT(*) FROM follows WHERE followed_id = ?", (row["id"],)).fetchone()[0]
    following = conn.execute("SELECT COUNT(*) FROM follows WHERE follower_id = ?", (row["id"],)).fetchone()[0]
    followed_by_me = False
    if viewer_id:
        followed_by_me = conn.execute(
            "SELECT 1 FROM follows WHERE follower_id = ? AND followed_id = ?", (viewer_id, row["id"])
        ).fetchone() is not None
    return {
        "id": row["id"],
        "username": row["username"],
        "description": row["description"],
        "interests": from_json(row["interests"], []),
        "followers": followers,
        "following": following,
        "is_followed_by_me": followed_by_me,
    }


def get_user(conn, user_id, viewer_id=None):
    row = conn.execute("SELECT * FROM users WHERE id = ?", (user_id,)).fetchone()
    return to_dto(conn, row, viewer_id) if row else None


def search(conn, query, viewer_id=None, limit=30):
    rows = conn.execute(
        "SELECT * FROM users WHERE username LIKE ? ORDER BY username LIMIT ?", (f"%{query}%", limit)
    ).fetchall()
    return [to_dto(conn, r, viewer_id) for r in rows]


def update_profile(conn, user_id, description, interests):
    conn.execute(
        "UPDATE users SET description = ?, interests = ? WHERE id = ?", (description, to_json(interests), user_id)
    )


def follow(conn, follower_id, followed_id):
    cursor = conn.execute(
        "INSERT OR IGNORE INTO follows (follower_id, followed_id, created_at) VALUES (?, ?, ?)",
        (follower_id, followed_id, now_ms()),
    )
    return cursor.rowcount > 0


def unfollow(conn, follower_id, followed_id):
    conn.execute("DELETE FROM follows WHERE follower_id = ? AND followed_id = ?", (follower_id, followed_id))


def context(conn, user_id) -> dict:
    """Informação que OUTROS serviços pedem: interesses, quem segue e quem o segue."""
    row = conn.execute("SELECT interests FROM users WHERE id = ?", (user_id,)).fetchone()
    following = [r[0] for r in conn.execute("SELECT followed_id FROM follows WHERE follower_id = ?", (user_id,))]
    followers = [r[0] for r in conn.execute("SELECT follower_id FROM follows WHERE followed_id = ?", (user_id,))]
    return {
        "interests": from_json(row["interests"], []) if row else [],
        "following": following,
        "followers": followers,
    }

def get_following_users(conn, user_id, viewer_id=None):
    rows = conn.execute(
        """
        SELECT users.*
        FROM users
        INNER JOIN follows ON users.id = follows.followed_id
        WHERE follows.follower_id = ?
        ORDER BY users.username
        """,
        (user_id,),
    ).fetchall()

    return [to_dto(conn, row, viewer_id) for row in rows]
