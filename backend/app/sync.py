from contextlib import closing
from dataclasses import dataclass
from datetime import datetime, timezone
from email.utils import parsedate_to_datetime
import hashlib
import json
from time import perf_counter
from typing import Any, Protocol
from uuid import uuid4

import feedparser
import httpx

from app.config import Settings, get_settings
from app.content import block_text, blocks_from_text, extract_semantic_blocks, html_to_text, normalize_whitespace
from app.db import connect
from app.posts import serialize_post_state, serialize_post_summary

ARTICLE_EXTRACTOR_VERSION = "article-html-v1"
SUMMARY_EXTRACTOR_VERSION = "feed-summary-v1"
CONTENT_SCHEMA_VERSION = 1
WORDS_PER_MINUTE = 220


class FeedFetcher(Protocol):
    def __call__(self, url: str, headers: dict[str, str], timeout: float) -> httpx.Response:
        ...


@dataclass(frozen=True)
class SyncRequest:
    feed_ids: list[str] | None = None
    force: bool = False


def run_sync(
    request: SyncRequest | None = None,
    settings: Settings | None = None,
    fetcher: FeedFetcher | None = None,
) -> dict[str, Any]:
    settings = settings or get_settings()
    request = request or SyncRequest()
    fetcher = fetcher or fetch_feed
    sync_id = f"sync_{uuid4().hex}"
    errors: list[dict[str, str]] = []
    feeds_checked = 0
    posts_added = 0
    posts_updated = 0
    started = utc_now()

    with closing(connect(settings)) as connection:
        connection.execute(
            """
            INSERT INTO sync_runs (id, started_at, status)
            VALUES (?, ?, ?)
            """,
            (sync_id, started, "running"),
        )
        connection.commit()

        feeds = load_feeds(connection, request.feed_ids)
        for feed in feeds:
            feeds_checked += 1
            try:
                result = sync_feed(connection, feed, settings, fetcher)
                posts_added += result["posts_added"]
                posts_updated += result["posts_updated"]
            except Exception as exc:  # noqa: BLE001 - one bad feed must not fail all sync.
                errors.append({"feed_id": feed["id"], "message": str(exc)})
                record_feed_error(connection, feed["id"], str(exc))

        status = "success" if not errors else "partial"
        finished = utc_now()
        connection.execute(
            """
            UPDATE sync_runs
            SET
                finished_at = ?,
                status = ?,
                feeds_checked = ?,
                posts_added = ?,
                posts_updated = ?,
                errors_json = ?
            WHERE id = ?
            """,
            (
                finished,
                status,
                feeds_checked,
                posts_added,
                posts_updated,
                json.dumps(errors, separators=(",", ":")),
                sync_id,
            ),
        )
        connection.commit()

    return {
        "id": sync_id,
        "status": status,
        "started_at": started,
        "finished_at": finished,
        "feeds_checked": feeds_checked,
        "posts_added": posts_added,
        "posts_updated": posts_updated,
        "errors": errors,
    }


def latest_sync_run(settings: Settings | None = None) -> dict[str, Any] | None:
    with closing(connect(settings or get_settings())) as connection:
        row = connection.execute(
            """
            SELECT
                id,
                started_at,
                finished_at,
                status,
                feeds_checked,
                posts_added,
                posts_updated,
                errors_json
            FROM sync_runs
            ORDER BY started_at DESC
            LIMIT 1
            """
        ).fetchone()

    if row is None:
        return None

    return serialize_sync_run(row)


def sync_changes(
    since: str | None = None,
    limit: int = 200,
    settings: Settings | None = None,
) -> dict[str, Any]:
    cursor = utc_now()
    safe_limit = max(1, min(limit, 500))

    with closing(connect(settings or get_settings())) as connection:
        feeds = changed_feeds(connection, since, safe_limit)
        posts = changed_posts(connection, since, safe_limit)
        states = changed_states(connection, since, safe_limit)
        deleted = changed_deleted(connection, since, safe_limit)

    has_more = (
        len(feeds) == safe_limit
        or len(posts) == safe_limit
        or len(states) == safe_limit
        or len(deleted) == safe_limit
    )
    return {
        "cursor": cursor,
        "feeds": feeds,
        "posts": posts,
        "states": states,
        "deleted": deleted,
        "has_more": has_more,
    }


def load_feeds(connection: Any, feed_ids: list[str] | None) -> list[Any]:
    if feed_ids:
        placeholders = ",".join("?" for _ in feed_ids)
        return connection.execute(
            f"""
            SELECT id, url, etag, last_modified
            FROM feeds
            WHERE id IN ({placeholders}) AND deleted_at IS NULL
            ORDER BY created_at ASC
            """,
            feed_ids,
        ).fetchall()

    return connection.execute(
        """
        SELECT id, url, etag, last_modified
        FROM feeds
        WHERE deleted_at IS NULL
        ORDER BY created_at ASC
        """
    ).fetchall()


def changed_feeds(connection: Any, since: str | None, limit: int) -> list[dict[str, Any]]:
    rows = connection.execute(
        f"""
        SELECT
            feeds.id,
            feeds.url,
            feeds.site_url,
            feeds.title,
            feeds.description,
            feeds.feed_type,
            feeds.last_success_at,
            feeds.last_error_at,
            feeds.last_error_message,
            feeds.consecutive_failure_count,
            feeds.deleted_at,
            feeds.created_at,
            feeds.updated_at,
            COALESCE(
                SUM(
                    CASE
                        WHEN posts.id IS NOT NULL
                            AND (post_state.is_read IS NULL OR post_state.is_read = 0)
                        THEN 1
                        ELSE 0
                    END
                ),
                0
            ) AS unread_count
        FROM feeds
        LEFT JOIN posts ON posts.feed_id = feeds.id
        LEFT JOIN post_state ON post_state.post_id = posts.id
        WHERE feeds.deleted_at IS NULL
            AND {change_filter("feeds.updated_at", since)}
        GROUP BY feeds.id
        ORDER BY feeds.updated_at ASC
        LIMIT ?
        """,
        change_params(since, limit),
    ).fetchall()

    return [
        {
            "id": row["id"],
            "url": row["url"],
            "site_url": row["site_url"],
            "title": row["title"],
            "description": row["description"],
            "feed_type": row["feed_type"],
            "last_success_at": row["last_success_at"],
            "last_error_at": row["last_error_at"],
            "last_error_message": row["last_error_message"],
            "consecutive_failure_count": row["consecutive_failure_count"],
            "deleted_at": row["deleted_at"],
            "created_at": row["created_at"],
            "updated_at": row["updated_at"],
            "unread_count": row["unread_count"],
        }
        for row in rows
    ]


def changed_posts(connection: Any, since: str | None, limit: int) -> list[dict[str, Any]]:
    rows = connection.execute(
        f"""
        SELECT
            posts.id,
            posts.feed_id,
            feeds.title AS feed_title,
            posts.title,
            posts.author,
            posts.summary,
            posts.canonical_url,
            posts.published_at,
            posts.source_updated_at,
            posts.word_count,
            posts.reading_time_minutes,
            posts.created_at,
            posts.updated_at,
            COALESCE(post_state.is_read, 0) AS is_read,
            COALESCE(post_state.is_archived, 0) AS is_archived,
            COALESCE(post_state.is_favorite, 0) AS is_favorite,
            COALESCE(post_state.progress_percent, 0) AS progress_percent,
            post_state.position_ref
        FROM posts
        JOIN feeds ON feeds.id = posts.feed_id
        LEFT JOIN post_state ON post_state.post_id = posts.id
        WHERE feeds.deleted_at IS NULL
            AND {change_filter("posts.updated_at", since)}
        ORDER BY posts.updated_at ASC
        LIMIT ?
        """,
        change_params(since, limit),
    ).fetchall()

    return [serialize_post_summary(row) for row in rows]


def changed_states(connection: Any, since: str | None, limit: int) -> list[dict[str, Any]]:
    rows = connection.execute(
        f"""
        SELECT
            post_id,
            is_read,
            is_archived,
            is_favorite,
            progress_percent,
            position_ref,
            last_read_at,
            updated_at
        FROM post_state
        WHERE {change_filter("updated_at", since)}
        ORDER BY updated_at ASC
        LIMIT ?
        """,
        change_params(since, limit),
    ).fetchall()

    return [serialize_post_state(row) for row in rows]


def changed_deleted(connection: Any, since: str | None, limit: int) -> list[dict[str, Any]]:
    rows = connection.execute(
        f"""
        SELECT entity_type, entity_id, deleted_at
        FROM sync_tombstones
        WHERE {change_filter("deleted_at", since)}
        ORDER BY deleted_at ASC
        LIMIT ?
        """,
        change_params(since, limit),
    ).fetchall()

    return [
        {
            "entity_type": row["entity_type"],
            "entity_id": row["entity_id"],
            "deleted_at": row["deleted_at"],
        }
        for row in rows
    ]


def change_filter(column: str, since: str | None) -> str:
    if since is None:
        return "1 = 1"
    return f"{column} > ?"


def change_params(since: str | None, limit: int) -> tuple[Any, ...]:
    if since is None:
        return (limit,)
    return (since, limit)


def sync_feed(
    connection: Any,
    feed: Any,
    settings: Settings,
    fetcher: FeedFetcher,
) -> dict[str, int]:
    headers = {"User-Agent": settings.user_agent}
    if feed["etag"]:
        headers["If-None-Match"] = feed["etag"]
    if feed["last_modified"]:
        headers["If-Modified-Since"] = feed["last_modified"]

    response = fetcher(feed["url"], headers, float(settings.http_timeout_seconds))
    if response.status_code == 304:
        record_feed_success(connection, feed["id"], response, None)
        return {"posts_added": 0, "posts_updated": 0}

    if response.is_error:
        raise ValueError(f"Feed fetch failed with HTTP {response.status_code}")
    parsed = feedparser.parse(response.content)
    if parsed.bozo and not parsed.entries:
        raise ValueError(f"Unable to parse feed: {parsed.bozo_exception}")

    posts_added = 0
    posts_updated = 0

    for entry in parsed.entries:
        result = upsert_entry(connection, feed["id"], parsed.feed, entry, settings, fetcher)
        posts_added += result["added"]
        posts_updated += result["updated"]

    record_feed_success(connection, feed["id"], response, parsed.feed)
    connection.commit()
    return {"posts_added": posts_added, "posts_updated": posts_updated}


def fetch_feed(url: str, headers: dict[str, str], timeout: float) -> httpx.Response:
    return httpx.get(url, headers=headers, timeout=timeout, follow_redirects=True)


def upsert_entry(
    connection: Any,
    feed_id: str,
    feed_meta: Any,
    entry: Any,
    settings: Settings,
    fetcher: FeedFetcher,
) -> dict[str, int]:
    source_guid = normalize_whitespace(
        entry.get("id") or entry.get("guid") or entry.get("link") or entry.get("title", "")
    )
    if not source_guid:
        source_guid = hashlib.sha256(repr(entry).encode("utf-8")).hexdigest()

    title = normalize_whitespace(entry.get("title") or "Untitled")
    canonical_url = entry.get("link")
    author = entry.get("author")
    summary_html = entry.get("summary") or entry.get("description") or ""
    summary_text = html_to_text(summary_html)
    content_blocks, content_text, extractor_version, extraction_ms = entry_content(
        canonical_url=canonical_url,
        summary_text=summary_text,
        settings=settings,
        fetcher=fetcher,
    )
    word_count = len(content_text.split())
    content_hash = hashlib.sha256(content_text.encode("utf-8")).hexdigest()
    published_at = parsed_time_to_iso(entry.get("published_parsed") or entry.get("created_parsed"))
    source_updated_at = parsed_time_to_iso(
        entry["updated_parsed"] if "updated_parsed" in entry else None
    )
    existing = connection.execute(
        """
        SELECT id, content_hash
        FROM posts
        WHERE feed_id = ? AND source_guid = ?
        """,
        (feed_id, source_guid),
    ).fetchone()
    post_id = existing["id"] if existing else f"post_{uuid4().hex}"
    reading_time_minutes = max(1, round(word_count / WORDS_PER_MINUTE)) if word_count else 0

    connection.execute(
        """
        INSERT INTO posts (
            id,
            feed_id,
            source_guid,
            canonical_url,
            title,
            author,
            summary,
            published_at,
            source_updated_at,
            content_hash,
            word_count,
            reading_time_minutes
        )
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(feed_id, source_guid) DO UPDATE SET
            canonical_url = excluded.canonical_url,
            title = excluded.title,
            author = excluded.author,
            summary = excluded.summary,
            published_at = excluded.published_at,
            source_updated_at = excluded.source_updated_at,
            content_hash = excluded.content_hash,
            word_count = excluded.word_count,
            reading_time_minutes = excluded.reading_time_minutes,
            updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
        """,
        (
            post_id,
            feed_id,
            source_guid,
            canonical_url,
            title,
            author,
            summary_text,
            published_at,
            source_updated_at,
            content_hash,
            word_count,
            reading_time_minutes,
        ),
    )

    content_json = build_content_json(
        post_id=post_id,
        feed_id=feed_id,
        feed_title=feed_meta.get("title"),
        title=title,
        author=author,
        canonical_url=canonical_url,
        published_at=published_at,
        source_updated_at=source_updated_at,
        word_count=word_count,
        reading_time_minutes=reading_time_minutes,
        content_hash=content_hash,
        blocks=content_blocks,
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
            content_text,
            len(payload.encode("utf-8")),
            extraction_ms,
            extractor_version,
        ),
    )
    connection.execute("INSERT OR IGNORE INTO post_state (post_id) VALUES (?)", (post_id,))

    if existing is None:
        return {"added": 1, "updated": 0}

    if existing["content_hash"] != content_hash:
        return {"added": 0, "updated": 1}

    return {"added": 0, "updated": 0}


def entry_content(
    *,
    canonical_url: str | None,
    summary_text: str,
    settings: Settings,
    fetcher: FeedFetcher,
) -> tuple[list[list[Any]], str, str, float]:
    start = perf_counter()
    if canonical_url:
        try:
            response = fetcher(
                canonical_url,
                {"User-Agent": settings.user_agent},
                float(settings.http_timeout_seconds),
            )
            if not response.is_error:
                blocks = extract_semantic_blocks(response.content)
                text = block_text(blocks)
                if blocks and text:
                    return blocks, text, ARTICLE_EXTRACTOR_VERSION, elapsed_ms(start)
        except Exception:  # noqa: BLE001 - article fetch failure should fall back to feed summary.
            pass

    blocks = blocks_from_text(summary_text)
    return blocks, block_text(blocks), SUMMARY_EXTRACTOR_VERSION, elapsed_ms(start)


def elapsed_ms(start: float) -> float:
    return round((perf_counter() - start) * 1000, 3)


def record_feed_success(connection: Any, feed_id: str, response: httpx.Response, feed_meta: Any) -> None:
    connection.execute(
        """
        UPDATE feeds
        SET
            site_url = COALESCE(?, site_url),
            title = COALESCE(?, title),
            description = COALESCE(?, description),
            etag = COALESCE(?, etag),
            last_modified = COALESCE(?, last_modified),
            last_success_at = ?,
            last_error_at = NULL,
            last_error_message = NULL,
            consecutive_failure_count = 0,
            updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
        WHERE id = ?
        """,
        (
            feed_meta.get("link") if feed_meta else None,
            feed_meta.get("title") if feed_meta else None,
            feed_meta.get("subtitle") if feed_meta else None,
            response.headers.get("etag"),
            response.headers.get("last-modified"),
            utc_now(),
            feed_id,
        ),
    )


def record_feed_error(connection: Any, feed_id: str, message: str) -> None:
    connection.execute(
        """
        UPDATE feeds
        SET
            last_error_at = ?,
            last_error_message = ?,
            consecutive_failure_count = consecutive_failure_count + 1,
            updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
        WHERE id = ?
        """,
        (utc_now(), message[:500], feed_id),
    )
    connection.commit()


def build_content_json(
    *,
    post_id: str,
    feed_id: str,
    feed_title: str | None,
    title: str,
    author: str | None,
    canonical_url: str | None,
    published_at: str | None,
    source_updated_at: str | None,
    word_count: int,
    reading_time_minutes: int,
    content_hash: str,
    blocks: list[list[Any]],
) -> dict[str, Any]:
    return {
        "schema_version": CONTENT_SCHEMA_VERSION,
        "id": post_id,
        "source_id": feed_id,
        "source_title": feed_title,
        "title": title,
        "subtitle": None,
        "author": author,
        "canonical_url": canonical_url,
        "published_at": published_at,
        "updated_at": source_updated_at,
        "word_count": word_count,
        "reading_time_minutes": reading_time_minutes,
        "content_hash": f"sha256:{content_hash}",
        "blocks": blocks,
    }


def serialize_sync_run(row: Any) -> dict[str, Any]:
    return {
        "id": row["id"],
        "status": row["status"],
        "started_at": row["started_at"],
        "finished_at": row["finished_at"],
        "feeds_checked": row["feeds_checked"],
        "posts_added": row["posts_added"],
        "posts_updated": row["posts_updated"],
        "errors": json.loads(row["errors_json"]),
    }


def parsed_time_to_iso(value: Any) -> str | None:
    if value is None:
        return None

    if isinstance(value, str):
        try:
            parsed = parsedate_to_datetime(value)
        except (TypeError, ValueError):
            return None
        return parsed.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")

    try:
        parsed = datetime(*value[:6], tzinfo=timezone.utc)
    except (TypeError, ValueError):
        return None
    return parsed.isoformat().replace("+00:00", "Z")


def utc_now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="milliseconds").replace("+00:00", "Z")
