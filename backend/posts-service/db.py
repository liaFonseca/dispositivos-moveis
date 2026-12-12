"""Modelo de dados e consultas do posts-service (Pessoa B)."""
from common.utils import from_json, new_id, now_ms, to_json

SCHEMA = """
CREATE TABLE IF NOT EXISTS posts (
    id               TEXT PRIMARY KEY,
    author_id        TEXT NOT NULL,
    author_username  TEXT NOT NULL,
    title            TEXT NOT NULL,
    description      TEXT NOT NULL DEFAULT '',
    category         TEXT NOT NULL,          -- MONTANHA, PRAIA, CIDADE, TRILHO, NATUREZA, MONUMENTO
    type             TEXT NOT NULL,          -- FOTO, CAMINHADA, CORRIDA, MIRADOURO
    photo_url        TEXT,
    latitude         REAL,
    longitude        REAL,
    location_name    TEXT,                   -- ex.: "Trofa, Portugal" (a app descobre o nome a partir do GPS)
    distance_meters  REAL,                   -- caminhada/corrida: distância percorrida
    duration_seconds INTEGER,                -- caminhada/corrida: tempo total (o pace é calculado na app)
    difficulty       TEXT,                   -- dificuldade da caminhda/corrida
    created_at       INTEGER NOT NULL,
    views            INTEGER NOT NULL DEFAULT 0,
    -- Contadores copiados do interactions-service (atualizados por ele sempre que há interações).
    -- Ficam aqui para o feed poder ordenar sem perguntar a outro serviço.
    likes            INTEGER NOT NULL DEFAULT 0,
    comments_count   INTEGER NOT NULL DEFAULT 0,
    rating_avg       REAL    NOT NULL DEFAULT 0,
    rating_count     INTEGER NOT NULL DEFAULT 0,
    rating_histogram TEXT    NOT NULL DEFAULT '[0,0,0,0,0,0]'
);
CREATE INDEX IF NOT EXISTS idx_posts_author ON posts(author_id);

-- Quem já viu cada publicação: conta no máximo UMA visualização por utilizador
CREATE TABLE IF NOT EXISTS post_views (
    post_id   TEXT NOT NULL REFERENCES posts(id),
    user_id   TEXT NOT NULL,
    viewed_at INTEGER NOT NULL,
    PRIMARY KEY (post_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_posts_category ON posts(category);
"""

# Ordenações permitidas (lista fechada = sem risco de SQL injection no ORDER BY)
SORTS = {
    "popular": "(rating_avg * 10 + views / 10.0 + comments_count + likes + rating_count) DESC, created_at DESC",
    "date": "created_at DESC",
    "rating": "rating_avg DESC, rating_count DESC",
    "interactions": "(comments_count + likes + rating_count) DESC, created_at DESC",
}


def to_dto(row) -> dict:
    """Linha da BD -> JSON que a app espera (PostDto)."""
    return {
        "id": row["id"],
        "author_id": row["author_id"],
        "author_username": row["author_username"],
        "title": row["title"],
        "description": row["description"],
        "category": row["category"],
        "type": row["type"],
        "photo_url": row["photo_url"],
        "latitude": row["latitude"],
        "longitude": row["longitude"],
        "location_name": row["location_name"],
        "distance_meters": row["distance_meters"],
        "duration_seconds": row["duration_seconds"],
                "difficulty": row["difficulty"],
        "created_at": row["created_at"],
        "rating_avg": round(row["rating_avg"], 2),
        "rating_count": row["rating_count"],
        "views": row["views"],
        "comments_count": row["comments_count"],
        "likes": row["likes"],
    }


def list_posts(conn, query=None, category=None, sort="date", author_id=None, limit=100):
    sql = "SELECT * FROM posts WHERE 1 = 1"
    params = []
    if query:
        sql += " AND (title LIKE ? OR description LIKE ?)"
        params += [f"%{query}%", f"%{query}%"]
    if category:
        sql += " AND category = ?"
        params.append(category.upper())
    if author_id:
        sql += " AND author_id = ?"
        params.append(author_id)
    sql += f" ORDER BY {SORTS.get(sort, SORTS['date'])} LIMIT ?"
    params.append(limit)
    return [to_dto(r) for r in conn.execute(sql, params).fetchall()]


def feed(conn, sort="popular", category=None, interests=None, following=None, limit=100):
    """
    Visitante (interests/following = None): só por popularidade/ordenação escolhida.
    Registado: primeiro o que é dos seus interesses ou de quem segue, depois o resto.
    """
    posts = list_posts(conn, category=category, sort=sort, limit=limit)
    if not interests and not following:
        return posts
    interests = set(interests or [])
    following = set(following or [])
    relevant = [p for p in posts if p["category"] in interests or p["author_id"] in following]
    others = [p for p in posts if p not in relevant]
    return relevant + others


def get_post(conn, post_id):
    row = conn.execute("SELECT * FROM posts WHERE id = ?", (post_id,)).fetchone()
    return to_dto(row) if row else None


def create_post(conn, author_id, author_username, data: dict) -> str:
    post_id = new_id()
    conn.execute(
        """INSERT INTO posts (id, author_id, author_username, title, description, category, type, photo_url,
                              latitude, longitude, location_name, distance_meters, duration_seconds, difficulty, created_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        (post_id, author_id, author_username, data["title"], data.get("description", ""),
         data["category"].upper(), data["type"].upper(), data.get("photo_url"), data.get("latitude"),
         data.get("longitude"), data.get("location_name"), data.get("distance_meters"),
         data.get("duration_seconds"),
         data["difficulty"].upper() if data.get("difficulty") else None, now_ms()),
    )
    return post_id


def post_exists(conn, post_id) -> bool:
    return conn.execute("SELECT 1 FROM posts WHERE id = ?", (post_id,)).fetchone() is not None


def add_view(conn, post_id, user_id) -> bool:
    """
    Conta a visualização só se este utilizador ainda não tinha visto a publicação.
    Devolve True se contou. Visitantes (user_id = None) não contam.
    """
    if not user_id:
        return False
    inserted = conn.execute(
        "INSERT OR IGNORE INTO post_views (post_id, user_id, viewed_at) VALUES (?, ?, ?)",
        (post_id, user_id, now_ms()),
    ).rowcount
    if inserted:
        conn.execute("UPDATE posts SET views = views + 1 WHERE id = ?", (post_id,))
    return inserted > 0


def update_interactions(conn, post_id, summary: dict) -> bool:
    return conn.execute(
        """UPDATE posts SET likes = ?, comments_count = ?, rating_avg = ?, rating_count = ?, rating_histogram = ?
           WHERE id = ?""",
        (summary["likes"], summary["comments_count"], summary["rating_avg"], summary["rating_count"],
         to_json(summary["rating_histogram"]), post_id),
    ).rowcount > 0


def stats(conn, author_id) -> dict:
    """Estatísticas para o dashboard do utilizador."""
    rows = conn.execute("SELECT * FROM posts WHERE author_id = ?", (author_id,)).fetchall()
    histogram = [0] * 6
    for r in rows:
        for stars, count in enumerate(from_json(r["rating_histogram"], [0] * 6)[:6]):
            histogram[stars] += count
    return {
        "total_posts": len(rows),
        "total_views": sum(r["views"] for r in rows),
        "total_comments": sum(r["comments_count"] for r in rows),
        "total_likes": sum(r["likes"] for r in rows),
        "rating_histogram": histogram,
    }

def get_posts_by_ids(conn, post_ids):
    if not post_ids:
        return []

    placeholders = ",".join("?" for _ in post_ids)

    rows = conn.execute(
        f"""
        SELECT *
        FROM posts
        WHERE id IN ({placeholders})
        """,
        post_ids,
    ).fetchall()

    posts_by_id = {row["id"]: to_dto(row) for row in rows}

    # Preserva a ordem dos IDs recebidos
    return [
        posts_by_id[post_id]
        for post_id in post_ids
        if post_id in posts_by_id
    ]
