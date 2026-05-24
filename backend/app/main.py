from contextlib import asynccontextmanager
from collections.abc import AsyncIterator

from fastapi import Depends, FastAPI

from app.auth import require_api_token
from app.config import get_settings
from app.db import database_status, initialize_database


@asynccontextmanager
async def lifespan(_: FastAPI) -> AsyncIterator[None]:
    initialize_database()
    yield

app = FastAPI(
    title="E-Ink Sync API",
    version="0.1.0",
    description="Single-user sync engine for private e-ink reading.",
    lifespan=lifespan,
)


@app.get("/health")
def health() -> dict:
    settings = get_settings()
    return {
        "status": "ok",
        "version": app.version,
        "environment": settings.env,
        "database": database_status(settings),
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
