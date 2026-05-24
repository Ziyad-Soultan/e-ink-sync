from fastapi.testclient import TestClient

from app.config import get_settings
from app.db import remove_database_files
from app.main import app


def test_health() -> None:
    settings = get_settings()
    remove_database_files(settings.sqlite_path)

    client = TestClient(app)
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json()["status"] == "ok"
    assert response.json()["database"] == "ok"
