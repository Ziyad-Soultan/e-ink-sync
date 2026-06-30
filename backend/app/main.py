from contextlib import asynccontextmanager
from collections.abc import AsyncIterator

from fastapi import Depends, FastAPI, HTTPException, status
from pydantic import BaseModel, Field, field_validator

from app.auth import require_api_token
from app.config import get_settings
from app.db import database_status, initialize_database
from app.feeds import (
    DuplicateFeedError,
    FeedCreate,
    InvalidFeedUrlError,
    InvalidOpmlError,
    create_feed,
    delete_feed,
    import_opml_feeds,
    list_feeds,
)
from app.posts import PostStateUpdate, get_post, list_latest_posts, update_post_state
from app.saved_pages import (
    InvalidSavedPageUrlError,
    SavedPageCreate,
    SavedPageExtractionError,
    SavedPageFetchError,
    save_page,
)
from app.auth_profiles import (
    AuthProfileCreate,
    create_auth_profile,
    delete_auth_profile,
    list_auth_profiles,
)
from app.sync import InvalidSyncCursorError, SyncRequest, latest_sync_run, run_sync, sync_changes


class FeedCreateRequest(BaseModel):
    url: str = Field(min_length=1)
    title: str | None = None


class OpmlImportRequest(BaseModel):
    opml: str = Field(min_length=1, max_length=2_000_000)


class SavedPageCreateRequest(BaseModel):
    url: str = Field(min_length=1)
    title: str | None = None
    selected_text: str | None = Field(default=None, max_length=200_000)


class SyncRunRequest(BaseModel):
    feed_ids: list[str] | None = None
    force: bool = False


class SubstackAuthCreateRequest(BaseModel):
    label: str = Field(min_length=1)
    domain: str = Field(min_length=1)
    cookie_json: dict[str, str] = Field(min_length=1)
    expires_at: str | None = None


class PostStateUpdateRequest(BaseModel):
    is_read: bool | None = None
    is_archived: bool | None = None
    is_favorite: bool | None = None
    progress_percent: int | None = None
    position_ref: str | None = None

    @field_validator("progress_percent")
    @classmethod
    def validate_progress_percent(cls, value: int | None) -> int | None:
        if value is not None and not 0 <= value <= 100:
            raise ValueError("progress_percent must be between 0 and 100")
        return value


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
def list_feed_endpoint() -> dict:
    return {"feeds": list_feeds()}


@app.post("/feeds", dependencies=[Depends(require_api_token)], status_code=status.HTTP_201_CREATED)
def create_feed_endpoint(request: FeedCreateRequest) -> dict:
    try:
        feed = create_feed(FeedCreate(url=request.url, title=request.title))
    except InvalidFeedUrlError as exc:
        raise HTTPException(
            status_code=422,
            detail={
                "error": {
                    "code": "invalid_feed_url",
                    "message": "Feed URL must be an absolute http or https URL.",
                    "details": {"url": exc.url},
                }
            },
        ) from exc
    except DuplicateFeedError as exc:
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail={
                "error": {
                    "code": "duplicate_feed",
                    "message": "Feed already exists.",
                    "details": {"url": exc.url},
                }
            },
        ) from exc

    return {"feed": feed}


@app.post("/feeds/import-opml", dependencies=[Depends(require_api_token)])
def import_opml_endpoint(request: OpmlImportRequest) -> dict:
    try:
        return {"import_result": import_opml_feeds(request.opml)}
    except InvalidOpmlError as exc:
        raise HTTPException(
            status_code=422,
            detail={
                "error": {
                    "code": "invalid_opml",
                    "message": exc.message,
                    "details": {},
                }
            },
        ) from exc


@app.delete("/feeds/{feed_id}", dependencies=[Depends(require_api_token)])
def delete_feed_endpoint(feed_id: str) -> dict:
    result = delete_feed(feed_id)
    if result is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail={
                "error": {
                    "code": "feed_not_found",
                    "message": "Feed does not exist.",
                    "details": {"feed_id": feed_id},
                }
            },
        )
    return result


@app.get("/posts/latest", dependencies=[Depends(require_api_token)])
def latest_posts(limit: int = 50) -> dict:
    return {"posts": list_latest_posts(limit=limit), "next_cursor": None}


@app.get("/posts/{post_id}", dependencies=[Depends(require_api_token)])
def get_post_endpoint(post_id: str) -> dict:
    post = get_post(post_id)
    if post is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail={
                "error": {
                    "code": "post_not_found",
                    "message": "Post does not exist.",
                    "details": {"post_id": post_id},
                }
            },
        )
    return {"post": post}


@app.post("/saved-pages", dependencies=[Depends(require_api_token)], status_code=status.HTTP_201_CREATED)
def create_saved_page_endpoint(request: SavedPageCreateRequest) -> dict:
    try:
        saved_page = save_page(
            SavedPageCreate(
                url=request.url,
                title=request.title,
                selected_text=request.selected_text,
            )
        )
    except InvalidSavedPageUrlError as exc:
        raise HTTPException(
            status_code=422,
            detail={
                "error": {
                    "code": "invalid_saved_page_url",
                    "message": "Saved page URL must be an absolute http or https URL.",
                    "details": {"url": exc.url},
                }
            },
        ) from exc
    except SavedPageFetchError as exc:
        raise HTTPException(
            status_code=502,
            detail={
                "error": {
                    "code": "saved_page_fetch_failed",
                    "message": "Saved page could not be fetched.",
                    "details": {"url": exc.url, "status_code": exc.status_code},
                }
            },
        ) from exc
    except SavedPageExtractionError as exc:
        raise HTTPException(
            status_code=422,
            detail={
                "error": {
                    "code": "saved_page_not_extractable",
                    "message": "Saved page did not contain extractable article text.",
                    "details": {"url": exc.url},
                }
            },
        ) from exc

    return {"saved_page": saved_page}


@app.post("/posts/{post_id}/state", dependencies=[Depends(require_api_token)])
def update_post_state_endpoint(post_id: str, request: PostStateUpdateRequest) -> dict:
    state = update_post_state(
        post_id,
        PostStateUpdate(
            is_read=request.is_read,
            is_archived=request.is_archived,
            is_favorite=request.is_favorite,
            progress_percent=request.progress_percent,
            position_ref=request.position_ref,
        ),
    )
    if state is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail={
                "error": {
                    "code": "post_not_found",
                    "message": "Post does not exist.",
                    "details": {"post_id": post_id},
                }
            },
        )
    return {"state": state}


@app.get("/sync/status", dependencies=[Depends(require_api_token)])
def sync_status() -> dict:
    return {"sync_run": latest_sync_run()}


@app.get("/sync/changes", dependencies=[Depends(require_api_token)])
def get_sync_changes(since: str | None = None, limit: int = 200) -> dict:
    try:
        return sync_changes(since=since, limit=limit)
    except InvalidSyncCursorError as exc:
        raise HTTPException(
            status_code=422,
            detail={
                "error": {
                    "code": "invalid_sync_cursor",
                    "message": "Sync cursor is malformed.",
                    "details": {"cursor": exc.cursor},
                }
            },
        ) from exc


@app.post("/sync", dependencies=[Depends(require_api_token)])
def start_sync(request: SyncRunRequest | None = None) -> dict:
    request = request or SyncRunRequest()
    sync_run = run_sync(SyncRequest(feed_ids=request.feed_ids, force=request.force))
    return {"sync_run": sync_run}

@app.get("/auth/substack", dependencies=[Depends(require_api_token)])
def list_auth_profiles_endpoint() -> dict:
    return {"auth_profiles": list_auth_profiles()}


@app.post(
    "/auth/substack",
    dependencies=[Depends(require_api_token)],
    status_code=status.HTTP_201_CREATED,
)
def create_auth_profile_endpoint(request: SubstackAuthCreateRequest) -> dict:
    profile = create_auth_profile(
        AuthProfileCreate(
            source_type="substack",
            label=request.label,
            domain=request.domain,
            cookie_json=request.cookie_json,
            expires_at=request.expires_at,
        )
    )
    return {"auth_profile": profile}


@app.delete("/auth/substack/{auth_id}", dependencies=[Depends(require_api_token)])
def delete_auth_profile_endpoint(auth_id: str) -> dict:
    result = delete_auth_profile(auth_id)
    if result is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail={
                "error": {
                    "code": "auth_profile_not_found",
                    "message": "Auth profile does not exist.",
                    "details": {"auth_id": auth_id},
                }
            },
        )
    return result
