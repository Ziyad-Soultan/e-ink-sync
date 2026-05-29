from contextlib import closing

from fastapi.testclient import TestClient

from app.config import get_settings
from app.db import connect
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


def test_sync_changes_endpoint_rejects_malformed_opaque_cursor(
    auth_headers: dict[str, str],
) -> None:
    client = TestClient(app)

    response = client.get("/sync/changes?since=syncv1:not-valid", headers=auth_headers)

    assert response.status_code == 422
    assert response.json()["detail"]["error"]["code"] == "invalid_sync_cursor"


def test_sync_changes_returns_feed_and_post_tombstones_after_feed_delete() -> None:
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
        },
        {
            "entity_type": "post",
            "entity_id": post_id,
            "deleted_at": delete_result["deleted_at"],
        },
    ]
    assert list_latest_posts(settings=settings) == []
    client = TestClient(app)
    assert client.get(f"/posts/{post_id}", headers={"Authorization": "Bearer test-token"}).status_code == 404


def test_sync_changes_paginates_same_timestamp_feeds_without_skipping() -> None:
    settings = get_settings()
    first = create_feed(FeedCreate(url="https://example.com/one.xml"), settings=settings)
    second = create_feed(FeedCreate(url="https://example.com/two.xml"), settings=settings)
    feed_ids = sorted([first["id"], second["id"]])
    timestamp = "2026-05-24T00:00:00.000Z"
    with closing(connect(settings)) as connection:
        connection.execute(
            "UPDATE feeds SET updated_at = ? WHERE id IN (?, ?)",
            (timestamp, feed_ids[0], feed_ids[1]),
        )
        connection.commit()

    first_page = sync_changes(limit=1, settings=settings)
    second_page = sync_changes(since=first_page["cursor"], limit=1, settings=settings)

    assert first_page["has_more"] is True
    assert [feed["id"] for feed in first_page["feeds"]] == [feed_ids[0]]
    assert [feed["id"] for feed in second_page["feeds"]] == [feed_ids[1]]


def test_sync_changes_paginates_same_timestamp_posts_without_skipping() -> None:
    settings = get_settings()
    feed = create_feed(FeedCreate(url="https://example.com/feed.xml"), settings=settings)
    post_ids = ["post_a", "post_b"]
    timestamp = "2026-05-24T00:00:00.000Z"
    with closing(connect(settings)) as connection:
        for post_id in post_ids:
            connection.execute(
                """
                INSERT INTO posts (
                    id,
                    feed_id,
                    source_guid,
                    title,
                    created_at,
                    updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (post_id, feed["id"], post_id, post_id, timestamp, timestamp),
            )
        connection.commit()

    first_page = sync_changes(limit=1, settings=settings)
    second_page = sync_changes(since=first_page["cursor"], limit=1, settings=settings)

    assert first_page["has_more"] is True
    assert [post["id"] for post in first_page["posts"]] == ["post_a"]
    assert [post["id"] for post in second_page["posts"]] == ["post_b"]


def test_sync_changes_paginates_same_timestamp_states_without_skipping() -> None:
    settings = get_settings()
    feed = create_feed(FeedCreate(url="https://example.com/feed.xml"), settings=settings)
    post_ids = ["post_a", "post_b"]
    timestamp = "2026-05-24T00:00:00.000Z"
    with closing(connect(settings)) as connection:
        for post_id in post_ids:
            connection.execute(
                """
                INSERT INTO posts (
                    id,
                    feed_id,
                    source_guid,
                    title,
                    created_at,
                    updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (post_id, feed["id"], post_id, post_id, timestamp, timestamp),
            )
            connection.execute(
                """
                INSERT INTO post_state (post_id, progress_percent, updated_at)
                VALUES (?, ?, ?)
                """,
                (post_id, 10, timestamp),
            )
        connection.commit()

    first_page = sync_changes(limit=1, settings=settings)
    second_page = sync_changes(since=first_page["cursor"], limit=1, settings=settings)

    assert first_page["has_more"] is True
    assert [state["post_id"] for state in first_page["states"]] == ["post_a"]
    assert [state["post_id"] for state in second_page["states"]] == ["post_b"]


def test_sync_changes_paginates_same_timestamp_tombstones_without_skipping() -> None:
    settings = get_settings()
    first = create_feed(FeedCreate(url="https://example.com/one.xml"), settings=settings)
    second = create_feed(FeedCreate(url="https://example.com/two.xml"), settings=settings)
    feed_ids = sorted([first["id"], second["id"]])
    timestamp = "2026-05-24T00:00:00.000Z"

    delete_feed(feed_ids[0], settings=settings)
    delete_feed(feed_ids[1], settings=settings)
    with closing(connect(settings)) as connection:
        connection.execute(
            "UPDATE sync_tombstones SET deleted_at = ? WHERE entity_id IN (?, ?)",
            (timestamp, feed_ids[0], feed_ids[1]),
        )
        connection.commit()

    first_page = sync_changes(limit=1, settings=settings)
    second_page = sync_changes(since=first_page["cursor"], limit=1, settings=settings)

    assert first_page["has_more"] is True
    assert [item["entity_id"] for item in first_page["deleted"]] == [feed_ids[0]]
    assert [item["entity_id"] for item in second_page["deleted"]] == [feed_ids[1]]
