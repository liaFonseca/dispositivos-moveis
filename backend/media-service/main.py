"""
media-service (Pessoa B): recebe fotos da app, guarda-as e serve-as (com miniaturas).
Documentação interativa: http://localhost:8003/docs
"""
import os
import sqlite3

from fastapi import Depends, FastAPI, File, HTTPException, UploadFile
from fastapi.responses import FileResponse
from PIL import Image

from common.auth import CurrentUser, require_user
from common.database import get_db, init_db

from . import db

app = FastAPI(title="media-service", description="Upload e entrega de fotos")

FILES_DIR = os.getenv("FILES_DIR", "/data/files")
THUMBS_DIR = os.path.join(FILES_DIR, "thumbs")
# Vazio (por defeito) = devolve só o caminho "/media/files/x.jpg" e é a APP que junta o seu BASE_URL.
# Assim a mesma foto funciona no emulador (10.0.2.2), com cabo (localhost) ou por Wi-Fi (IP do PC).
PUBLIC_BASE_URL = os.getenv("PUBLIC_BASE_URL", "").rstrip("/")
MAX_BYTES = 15 * 1024 * 1024
EXTENSIONS = {"image/jpeg": ".jpg", "image/png": ".png", "image/webp": ".webp"}


@app.on_event("startup")
def startup():
    os.makedirs(THUMBS_DIR, exist_ok=True)
    init_db(db.SCHEMA)


@app.post("/media")
async def upload(file: UploadFile = File(...), user: CurrentUser = Depends(require_user),
                 conn: sqlite3.Connection = Depends(get_db)):
    content_type = (file.content_type or "image/jpeg").lower()
    if content_type not in EXTENSIONS:
        raise HTTPException(415, "Só são aceites imagens JPEG, PNG ou WEBP")
    content = await file.read()
    if len(content) > MAX_BYTES:
        raise HTTPException(413, "Imagem demasiado grande (máx. 15 MB)")
    media_id, filename = db.add_media(conn, user.id, EXTENSIONS[content_type], content_type, len(content))
    with open(os.path.join(FILES_DIR, filename), "wb") as out:
        out.write(content)
    return {"id": media_id, "url": f"{PUBLIC_BASE_URL}/media/files/{filename}"}


@app.get("/media/files/{filename}")
def get_file(filename: str, size: str = "full", conn: sqlite3.Connection = Depends(get_db)):
    """
    size=full  -> imagem original
    size=thumb -> miniatura de 400px (útil em dados móveis: "fidelity adapts to connectivity")
    """
    row = db.get_by_filename(conn, filename)
    path = os.path.join(FILES_DIR, os.path.basename(filename))
    if row is None or not os.path.exists(path):
        raise HTTPException(404, "Imagem não encontrada")
    if size == "thumb":
        thumb_path = os.path.join(THUMBS_DIR, os.path.basename(filename))
        if not os.path.exists(thumb_path):
            with Image.open(path) as image:
                image.thumbnail((400, 400))
                image.save(thumb_path)
        return FileResponse(thumb_path, media_type=row["content_type"])
    return FileResponse(path, media_type=row["content_type"])


@app.get("/health")
def health():
    return {"status": "ok", "service": "media"}
