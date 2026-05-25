from fastapi.testclient import TestClient

from app.main import app


def test_list_feeds_requires_auth() -> None:
    client = TestClient(app)

    response = client.get("/feeds")

    assert response.status_code == 401
    assert response.json()["detail"]["error"]["code"] == "unauthorized"


def test_create_and_list_feed(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)

    create_response = client.post(
        "/feeds",
        headers=auth_headers,
        json={"url": "https://example.com/feed.xml", "title": "Example Feed"},
    )

    assert create_response.status_code == 201
    feed = create_response.json()["feed"]
    assert feed["id"].startswith("feed_")
    assert feed["url"] == "https://example.com/feed.xml"
    assert feed["title"] == "Example Feed"
    assert feed["feed_type"] == "rss"
    assert feed["unread_count"] == 0

    list_response = client.get("/feeds", headers=auth_headers)

    assert list_response.status_code == 200
    assert list_response.json()["feeds"][0] == feed


def test_create_feed_detects_public_substack_feed(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)

    response = client.post(
        "/feeds",
        headers=auth_headers,
        json={"url": "https://example.substack.com/feed"},
    )

    assert response.status_code == 201
    assert response.json()["feed"]["feed_type"] == "substack"


def test_create_feed_rejects_invalid_url(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)

    response = client.post(
        "/feeds",
        headers=auth_headers,
        json={"url": "not-a-url"},
    )

    assert response.status_code == 422
    assert response.json()["detail"]["error"]["code"] == "invalid_feed_url"


def test_create_feed_rejects_duplicate_url(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)
    payload = {"url": "https://example.com/feed.xml"}

    first_response = client.post("/feeds", headers=auth_headers, json=payload)
    second_response = client.post("/feeds", headers=auth_headers, json=payload)

    assert first_response.status_code == 201
    assert second_response.status_code == 409
    assert second_response.json()["detail"]["error"]["code"] == "duplicate_feed"
