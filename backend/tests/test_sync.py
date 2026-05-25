from contextlib import closing
import json

import httpx
from fastapi.testclient import TestClient

from app.config import get_settings
from app.db import connect
from app.feeds import FeedCreate, create_feed
from app.main import app
from app.posts import list_latest_posts
from app.sync import SyncRequest, latest_sync_run, run_sync

RSS_FIXTURE = b"""<?xml version="1.0" encoding="UTF-8" ?>
<rss version="2.0">
  <channel>
    <title>Example Feed</title>
    <link>https://example.com</link>
    <description>Example description</description>
    <item>
      <guid>post-one</guid>
      <title>First Post</title>
      <link>https://example.com/first</link>
      <author>reader@example.com</author>
      <pubDate>Sun, 24 May 2026 12:00:00 GMT</pubDate>
      <description><![CDATA[<p>Hello <strong>e-ink</strong> reader.</p>]]></description>
    </item>
  </channel>
</rss>
"""


def fake_fetcher(_: str, __: dict[str, str], ___: float) -> httpx.Response:
    return httpx.Response(
        status_code=200,
        content=RSS_FIXTURE,
        headers={"etag": '"abc"', "last-modified": "Sun, 24 May 2026 12:10:00 GMT"},
    )


def test_run_sync_ingests_registered_feed() -> None:
    settings = get_settings()
    feed = create_feed(FeedCreate(url="https://example.com/feed.xml"))

    sync_run = run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)

    assert sync_run["status"] == "success"
    assert sync_run["feeds_checked"] == 1
    assert sync_run["posts_added"] == 1
    assert sync_run["posts_updated"] == 0
    assert sync_run["errors"] == []

    posts = list_latest_posts(settings=settings)
    assert len(posts) == 1
    assert posts[0]["feed_id"] == feed["id"]
    assert posts[0]["title"] == "First Post"
    assert posts[0]["summary"] == "Hello e-ink reader."
    assert posts[0]["canonical_url"] == "https://example.com/first"
    assert posts[0]["state"]["is_read"] is False

    with closing(connect(settings)) as connection:
        content = connection.execute("SELECT content_json FROM post_content").fetchone()
        feed_row = connection.execute("SELECT title, etag FROM feeds").fetchone()

    content_json = json.loads(content["content_json"])
    assert content_json["blocks"] == [["p", "Hello e-ink reader."]]
    assert feed_row["title"] == "Example Feed"
    assert feed_row["etag"] == '"abc"'


def test_run_sync_is_idempotent_when_feed_content_is_unchanged() -> None:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))

    first_run = run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)
    second_run = run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)

    assert first_run["posts_added"] == 1
    assert second_run["posts_added"] == 0
    assert second_run["posts_updated"] == 0


def test_latest_posts_endpoint_returns_synced_posts(auth_headers: dict[str, str]) -> None:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))
    run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)
    client = TestClient(app)

    response = client.get("/posts/latest", headers=auth_headers)

    assert response.status_code == 200
    assert response.json()["posts"][0]["title"] == "First Post"


def test_sync_status_returns_latest_run() -> None:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))

    run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)

    sync_run = latest_sync_run(settings=settings)
    assert sync_run is not None
    assert sync_run["status"] == "success"
    assert sync_run["posts_added"] == 1

