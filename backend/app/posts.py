from contextlib import closing
from dataclasses import dataclass
import json
from typing import Any

from app.config import Settings, get_settings
from app.db import connect


@dataclass(frozen=True)
class PostStateUpdate:
    is_read: bool | None = None
    is_archived: bool | None = None
    is_favorite: bool | None = None
    progress_percent: int | None = None
    position_ref: str | None = None


def list_latest_posts(limit: int = 50, settings: Settings | None = None) -> list[dict[str, Any]]:
    safe_limit = max(1, min(limit, 200))

    with closing(connect(settings or get_settings())) as connection:
        rows = connection.execute(
            """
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
            ORDER BY COALESCE(posts.published_at, posts.created_at) DESC
            LIMIT ?
            """,
            (safe_limit,),
        ).fetchall()

    return [serialize_post_summary(row) for row in rows]


def get_post(post_id: str, settings: Settings | None = None) -> dict[str, Any] | None:
    with closing(connect(settings or get_settings())) as connection:
        row = connection.execute(
            """
            SELECT
                posts.id,
                posts.feed_id,
                feeds.title AS feed_title,
                post_content.content_json,
                post_content.payload_bytes,
                post_content.extraction_ms,
                post_content.extractor_version,
                COALESCE(post_state.is_read, 0) AS is_read,
                COALESCE(post_state.is_archived, 0) AS is_archived,
                COALESCE(post_state.is_favorite, 0) AS is_favorite,
                COALESCE(post_state.progress_percent, 0) AS progress_percent,
                post_state.position_ref
            FROM posts
            JOIN feeds ON feeds.id = posts.feed_id
            JOIN post_content ON post_content.post_id = posts.id
            LEFT JOIN post_state ON post_state.post_id = posts.id
            WHERE posts.id = ? AND feeds.deleted_at IS NULL
            """,
            (post_id,),
        ).fetchone()

    if row is None:
        return None

    post = json.loads(row["content_json"])
    post["metrics"] = {
        "payload_bytes": row["payload_bytes"],
        "extraction_ms": row["extraction_ms"],
        "extractor_version": row["extractor_version"],
    }
    post["state"] = {
        "is_read": bool(row["is_read"]),
        "is_archived": bool(row["is_archived"]),
        "is_favorite": bool(row["is_favorite"]),
        "progress_percent": row["progress_percent"],
        "position_ref": row["position_ref"],
    }
    return post


def update_post_state(
    post_id: str,
    update: PostStateUpdate,
    settings: Settings | None = None,
) -> dict[str, Any] | None:
    with closing(connect(settings or get_settings())) as connection:
        post_exists = connection.execute(
            """
            SELECT 1
            FROM posts
            JOIN feeds ON feeds.id = posts.feed_id
            WHERE posts.id = ? AND feeds.deleted_at IS NULL
            """,
            (post_id,),
        ).fetchone()
        if post_exists is None:
            return None

        connection.execute("INSERT OR IGNORE INTO post_state (post_id) VALUES (?)", (post_id,))
        connection.execute(
            """
            UPDATE post_state
            SET
                is_read = COALESCE(?, is_read),
                is_archived = COALESCE(?, is_archived),
                is_favorite = COALESCE(?, is_favorite),
                progress_percent = COALESCE(?, progress_percent),
                position_ref = COALESCE(?, position_ref),
                last_read_at = CASE
                    WHEN COALESCE(?, progress_percent) > 0 OR COALESCE(?, is_read) = 1
                    THEN strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
                    ELSE last_read_at
                END,
                updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
            WHERE post_id = ?
            """,
            (
                bool_to_int(update.is_read),
                bool_to_int(update.is_archived),
                bool_to_int(update.is_favorite),
                update.progress_percent,
                update.position_ref,
                update.progress_percent,
                bool_to_int(update.is_read),
                post_id,
            ),
        )
        connection.commit()
        row = connection.execute(
            """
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
            WHERE post_id = ?
            """,
            (post_id,),
        ).fetchone()

    return serialize_post_state(row)


def serialize_post_state(row: Any) -> dict[str, Any]:
    return {
        "post_id": row["post_id"],
        "is_read": bool(row["is_read"]),
        "is_archived": bool(row["is_archived"]),
        "is_favorite": bool(row["is_favorite"]),
        "progress_percent": row["progress_percent"],
        "position_ref": row["position_ref"],
        "last_read_at": row["last_read_at"],
        "updated_at": row["updated_at"],
    }


def bool_to_int(value: bool | None) -> int | None:
    if value is None:
        return None
    return 1 if value else 0


def serialize_post_summary(row: Any) -> dict[str, Any]:
    return {
        "id": row["id"],
        "feed_id": row["feed_id"],
        "feed_title": row["feed_title"],
        "title": row["title"],
        "author": row["author"],
        "summary": row["summary"],
        "canonical_url": row["canonical_url"],
        "published_at": row["published_at"],
        "updated_at": row["source_updated_at"],
        "word_count": row["word_count"],
        "reading_time_minutes": row["reading_time_minutes"],
        "created_at": row["created_at"],
        "state": {
            "is_read": bool(row["is_read"]),
            "is_archived": bool(row["is_archived"]),
            "is_favorite": bool(row["is_favorite"]),
            "progress_percent": row["progress_percent"],
            "position_ref": row["position_ref"],
        },
    }
