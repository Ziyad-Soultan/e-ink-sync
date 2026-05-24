from fastapi import Depends, FastAPI

from app.auth import require_api_token
from app.config import get_settings

app = FastAPI(
    title="E-Ink Sync API",
    version="0.1.0",
    description="Single-user sync engine for private e-ink reading.",
)


@app.get("/health")
def health() -> dict:
    settings = get_settings()
    return {
        "status": "ok",
        "version": app.version,
        "environment": settings.env,
        "database": "not_initialized",
    }


@app.get("/feeds", dependencies=[Depends(require_api_token)])
def list_feeds() -> dict:
    return {"feeds": []}


@app.get("/posts/latest", dependencies=[Depends(require_api_token)])
def latest_posts() -> dict:
    return {"posts": [], "next_cursor": None}


@app.get("/sync/status", dependencies=[Depends(require_api_token)])
def sync_status() -> dict:
    return {"sync_run": None}

