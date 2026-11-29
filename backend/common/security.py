"""
Tokens JWT e passwords. Funções "puras" (sem FastAPI) para poderem ser testadas facilmente.

Como funciona o login entre micro-serviços:
  - o users-service CRIA o token quando a pessoa faz login/registo;
  - todos os outros serviços só VERIFICAM o token com a mesma chave secreta (JWT_SECRET).
  Assim nenhum serviço precisa de perguntar ao users-service "quem é este utilizador?".
"""
import hashlib
import hmac
import os
import secrets
import time

import jwt

JWT_SECRET = os.getenv("JWT_SECRET", "trilhos-chave-secreta-de-desenvolvimento-mudar-em-producao")
JWT_ALGORITHM = "HS256"
TOKEN_DAYS = 7


def create_token(user_id: str, username: str) -> str:
    payload = {
        "sub": user_id,
        "username": username,
        "exp": int(time.time()) + TOKEN_DAYS * 24 * 3600,
    }
    return jwt.encode(payload, JWT_SECRET, algorithm=JWT_ALGORITHM)


def decode_token(token: str):
    """Devolve (user_id, username) ou None se o token for inválido/expirado."""
    try:
        payload = jwt.decode(token, JWT_SECRET, algorithms=[JWT_ALGORITHM])
        return payload["sub"], payload.get("username", "")
    except (jwt.PyJWTError, KeyError):
        return None


def hash_password(password: str) -> str:
    """PBKDF2 (da biblioteca padrão do Python). Guarda 'salt$hash'."""
    salt = secrets.token_hex(16)
    digest = hashlib.pbkdf2_hmac("sha256", password.encode(), salt.encode(), 100_000).hex()
    return f"{salt}${digest}"


def verify_password(password: str, stored: str) -> bool:
    try:
        salt, digest = stored.split("$", 1)
    except ValueError:
        return False
    check = hashlib.pbkdf2_hmac("sha256", password.encode(), salt.encode(), 100_000).hex()
    return hmac.compare_digest(check, digest)
