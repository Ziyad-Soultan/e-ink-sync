from contextlib import closing
from dataclasses import dataclass
import sqlite3
from typing import Any
from urllib.parse import urlparse
from uuid import uuid4
from xml.etree import ElementTree

from app.config import Settings, get_settings
from app.db import connect


@dataclass(frozen=True)
class FeedCreate:
    url: str
    title: str | None = None


@dataclass(frozen=True)
class OpmlFeedCandidate:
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
                    deleted_at,
                    created_at,
                    updated_at
                """,
                (feed_id, normalized_url, feed.title, detect_feed_type(normalized_url)),
            ).fetchone()
            connection.commit()
            return serialize_feed(row)
    except sqlite3.IntegrityError as exc:
        raise DuplicateFeedError(normalized_url) from exc


def import_opml_feeds(opml: str, settings: Settings | None = None) -> dict[str, Any]:
    candidates = parse_opml_feed_candidates(opml)
    created: list[dict[str, Any]] = []
    skipped: list[dict[str, str | None]] = []
    invalid: list[dict[str, str]] = []
    seen_urls: set[str] = set()

    with closing(connect(settings or get_settings())) as connection:
        for candidate in candidates:
            try:
                normalized_url = normalize_feed_url(candidate.url)
            except InvalidFeedUrlError:
                invalid.append({"url": candidate.url, "reason": "invalid_feed_url"})
                continue

            if normalized_url in seen_urls:
                skipped.append(
                    {
                        "url": normalized_url,
                        "reason": "duplicate_in_import",
                        "feed_id": None,
                    }
                )
                continue
            seen_urls.add(normalized_url)

            existing = connection.execute(
                "SELECT id FROM feeds WHERE url = ?",
                (normalized_url,),
            ).fetchone()
            if existing is not None:
                skipped.append(
                    {
                        "url": normalized_url,
                        "reason": "duplicate_feed",
                        "feed_id": existing["id"],
                    }
                )
                continue

            feed_id = f"feed_{uuid4().hex}"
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
                    deleted_at,
                    created_at,
                    updated_at
                """,
                (
                    feed_id,
                    normalized_url,
                    candidate.title,
                    detect_feed_type(normalized_url),
                ),
            ).fetchone()
            created.append(serialize_feed(row))

        connection.commit()

    return {
        "created_count": len(created),
        "skipped_count": len(skipped),
        "invalid_count": len(invalid),
        "created": created,
        "skipped": skipped,
        "invalid": invalid,
    }


def parse_opml_feed_candidates(opml: str) -> list[OpmlFeedCandidate]:
    try:
        root = ElementTree.fromstring(opml)
    except ElementTree.ParseError as exc:
        raise InvalidOpmlError("OPML XML is malformed.") from exc

    if local_name(root.tag).lower() != "opml":
        raise InvalidOpmlError("OPML root element must be <opml>.")

    candidates: list[OpmlFeedCandidate] = []
    for outline in root.iter():
        if local_name(outline.tag).lower() != "outline":
            continue
        url = outline_attribute(outline, "xmlUrl")
        if not url:
            continue
        candidates.append(
            OpmlFeedCandidate(
                url=url,
                title=outline_attribute(outline, "title") or outline_attribute(outline, "text"),
            )
        )

    return candidates


def outline_attribute(element: ElementTree.Element, name: str) -> str | None:
    for key, value in element.attrib.items():
        if key.lower() == name.lower():
            normalized = value.strip()
            if normalized:
                return normalized
    return None


def local_name(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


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
            GROUP BY feeds.id
            ORDER BY feeds.created_at DESC
            """
        ).fetchall()

    return [serialize_feed(row) for row in rows]


def delete_feed(feed_id: str, settings: Settings | None = None) -> dict[str, str] | None:
    with closing(connect(settings or get_settings())) as connection:
        row = connection.execute(
            "SELECT id FROM feeds WHERE id = ? AND deleted_at IS NULL",
            (feed_id,),
        ).fetchone()
        if row is None:
            return None

        post_rows = connection.execute(
            "SELECT id FROM posts WHERE feed_id = ? ORDER BY id ASC",
            (feed_id,),
        ).fetchall()
        deleted_at = connection.execute(
            "SELECT strftime('%Y-%m-%dT%H:%M:%fZ', 'now') AS deleted_at"
        ).fetchone()["deleted_at"]
        connection.execute(
            """
            UPDATE feeds
            SET
                deleted_at = ?,
                updated_at = ?
            WHERE id = ?
            """,
            (deleted_at, deleted_at, feed_id),
        )
        connection.execute(
            """
            INSERT INTO sync_tombstones (id, entity_type, entity_id, deleted_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT(entity_type, entity_id) DO UPDATE SET
                deleted_at = excluded.deleted_at
            """,
            (f"tombstone_feed_{feed_id}", "feed", feed_id, deleted_at),
        )
        connection.executemany(
            """
            INSERT INTO sync_tombstones (id, entity_type, entity_id, deleted_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT(entity_type, entity_id) DO UPDATE SET
                deleted_at = excluded.deleted_at
            """,
            [
                (f"tombstone_post_{post['id']}", "post", post["id"], deleted_at)
                for post in post_rows
            ],
        )
        connection.commit()

    return {"status": "deleted", "feed_id": feed_id, "deleted_at": deleted_at}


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
    if parsed.netloc.endswith("arxiv.org"):
        return "arxiv"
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
        "deleted_at": row["deleted_at"] if "deleted_at" in row.keys() else None,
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


class InvalidOpmlError(ValueError):
    def __init__(self, message: str) -> None:
        super().__init__(message)
        self.message = message
