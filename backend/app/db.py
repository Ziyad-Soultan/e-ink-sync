from collections.abc import Iterator
from contextlib import closing
from pathlib import Path
import sqlite3

from app.config import Settings, get_settings

SCHEMA_VERSION = 1


def connect(settings: Settings | None = None) -> sqlite3.Connection:
    settings = settings or get_settings()
    db_path = settings.sqlite_path
    db_path.parent.mkdir(parents=True, exist_ok=True)

    connection = sqlite3.connect(db_path)
    connection.row_factory = sqlite3.Row
    apply_pragmas(connection)
    return connection


def apply_pragmas(connection: sqlite3.Connection) -> None:
    connection.execute("PRAGMA journal_mode = WAL")
    connection.execute("PRAGMA foreign_keys = ON")
    connection.execute("PRAGMA synchronous = NORMAL")
    connection.execute("PRAGMA busy_timeout = 5000")


def initialize_database(settings: Settings | None = None) -> None:
    with closing(connect(settings)) as connection:
        create_schema(connection)
        connection.commit()


def database_status(settings: Settings | None = None) -> str:
    try:
        with closing(connect(settings)) as connection:
            connection.execute("SELECT 1").fetchone()
        return "ok"
    except sqlite3.Error:
        return "error"


def create_schema(connection: sqlite3.Connection) -> None:
    connection.executescript(
        """
        CREATE TABLE IF NOT EXISTS schema_migrations (
            version INTEGER PRIMARY KEY,
            applied_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
        );

        CREATE TABLE IF NOT EXISTS auth_profiles (
            id TEXT PRIMARY KEY,
            source_type TEXT NOT NULL,
            label TEXT NOT NULL,
            domain TEXT NOT NULL,
            encrypted_cookie_json TEXT,
            expires_at TEXT,
            created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
        );

        CREATE TABLE IF NOT EXISTS feeds (
            id TEXT PRIMARY KEY,
            url TEXT NOT NULL UNIQUE,
            site_url TEXT,
            title TEXT,
            description TEXT,
            feed_type TEXT NOT NULL DEFAULT 'rss',
            auth_profile_id TEXT REFERENCES auth_profiles(id) ON DELETE SET NULL,
            etag TEXT,
            last_modified TEXT,
            last_success_at TEXT,
            last_error_at TEXT,
            last_error_message TEXT,
            consecutive_failure_count INTEGER NOT NULL DEFAULT 0,
            deleted_at TEXT,
            created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
        );

        CREATE TABLE IF NOT EXISTS posts (
            id TEXT PRIMARY KEY,
            feed_id TEXT NOT NULL REFERENCES feeds(id) ON DELETE CASCADE,
            source_guid TEXT,
            canonical_url TEXT,
            title TEXT NOT NULL,
            author TEXT,
            summary TEXT,
            published_at TEXT,
            source_updated_at TEXT,
            first_seen_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            content_hash TEXT,
            word_count INTEGER NOT NULL DEFAULT 0,
            reading_time_minutes INTEGER NOT NULL DEFAULT 0,
            created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            UNIQUE(feed_id, source_guid)
        );

        CREATE UNIQUE INDEX IF NOT EXISTS idx_posts_canonical_url
            ON posts(canonical_url)
            WHERE canonical_url IS NOT NULL;

        CREATE INDEX IF NOT EXISTS idx_posts_feed_published
            ON posts(feed_id, published_at DESC);

        CREATE TABLE IF NOT EXISTS post_content (
            post_id TEXT PRIMARY KEY REFERENCES posts(id) ON DELETE CASCADE,
            schema_version INTEGER NOT NULL,
            content_json TEXT NOT NULL,
            content_text TEXT,
            payload_bytes INTEGER NOT NULL,
            extraction_ms REAL NOT NULL DEFAULT 0,
            extracted_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            extractor_version TEXT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS post_state (
            post_id TEXT PRIMARY KEY REFERENCES posts(id) ON DELETE CASCADE,
            is_read INTEGER NOT NULL DEFAULT 0 CHECK (is_read IN (0, 1)),
            is_archived INTEGER NOT NULL DEFAULT 0 CHECK (is_archived IN (0, 1)),
            is_favorite INTEGER NOT NULL DEFAULT 0 CHECK (is_favorite IN (0, 1)),
            progress_percent INTEGER NOT NULL DEFAULT 0
                CHECK (progress_percent BETWEEN 0 AND 100),
            position_ref TEXT,
            last_read_at TEXT,
            updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
        );

        CREATE TABLE IF NOT EXISTS sync_runs (
            id TEXT PRIMARY KEY,
            started_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            finished_at TEXT,
            status TEXT NOT NULL,
            feeds_checked INTEGER NOT NULL DEFAULT 0,
            posts_added INTEGER NOT NULL DEFAULT 0,
            posts_updated INTEGER NOT NULL DEFAULT 0,
            errors_json TEXT NOT NULL DEFAULT '[]'
        );

        CREATE TABLE IF NOT EXISTS sync_tombstones (
            id TEXT PRIMARY KEY,
            entity_type TEXT NOT NULL,
            entity_id TEXT NOT NULL,
            deleted_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
            UNIQUE(entity_type, entity_id)
        );

        INSERT OR IGNORE INTO schema_migrations(version) VALUES (1);
        """
    )
    ensure_column(connection, "post_content", "extraction_ms", "REAL NOT NULL DEFAULT 0")
    ensure_column(connection, "feeds", "deleted_at", "TEXT")


def ensure_column(
    connection: sqlite3.Connection,
    table_name: str,
    column_name: str,
    definition: str,
) -> None:
    columns = {
        row["name"]
        for row in connection.execute(f"PRAGMA table_info({table_name})").fetchall()
    }
    if column_name not in columns:
        connection.execute(f"ALTER TABLE {table_name} ADD COLUMN {column_name} {definition}")


def table_names(connection: sqlite3.Connection) -> Iterator[str]:
    rows = connection.execute(
        """
        SELECT name
        FROM sqlite_master
        WHERE type = 'table'
        ORDER BY name
        """
    ).fetchall()
    return (row["name"] for row in rows)


def remove_database_files(path: Path) -> None:
    for suffix in ("", "-shm", "-wal"):
        candidate = Path(f"{path}{suffix}")
        if candidate.exists():
            candidate.unlink()
