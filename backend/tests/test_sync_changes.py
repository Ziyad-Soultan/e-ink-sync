from fastapi.testclient import TestClient

from app.config import get_settings
from app.feeds import FeedCreate, create_feed
from app.feeds import delete_feed
from app.main import app
from app.posts import PostStateUpdate, list_latest_posts, update_post_state
from app.sync import SyncRequest, run_sync, sync_changes
from tests.test_sync import fake_fetcher


def seed_synced_post() -> str:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))
    run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)
    return list_latest_posts(settings=settings)[0]["id"]


def test_initial_sync_changes_include_feeds_posts_and_states() -> None:
    seed_synced_post()

    changes = sync_changes()

    assert changes["cursor"]
    assert len(changes["feeds"]) == 1
    assert len(changes["posts"]) == 1
    assert len(changes["states"]) == 1
    assert changes["deleted"] == []
    assert changes["has_more"] is False
    assert changes["posts"][0]["title"] == "First Post"


def test_sync_changes_since_cursor_returns_only_later_state_changes() -> None:
    post_id = seed_synced_post()
    first_changes = sync_changes()

    update_post_state(
        post_id,
        PostStateUpdate(is_read=True, progress_percent=42, position_ref="page:9"),
    )
    second_changes = sync_changes(since=first_changes["cursor"])

    assert second_changes["feeds"] == []
    assert second_changes["posts"] == []
    assert len(second_changes["states"]) == 1
    assert second_changes["states"][0]["post_id"] == post_id
    assert second_changes["states"][0]["progress_percent"] == 42


def test_sync_changes_endpoint_requires_auth() -> None:
    client = TestClient(app)

    response = client.get("/sync/changes")

    assert response.status_code == 401


def test_sync_changes_endpoint_returns_changes(auth_headers: dict[str, str]) -> None:
    seed_synced_post()
    client = TestClient(app)

    response = client.get("/sync/changes", headers=auth_headers)

    assert response.status_code == 200
    assert response.json()["posts"][0]["title"] == "First Post"


def test_sync_changes_returns_feed_tombstone_after_delete() -> None:
    post_id = seed_synced_post()
    settings = get_settings()
    initial_changes = sync_changes(settings=settings)
    feed_id = list_latest_posts(settings=settings)[0]["feed_id"]

    delete_result = delete_feed(feed_id, settings=settings)
    changes = sync_changes(since=initial_changes["cursor"], settings=settings)

    assert delete_result is not None
    assert changes["feeds"] == []
    assert changes["posts"] == []
    assert changes["states"] == []
    assert changes["deleted"] == [
        {
            "entity_type": "feed",
            "entity_id": feed_id,
            "deleted_at": delete_result["deleted_at"],
        }
    ]
    assert list_latest_posts(settings=settings) == []
    client = TestClient(app)
    assert client.get(f"/posts/{post_id}", headers={"Authorization": "Bearer test-token"}).status_code == 404
