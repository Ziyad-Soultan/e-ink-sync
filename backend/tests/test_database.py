from contextlib import closing

from app.config import get_settings
from app.db import connect, initialize_database, remove_database_files, table_names


def test_initialize_database_creates_phase_one_tables() -> None:
    settings = get_settings()
    remove_database_files(settings.sqlite_path)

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
        }


def test_sqlite_pragmas_are_enabled() -> None:
    settings = get_settings()
    initialize_database(settings)

    with closing(connect(settings)) as connection:
        journal_mode = connection.execute("PRAGMA journal_mode").fetchone()[0]
        foreign_keys = connection.execute("PRAGMA foreign_keys").fetchone()[0]

    assert journal_mode == "wal"
    assert foreign_keys == 1
