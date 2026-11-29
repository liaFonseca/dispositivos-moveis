"""Dependências FastAPI para saber quem fez o pedido (a partir do header Authorization: Bearer <token>)."""
from typing import Optional

from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from pydantic import BaseModel

from .security import decode_token

_bearer = HTTPBearer(auto_error=False)


class CurrentUser(BaseModel):
    id: str
    username: str


def optional_user(creds: Optional[HTTPAuthorizationCredentials] = Depends(_bearer)) -> Optional[CurrentUser]:
    """Para endpoints abertos a visitantes: devolve o utilizador se houver token válido, senão None."""
    if creds is None:
        return None
    decoded = decode_token(creds.credentials)
    if decoded is None:
        return None
    return CurrentUser(id=decoded[0], username=decoded[1])


def require_user(user: Optional[CurrentUser] = Depends(optional_user)) -> CurrentUser:
    """Para endpoints só de utilizadores registados: sem token válido -> 401."""
    if user is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="É preciso login")
    return user
