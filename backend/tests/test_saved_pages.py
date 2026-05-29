import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import get_settings
from app.feeds import delete_feed
from app.main import app
from app.posts import get_post, list_latest_posts
from app.saved_pages import SavedPageCreate, SavedPageFetchError, save_page
from app.sync import SyncRequest, run_sync

ARTICLE_HTML = b"""<!doctype html>
<html>
  <body>
    <article>
      <h1>Saved Article</h1>
      <p>This article was saved directly from a URL.</p>
    </article>
  </body>
</html>
"""


def fake_page_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
    if url == "https://example.com/article":
        return httpx.Response(status_code=200, content=ARTICLE_HTML)
    return httpx.Response(status_code=404)


def test_saved_pages_endpoint_requires_auth() -> None:
    client = TestClient(app)

    response = client.post("/saved-pages", json={"url": "https://example.com/article"})

    assert response.status_code == 401
    assert response.json()["detail"]["error"]["code"] == "unauthorized"


def test_saved_pages_endpoint_saves_selected_text_without_fetch(
    auth_headers: dict[str, str],
) -> None:
    client = TestClient(app)

    response = client.post(
        "/saved-pages",
        headers=auth_headers,
        json={
            "url": "https://example.com/clip",
            "title": "Selected Clip",
            "selected_text": "A quiet paragraph selected from the web.",
        },
    )

    assert response.status_code == 201
    saved_page = response.json()["saved_page"]
    assert saved_page["created"] is True
    assert saved_page["feed_id"] == "feed_saved_pages"
    assert saved_page["title"] == "Selected Clip"
    assert saved_page["extractor_version"] == "saved-selection-v1"

    post = get_post(saved_page["post_id"])
    assert post is not None
    assert post["source_title"] == "Saved Pages"
    assert post["blocks"] == [["p", "A quiet paragraph selected from the web."]]


def test_save_page_fetches_and_extracts_article_html() -> None:
    result = save_page(
        SavedPageCreate(url="https://example.com/article"),
        settings=get_settings(),
        fetcher=fake_page_fetcher,
    )

    assert result["created"] is True
    assert result["title"] == "Saved Article"
    assert result["word_count"] == 10
    assert result["extractor_version"] == "saved-page-html-v1"

    latest = list_latest_posts(settings=get_settings())
    assert latest[0]["id"] == result["post_id"]
    assert latest[0]["feed_title"] == "Saved Pages"


def test_save_page_updates_existing_saved_url() -> None:
    first = save_page(
        SavedPageCreate(url="https://example.com/article", selected_text="First version."),
        settings=get_settings(),
        fetcher=fake_page_fetcher,
    )
    second = save_page(
        SavedPageCreate(url="https://example.com/article", selected_text="Second version."),
        settings=get_settings(),
        fetcher=fake_page_fetcher,
    )

    assert first["created"] is True
    assert second["created"] is False
    assert second["updated"] is True
    assert second["post_id"] == first["post_id"]
    assert len(list_latest_posts(settings=get_settings())) == 1

    post = get_post(first["post_id"], settings=get_settings())
    assert post is not None
    assert post["blocks"] == [["p", "Second version."]]


def test_saved_pages_endpoint_rejects_invalid_url(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)

    response = client.post(
        "/saved-pages",
        headers=auth_headers,
        json={"url": "not-a-url", "selected_text": "Text"},
    )

    assert response.status_code == 422
    assert response.json()["detail"]["error"]["code"] == "invalid_saved_page_url"


def test_save_page_reports_fetch_failures() -> None:
    def failing_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
        return httpx.Response(status_code=500)

    with pytest.raises(SavedPageFetchError, match="HTTP 500"):
        save_page(
            SavedPageCreate(url="https://example.com/fails"),
            settings=get_settings(),
            fetcher=failing_fetcher,
        )


def test_sync_ignores_internal_saved_pages_feed() -> None:
    save_page(
        SavedPageCreate(url="https://example.com/clip", selected_text="Saved text."),
        settings=get_settings(),
        fetcher=fake_page_fetcher,
    )

    sync_run = run_sync(
        SyncRequest(),
        settings=get_settings(),
        fetcher=lambda *_: httpx.Response(status_code=500),
    )

    assert sync_run["status"] == "success"
    assert sync_run["feeds_checked"] == 0


def test_save_page_resurrects_internal_saved_pages_feed() -> None:
    first = save_page(
        SavedPageCreate(url="https://example.com/clip", selected_text="Saved text."),
        settings=get_settings(),
        fetcher=fake_page_fetcher,
    )
    delete_feed(first["feed_id"], settings=get_settings())

    second = save_page(
        SavedPageCreate(url="https://example.com/another", selected_text="More saved text."),
        settings=get_settings(),
        fetcher=fake_page_fetcher,
    )

    post = get_post(second["post_id"], settings=get_settings())
    assert post is not None
    assert post["source_title"] == "Saved Pages"
