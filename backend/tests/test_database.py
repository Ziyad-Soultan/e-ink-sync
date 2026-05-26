from contextlib import closing

from app.config import get_settings
from app.db import connect, initialize_database, table_names


def test_initialize_database_creates_phase_one_tables() -> None:
    settings = get_settings()

    initialize_database(settings)

    with closing(connect(settings)) as connection:
        assert set(table_names(connection)) >= {
            "auth_profiles",
            "feeds",
            "post_content",
            "post_state",
            "posts",
            "schema_migrations",
            "sync_runs",
            "sync_tombstones",
        }
        columns = {
            row["name"]
            for row in connection.execute("PRAGMA table_info(post_content)").fetchall()
        }
        assert "extraction_ms" in columns
        feed_columns = {
            row["name"]
            for row in connection.execute("PRAGMA table_info(feeds)").fetchall()
        }
        assert "deleted_at" in feed_columns


def test_sqlite_pragmas_are_enabled() -> None:
    settings = get_settings()
    initialize_database(settings)

    with closing(connect(settings)) as connection:
        journal_mode = connection.execute("PRAGMA journal_mode").fetchone()[0]
        foreign_keys = connection.execute("PRAGMA foreign_keys").fetchone()[0]

    assert journal_mode == "wal"
    assert foreign_keys == 1
