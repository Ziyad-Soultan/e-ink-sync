import os
from collections.abc import Iterator
from pathlib import Path

import pytest

os.environ.setdefault("EINK_SYNC_DATABASE_URL", "sqlite:///./data/test-eink-sync.db")
os.environ.setdefault("EINK_SYNC_API_TOKEN", "test-token")

from app.config import get_settings  # noqa: E402
from app.db import initialize_database, remove_database_files  # noqa: E402


@pytest.fixture(autouse=True)
def clean_database() -> Iterator[None]:
    get_settings.cache_clear()
    settings = get_settings()
    remove_database_files(settings.sqlite_path)
    initialize_database(settings)

    yield

    remove_database_files(settings.sqlite_path)


@pytest.fixture
def auth_headers() -> dict[str, str]:
    return {"Authorization": "Bearer test-token"}


@pytest.fixture
def test_db_path() -> Path:
    return get_settings().sqlite_path
