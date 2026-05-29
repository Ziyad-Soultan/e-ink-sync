from contextlib import closing
from dataclasses import dataclass
import hashlib
import json
from time import perf_counter
from typing import Any, Protocol
from urllib.parse import urlparse
from uuid import uuid4

import httpx

from app.config import Settings, get_settings
from app.content import block_text, blocks_from_text, extract_semantic_blocks, normalize_whitespace
from app.db import connect
from app.sync import CONTENT_SCHEMA_VERSION, WORDS_PER_MINUTE, build_content_json

SAVED_PAGES_FEED_ID = "feed_saved_pages"
SAVED_PAGES_FEED_URL = "eink-sync://saved-pages"
SAVED_PAGES_FEED_TITLE = "Saved Pages"
SAVED_PAGE_EXTRACTOR_VERSION = "saved-page-html-v1"
SAVED_SELECTION_EXTRACTOR_VERSION = "saved-selection-v1"


class PageFetcher(Protocol):
    def __call__(self, url: str, headers: dict[str, str], timeout: float) -> httpx.Response:
        ...


@dataclass(frozen=True)
class SavedPageCreate:
    url: str
    title: str | None = None
    selected_text: str | None = None


def save_page(
    page: SavedPageCreate,
    settings: Settings | None = None,
    fetcher: PageFetcher | None = None,
) -> dict[str, Any]:
    settings = settings or get_settings()
    fetcher = fetcher or fetch_page
    canonical_url = normalize_saved_page_url(page.url)
    started = perf_counter()

    selected_text = normalize_whitespace(page.selected_text or "")
    if selected_text:
        blocks = blocks_from_text(selected_text)
        text = block_text(blocks)
        title = normalize_title(page.title) or canonical_url
        extractor_version = SAVED_SELECTION_EXTRACTOR_VERSION
    else:
        response = fetcher(
            canonical_url,
            {"User-Agent": settings.user_agent},
            float(settings.http_timeout_seconds),
        )
        if response.is_error:
            raise SavedPageFetchError(canonical_url, response.status_code)

        blocks = extract_semantic_blocks(response.content)
        text = block_text(blocks)
        if not blocks or not text:
            raise SavedPageExtractionError(canonical_url)
        title = normalize_title(page.title) or title_from_blocks(blocks) or canonical_url
        extractor_version = SAVED_PAGE_EXTRACTOR_VERSION

    word_count = len(text.split())
    content_hash = hashlib.sha256(text.encode("utf-8")).hexdigest()
    source_guid = hashlib.sha256(canonical_url.encode("utf-8")).hexdigest()
    reading_time_minutes = max(1, round(word_count / WORDS_PER_MINUTE)) if word_count else 0
    extraction_ms = round((perf_counter() - started) * 1000, 3)

    with closing(connect(settings)) as connection:
        ensure_saved_pages_feed(connection)
        existing = connection.execute(
            """
            SELECT id, content_hash
            FROM posts
            WHERE canonical_url = ?
            """,
            (canonical_url,),
        ).fetchone()
        post_id = existing["id"] if existing else f"post_{uuid4().hex}"

        if existing is None:
            connection.execute(
                """
                INSERT INTO posts (
                    id,
                    feed_id,
                    source_guid,
                    canonical_url,
                    title,
                    summary,
                    content_hash,
                    word_count,
                    reading_time_minutes
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    post_id,
                    SAVED_PAGES_FEED_ID,
                    source_guid,
                    canonical_url,
                    title,
                    summary_from_text(text),
                    content_hash,
                    word_count,
                    reading_time_minutes,
                ),
            )
        else:
            connection.execute(
                """
                UPDATE posts
                SET
                    title = ?,
                    summary = ?,
                    content_hash = ?,
                    word_count = ?,
                    reading_time_minutes = ?,
                    updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
                WHERE id = ?
                """,
                (
                    title,
                    summary_from_text(text),
                    content_hash,
                    word_count,
                    reading_time_minutes,
                    post_id,
                ),
            )
        content_json = build_content_json(
            post_id=post_id,
            feed_id=SAVED_PAGES_FEED_ID,
            feed_title=SAVED_PAGES_FEED_TITLE,
            title=title,
            author=None,
            canonical_url=canonical_url,
            published_at=None,
            source_updated_at=None,
            word_count=word_count,
            reading_time_minutes=reading_time_minutes,
            content_hash=content_hash,
            blocks=blocks,
        )
        payload = json.dumps(content_json, separators=(",", ":"))
        connection.execute(
            """
            INSERT INTO post_content (
                post_id,
                schema_version,
                content_json,
                content_text,
                payload_bytes,
                extraction_ms,
                extractor_version
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(post_id) DO UPDATE SET
                schema_version = excluded.schema_version,
                content_json = excluded.content_json,
                content_text = excluded.content_text,
                payload_bytes = excluded.payload_bytes,
                extraction_ms = excluded.extraction_ms,
                extracted_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now'),
                extractor_version = excluded.extractor_version
            """,
            (
                post_id,
                CONTENT_SCHEMA_VERSION,
                payload,
                text,
                len(payload.encode("utf-8")),
                extraction_ms,
                extractor_version,
            ),
        )
        connection.execute("INSERT OR IGNORE INTO post_state (post_id) VALUES (?)", (post_id,))
        connection.commit()

    return {
        "post_id": post_id,
        "feed_id": SAVED_PAGES_FEED_ID,
        "created": existing is None,
        "updated": existing is not None and existing["content_hash"] != content_hash,
        "url": canonical_url,
        "title": title,
        "word_count": word_count,
        "reading_time_minutes": reading_time_minutes,
        "payload_bytes": len(payload.encode("utf-8")),
        "extraction_ms": extraction_ms,
        "extractor_version": extractor_version,
    }


def ensure_saved_pages_feed(connection: Any) -> None:
    connection.execute(
        """
        INSERT INTO feeds (id, url, title, feed_type)
        VALUES (?, ?, ?, ?)
        ON CONFLICT(id) DO UPDATE SET
            title = excluded.title,
            feed_type = excluded.feed_type,
            deleted_at = NULL,
            updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
        """,
        (SAVED_PAGES_FEED_ID, SAVED_PAGES_FEED_URL, SAVED_PAGES_FEED_TITLE, "saved"),
    )


def fetch_page(url: str, headers: dict[str, str], timeout: float) -> httpx.Response:
    return httpx.get(url, headers=headers, timeout=timeout, follow_redirects=True)


def normalize_saved_page_url(url: str) -> str:
    value = url.strip()
    parsed = urlparse(value)
    if parsed.scheme not in {"http", "https"} or not parsed.netloc:
        raise InvalidSavedPageUrlError(url)
    return value


def normalize_title(title: str | None) -> str | None:
    value = normalize_whitespace(title or "")
    return value or None


def title_from_blocks(blocks: list[list[Any]]) -> str | None:
    for block in blocks:
        if len(block) >= 2 and block[0] in {"h1", "h2", "h3"}:
            return normalize_whitespace(str(block[1]))
    return None


def summary_from_text(text: str) -> str:
    if len(text) <= 280:
        return text
    return f"{text[:277].rstrip()}..."


class InvalidSavedPageUrlError(ValueError):
    def __init__(self, url: str) -> None:
        super().__init__(f"Invalid saved page URL: {url}")
        self.url = url


class SavedPageFetchError(ValueError):
    def __init__(self, url: str, status_code: int) -> None:
        super().__init__(f"Saved page fetch failed with HTTP {status_code}")
        self.url = url
        self.status_code = status_code


class SavedPageExtractionError(ValueError):
    def __init__(self, url: str) -> None:
        super().__init__("Saved page did not contain extractable article text.")
        self.url = url
