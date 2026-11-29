"""Modelo de dados e consultas do interactions-service (Pessoa C)."""
from common.utils import new_id, now_ms

SCHEMA = """
CREATE TABLE IF NOT EXISTS comments (
    id              TEXT PRIMARY KEY,
    post_id         TEXT NOT NULL,
    author_id       TEXT NOT NULL,
    author_username TEXT NOT NULL,
    text            TEXT NOT NULL,
    created_at      INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_comments_post ON comments(post_id);

CREATE TABLE IF NOT EXISTS ratings (
    post_id    TEXT NOT NULL,
    user_id    TEXT NOT NULL,
    stars      INTEGER NOT NULL CHECK (stars BETWEEN 0 AND 5),
    created_at INTEGER NOT NULL,
    PRIMARY KEY (post_id, user_id)          -- cada pessoa avalia cada publicação uma vez (pode alterar)
);

CREATE TABLE IF NOT EXISTS likes (
    post_id    TEXT NOT NULL,
    user_id    TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (post_id, user_id)
);
"""


def comment_dto(row) -> dict:
    return {
        "id": row["id"],
        "post_id": row["post_id"],
        "author_id": row["author_id"],
        "author_username": row["author_username"],
        "text": row["text"],
        "created_at": row["created_at"],
    }


def get_comments(conn, post_id):
    rows = conn.execute("SELECT * FROM comments WHERE post_id = ? ORDER BY created_at", (post_id,)).fetchall()
    return [comment_dto(r) for r in rows]


def add_comment(conn, post_id, author_id, author_username, text) -> dict:
    comment_id = new_id()
    conn.execute(
        "INSERT INTO comments (id, post_id, author_id, author_username, text, created_at) VALUES (?, ?, ?, ?, ?, ?)",
        (comment_id, post_id, author_id, author_username, text, now_ms()),
    )
    return comment_dto(conn.execute("SELECT * FROM comments WHERE id = ?", (comment_id,)).fetchone())


def rate(conn, post_id, user_id, stars):
    conn.execute(
        """INSERT INTO ratings (post_id, user_id, stars, created_at) VALUES (?, ?, ?, ?)
           ON CONFLICT(post_id, user_id) DO UPDATE SET stars = excluded.stars, created_at = excluded.created_at""",
        (post_id, user_id, stars, now_ms()),
    )


def like(conn, post_id, user_id):
    conn.execute("INSERT OR IGNORE INTO likes (post_id, user_id, created_at) VALUES (?, ?, ?)",
                 (post_id, user_id, now_ms()))


def unlike(conn, post_id, user_id):
    conn.execute("DELETE FROM likes WHERE post_id = ? AND user_id = ?", (post_id, user_id))


def summary(conn, post_id) -> dict:
    """Totais de uma publicação, enviados ao posts-service para o feed e o dashboard."""
    comments = conn.execute("SELECT COUNT(*) FROM comments WHERE post_id = ?", (post_id,)).fetchone()[0]
    likes = conn.execute("SELECT COUNT(*) FROM likes WHERE post_id = ?", (post_id,)).fetchone()[0]
    histogram = [0] * 6
    for row in conn.execute("SELECT stars, COUNT(*) AS n FROM ratings WHERE post_id = ? GROUP BY stars", (post_id,)):
        histogram[row["stars"]] = row["n"]
    count = sum(histogram)
    average = sum(stars * n for stars, n in enumerate(histogram)) / count if count else 0.0
    return {
        "likes": likes,
        "comments_count": comments,
        "rating_avg": round(average, 2),
        "rating_count": count,
        "rating_histogram": histogram,
    }


def my_interaction(conn, post_id, user_id) -> dict:
    """O que ESTE utilizador já fez nesta publicação (para a app pintar o coração e as estrelas)."""
    liked = conn.execute("SELECT 1 FROM likes WHERE post_id = ? AND user_id = ?", (post_id, user_id)).fetchone()
    rating = conn.execute("SELECT stars FROM ratings WHERE post_id = ? AND user_id = ?", (post_id, user_id)).fetchone()
    return {"liked": liked is not None, "stars": rating["stars"] if rating else None}
