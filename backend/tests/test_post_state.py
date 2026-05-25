from fastapi.testclient import TestClient

from app.config import get_settings
from app.feeds import FeedCreate, create_feed
from app.main import app
from app.posts import get_post, list_latest_posts
from app.sync import SyncRequest, run_sync
from tests.test_sync import fake_fetcher


def synced_post_id() -> str:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))
    run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)
    return list_latest_posts(settings=settings)[0]["id"]


def test_update_post_state_round_trips_to_detail_and_latest(auth_headers: dict[str, str]) -> None:
    post_id = synced_post_id()
    client = TestClient(app)

    response = client.post(
        f"/posts/{post_id}/state",
        headers=auth_headers,
        json={
            "is_read": True,
            "is_archived": True,
            "is_favorite": True,
            "progress_percent": 82,
            "position_ref": "page:17",
        },
    )

    assert response.status_code == 200
    state = response.json()["state"]
    assert state["post_id"] == post_id
    assert state["is_read"] is True
    assert state["is_archived"] is True
    assert state["is_favorite"] is True
    assert state["progress_percent"] == 82
    assert state["position_ref"] == "page:17"
    assert state["last_read_at"] is not None

    detail = get_post(post_id)
    assert detail is not None
    assert detail["state"]["progress_percent"] == 82

    latest = client.get("/posts/latest", headers=auth_headers).json()["posts"][0]
    assert latest["state"]["is_archived"] is True
    assert latest["state"]["position_ref"] == "page:17"


def test_update_post_state_allows_partial_updates(auth_headers: dict[str, str]) -> None:
    post_id = synced_post_id()
    client = TestClient(app)

    first_response = client.post(
        f"/posts/{post_id}/state",
        headers=auth_headers,
        json={"progress_percent": 10, "position_ref": "page:2"},
    )
    second_response = client.post(
        f"/posts/{post_id}/state",
        headers=auth_headers,
        json={"is_favorite": True},
    )

    assert first_response.status_code == 200
    assert second_response.status_code == 200
    state = second_response.json()["state"]
    assert state["progress_percent"] == 10
    assert state["position_ref"] == "page:2"
    assert state["is_favorite"] is True


def test_update_post_state_rejects_invalid_progress(auth_headers: dict[str, str]) -> None:
    post_id = synced_post_id()
    client = TestClient(app)

    response = client.post(
        f"/posts/{post_id}/state",
        headers=auth_headers,
        json={"progress_percent": 101},
    )

    assert response.status_code == 422


def test_update_post_state_returns_404_for_missing_post(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)

    response = client.post(
        "/posts/post_missing/state",
        headers=auth_headers,
        json={"is_read": True},
    )

    assert response.status_code == 404
    assert response.json()["detail"]["error"]["code"] == "post_not_found"
