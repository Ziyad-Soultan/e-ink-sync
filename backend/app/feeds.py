from contextlib import closing
from dataclasses import dataclass
import sqlite3
from typing import Any
from urllib.parse import urlparse
from uuid import uuid4

from app.config import Settings, get_settings
from app.db import connect


@dataclass(frozen=True)
class FeedCreate:
    url: str
    title: str | None = None


def create_feed(feed: FeedCreate, settings: Settings | None = None) -> dict[str, Any]:
    normalized_url = normalize_feed_url(feed.url)
    feed_id = f"feed_{uuid4().hex}"

    try:
        with closing(connect(settings or get_settings())) as connection:
            row = connection.execute(
                """
                INSERT INTO feeds (id, url, title, feed_type)
                VALUES (?, ?, ?, ?)
                RETURNING
                    id,
                    url,
                    site_url,
                    title,
                    description,
                    feed_type,
                    last_success_at,
                    last_error_at,
                    last_error_message,
                    consecutive_failure_count,
                    created_at,
                    updated_at
                """,
                (feed_id, normalized_url, feed.title, detect_feed_type(normalized_url)),
            ).fetchone()
            connection.commit()
            return serialize_feed(row)
    except sqlite3.IntegrityError as exc:
        raise DuplicateFeedError(normalized_url) from exc


def list_feeds(settings: Settings | None = None) -> list[dict[str, Any]]:
    with closing(connect(settings or get_settings())) as connection:
        rows = connection.execute(
            """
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
            GROUP BY feeds.id
            ORDER BY feeds.created_at DESC
            """
        ).fetchall()

    return [serialize_feed(row) for row in rows]


def normalize_feed_url(url: str) -> str:
    value = url.strip()
    parsed = urlparse(value)

    if parsed.scheme not in {"http", "https"} or not parsed.netloc:
        raise InvalidFeedUrlError(url)

    return value


def detect_feed_type(url: str) -> str:
    parsed = urlparse(url)
    if parsed.netloc.endswith("substack.com") and parsed.path.rstrip("/") == "/feed":
        return "substack"
    return "rss"


def serialize_feed(row: sqlite3.Row) -> dict[str, Any]:
    return {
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
        "created_at": row["created_at"],
        "updated_at": row["updated_at"],
        "unread_count": row["unread_count"] if "unread_count" in row.keys() else 0,
    }


class DuplicateFeedError(ValueError):
    def __init__(self, url: str) -> None:
        super().__init__(f"Feed already exists: {url}")
        self.url = url


class InvalidFeedUrlError(ValueError):
    def __init__(self, url: str) -> None:
        super().__init__(f"Invalid feed URL: {url}")
        self.url = url
