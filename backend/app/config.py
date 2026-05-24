from functools import lru_cache
from pathlib import Path
from urllib.parse import unquote, urlparse

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file="../.env",
        env_prefix="EINK_SYNC_",
        extra="ignore",
    )

    env: str = "development"
    host: str = "0.0.0.0"
    port: int = 8080
    database_url: str = "sqlite:///./data/eink-sync.db"
    api_token: str = "dev-change-me-before-sharing"
    secret_key: str = "dev-change-me-before-sharing"
    sync_interval_minutes: int = 30
    http_timeout_seconds: int = 20
    user_agent: str = "E-Ink-Sync/0.1"

    @property
    def sqlite_path(self) -> Path:
        parsed = urlparse(self.database_url)

        if parsed.scheme != "sqlite":
            raise ValueError("Only sqlite database URLs are supported in Phase 1.")

        if parsed.netloc:
            raise ValueError("SQLite database URL must not include a host.")

        raw_path = unquote(parsed.path)
        if raw_path.startswith("/") and not raw_path.startswith("//"):
            raw_path = raw_path[1:]

        return Path(raw_path)


@lru_cache
def get_settings() -> Settings:
    return Settings()
