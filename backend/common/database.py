"""
Base de dados de cada serviço: um ficheiro SQLite próprio, guardado num volume Docker próprio.
Cada serviço tem assim a SUA base de dados e o SEU modelo de dados (requisito do enunciado).
"""
import os
import sqlite3

DB_PATH = os.getenv("DB_PATH", "/data/app.db")


def connect(path: str = None) -> sqlite3.Connection:
    # check_same_thread=False: o FastAPI pode abrir a ligação numa thread e usá-la noutra (uma ligação por pedido)
    conn = sqlite3.connect(path or DB_PATH, check_same_thread=False, timeout=10)
    conn.row_factory = sqlite3.Row          # permite row["coluna"]
    conn.execute("PRAGMA foreign_keys = ON")
    return conn


def init_db(schema_sql: str, path: str = None) -> None:
    """Cria as tabelas se ainda não existirem. Chamado quando o serviço arranca."""
    target = path or DB_PATH
    folder = os.path.dirname(target)
    if folder:
        os.makedirs(folder, exist_ok=True)
    conn = connect(target)
    try:
        conn.executescript(schema_sql)
        conn.commit()
    finally:
        conn.close()


def add_column_if_missing(table: str, column: str, definition: str, path: str = None) -> None:
    """Migração simples: acrescenta uma coluna nova a uma tabela que já existia (bases de dados antigas)."""
    conn = connect(path)
    try:
        columns = [row["name"] for row in conn.execute(f"PRAGMA table_info({table})")]
        if column not in columns:
            conn.execute(f"ALTER TABLE {table} ADD COLUMN {column} {definition}")
            conn.commit()
    finally:
        conn.close()


def get_db():
    """Dependência FastAPI: abre uma ligação por pedido, faz commit no fim e fecha."""
    conn = connect()
    try:
        yield conn
        conn.commit()
    finally:
        conn.close()
