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

ARTICLE_FIXTURE = b"""<!doctype html>
<html>
  <head>
    <title>Noise</title>
    <script>console.log("never");</script>
    <style>body { color: red; }</style>
  </head>
  <body>
    <nav>Skip this navigation</nav>
    <article>
      <h1>First Post</h1>
      <p>Hello <strong>full</strong> article.</p>
      <blockquote>Quiet reading wins.</blockquote>
      <ul><li>One</li><li>Two</li></ul>
    </article>
  </body>
</html>
"""

CONTENT_ENCODED_FIXTURE = b"""<?xml version="1.0" encoding="UTF-8" ?>
<rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/">
  <channel>
    <title>Content Feed</title>
    <link>https://example.com</link>
    <description>Example description</description>
    <item>
      <guid>post-content</guid>
      <title>Full Feed Post</title>
      <link>https://example.com/full-feed-post</link>
      <author>reader@example.com</author>
      <pubDate>Sun, 24 May 2026 12:00:00 GMT</pubDate>
      <description>Short summary only.</description>
      <content:encoded><![CDATA[
        <article>
          <h1>Full Feed Post</h1>
          <p>This came directly from feed content.</p>
          <p>No extra network fetch should be required.</p>
        </article>
      ]]></content:encoded>
    </item>
  </channel>
</rss>
"""

ARXIV_STYLE_RSS_FIXTURE = b"""<?xml version="1.0" encoding="UTF-8" ?>
<rss version="2.0">
  <channel>
    <title>arXiv-like Feed</title>
    <link>https://arxiv.org</link>
    <description>Example description</description>
    <item>
      <guid>arxiv-post</guid>
      <title>Paper Title</title>
      <link>https://arxiv.org/abs/1234.56789</link>
      <author>Paper Author</author>
      <pubDate>Sun, 24 May 2026 12:00:00 GMT</pubDate>
      <description><![CDATA[Abstract: This is the much longer abstract text that should be preferred when the fetched article page mostly contains site chrome and boilerplate instead of the paper abstract itself. It contains enough words to clearly beat the junk extraction path.]]></description>
    </item>
  </channel>
</rss>
"""

ARXIV_STYLE_HTML_FIXTURE = b"""<!doctype html>
<html>
  <body>
    <main>
      <h1>arXivLabs: experimental projects with community collaborators</h1>
      <p>Short site chrome paragraph.</p>
    </main>
  </body>
</html>
"""


def fake_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
    if url == "https://example.com/first":
        return httpx.Response(status_code=200, content=ARTICLE_FIXTURE)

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
    assert posts[0]["word_count"] == 10
    assert posts[0]["state"]["is_read"] is False

    with closing(connect(settings)) as connection:
        content = connection.execute(
            """
            SELECT content_json, content_text, payload_bytes, extraction_ms, extractor_version
            FROM post_content
            """
        ).fetchone()
        feed_row = connection.execute("SELECT title, etag FROM feeds").fetchone()

    content_json = json.loads(content["content_json"])
    assert content_json["blocks"] == [
        ["h1", "First Post"],
        ["p", "Hello full article."],
        ["blockquote", "Quiet reading wins."],
        ["ul", ["One", "Two"]],
    ]
    assert content["content_text"] == "First Post Hello full article. Quiet reading wins. One Two"
    assert content["payload_bytes"] == len(content["content_json"].encode("utf-8"))
    assert content["extraction_ms"] < 200
    assert content["extractor_version"] == "article-html-v1"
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


def test_get_post_endpoint_returns_semantic_content(auth_headers: dict[str, str]) -> None:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))
    run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)
    post_id = list_latest_posts(settings=settings)[0]["id"]
    client = TestClient(app)

    response = client.get(f"/posts/{post_id}", headers=auth_headers)

    assert response.status_code == 200
    post = response.json()["post"]
    assert post["id"] == post_id
    assert post["blocks"][1] == ["p", "Hello full article."]
    assert post["metrics"]["payload_bytes"] > 0
    assert post["metrics"]["extraction_ms"] < 200
    assert post["state"]["is_read"] is False


def test_get_post_endpoint_returns_404_for_missing_post(auth_headers: dict[str, str]) -> None:
    client = TestClient(app)

    response = client.get("/posts/post_missing", headers=auth_headers)

    assert response.status_code == 404
    assert response.json()["detail"]["error"]["code"] == "post_not_found"


def test_sync_status_returns_latest_run() -> None:
    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))

    run_sync(SyncRequest(), settings=settings, fetcher=fake_fetcher)

    sync_run = latest_sync_run(settings=settings)
    assert sync_run is not None
    assert sync_run["status"] == "success"
    assert sync_run["posts_added"] == 1


def test_sync_falls_back_to_feed_summary_when_article_fetch_fails() -> None:
    def failing_article_fetcher(url: str, headers: dict[str, str], timeout: float) -> httpx.Response:
        if url == "https://example.com/first":
            return httpx.Response(status_code=500)
        return fake_fetcher(url, headers, timeout)

    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/feed.xml"))

    sync_run = run_sync(SyncRequest(), settings=settings, fetcher=failing_article_fetcher)

    assert sync_run["status"] == "success"
    with closing(connect(settings)) as connection:
        content = connection.execute(
            """
            SELECT content_json, content_text, extraction_ms, extractor_version
            FROM post_content
            """
        ).fetchone()

    assert json.loads(content["content_json"])["blocks"] == [["p", "Hello e-ink reader."]]
    assert content["content_text"] == "Hello e-ink reader."
    assert content["extraction_ms"] < 200
    assert content["extractor_version"] == "feed-summary-v1"


def test_sync_uses_feed_content_html_before_fetching_article_url() -> None:
    def content_feed_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
        if url == "https://example.com/full-feed-post":
            return httpx.Response(status_code=500)
        return httpx.Response(status_code=200, content=CONTENT_ENCODED_FIXTURE)

    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/content.xml"))

    sync_run = run_sync(SyncRequest(), settings=settings, fetcher=content_feed_fetcher)

    assert sync_run["status"] == "success"
    post = list_latest_posts(settings=settings)[0]
    assert post["title"] == "Full Feed Post"
    assert post["summary"] == "Short summary only."

    with closing(connect(settings)) as connection:
        content = connection.execute(
            "SELECT content_json, content_text, extractor_version FROM post_content"
        ).fetchone()

    assert json.loads(content["content_json"])["blocks"] == [
        ["h1", "Full Feed Post"],
        ["p", "This came directly from feed content."],
        ["p", "No extra network fetch should be required."],
    ]
    assert content["content_text"] == (
        "Full Feed Post This came directly from feed content. "
        "No extra network fetch should be required."
    )
    assert content["extractor_version"] == "feed-content-html-v1"


def test_sync_falls_back_to_summary_when_fetched_article_quality_is_worse() -> None:
    def arxiv_style_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
        if url == "https://arxiv.org/abs/1234.56789":
            return httpx.Response(status_code=200, content=ARXIV_STYLE_HTML_FIXTURE)
        return httpx.Response(status_code=200, content=ARXIV_STYLE_RSS_FIXTURE)

    settings = get_settings()
    create_feed(FeedCreate(url="https://example.com/arxiv.xml"))

    sync_run = run_sync(SyncRequest(), settings=settings, fetcher=arxiv_style_fetcher)

    assert sync_run["status"] == "success"

    with closing(connect(settings)) as connection:
        content = connection.execute(
            "SELECT content_json, content_text, extractor_version FROM post_content"
        ).fetchone()

    blocks = json.loads(content["content_json"])["blocks"]
    assert blocks == [[
        "p",
        "Abstract: This is the much longer abstract text that should be preferred when the fetched article page mostly contains site chrome and boilerplate instead of the paper abstract itself. It contains enough words to clearly beat the junk extraction path.",
    ]]
    assert content["content_text"].startswith("Abstract: This is the much longer abstract text")
    assert content["extractor_version"] == "feed-summary-v1"


# ---------------------------------------------------------------------------
# arXiv adapter integration tests
# ---------------------------------------------------------------------------

ARXIV_RSS_FIXTURE = b"""<?xml version="1.0" encoding="UTF-8" ?>
<rss version="2.0" xmlns:dc="http://purl.org/dc/elements/1.1/">
  <channel>
    <title>arXiv cs.AI</title>
    <link>https://arxiv.org</link>
    <description>arXiv cs.AI listings</description>
    <item>
      <guid>http://arxiv.org/abs/2606.12345</guid>
      <title>Efficient Inference for Large Language Models via Sparse Attention</title>
      <link>http://arxiv.org/abs/2606.12345</link>
      <dc:creator>Alice Chen, Bob Smith</dc:creator>
      <pubDate>Sun, 29 Jun 2026 00:00:00 GMT</pubDate>
      <description><![CDATA[<p>arXiv:2606.12345 Announce Type: new<br>
Abstract: We present SparseFormer, a novel architecture that reduces memory usage by forty percent while maintaining accuracy across standard benchmarks including MMLU and HumanEval. Our approach leverages dynamic sparsity patterns learned during pretraining.<br></p>
<p>Authors: Alice Chen, Bob Smith</p>]]></description>
    </item>
  </channel>
</rss>
"""


def test_sync_arxiv_feed_uses_abstract_without_fetching_abs_page() -> None:
    fetched_urls: list[str] = []

    def arxiv_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
        fetched_urls.append(url)
        if url == "https://rss.arxiv.org/rss/cs.AI":
            return httpx.Response(status_code=200, content=ARXIV_RSS_FIXTURE)
        # Any abs/pdf page fetch should not happen
        return httpx.Response(status_code=500)

    settings = get_settings()
    create_feed(FeedCreate(url="https://rss.arxiv.org/rss/cs.AI"))

    sync_run = run_sync(SyncRequest(), settings=settings, fetcher=arxiv_fetcher)

    assert sync_run["status"] == "success"
    assert sync_run["posts_added"] == 1

    # The only URL fetched should be the feed itself — no abs page fetch
    assert fetched_urls == ["https://rss.arxiv.org/rss/cs.AI"]

    post = list_latest_posts(settings=settings)[0]
    assert post["title"] == "Efficient Inference for Large Language Models via Sparse Attention"
    assert post["author"] == "Alice Chen, Bob Smith"

    with closing(connect(settings)) as connection:
        content = connection.execute(
            "SELECT content_json, content_text, extractor_version FROM post_content"
        ).fetchone()

    blocks = json.loads(content["content_json"])["blocks"]
    # The abstract should be clean — no arXiv boilerplate
    abstract_text = blocks[0][1] if blocks else ""
    assert "arXiv:2606" not in abstract_text
    assert "Announce Type" not in abstract_text
    assert "Abstract:" not in abstract_text
    assert abstract_text.startswith("We present SparseFormer")
    assert content["extractor_version"] == "arxiv-abstract-v1"


def test_sync_arxiv_stores_paper_metadata() -> None:
    def arxiv_fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
        if url == "https://rss.arxiv.org/rss/cs.AI":
            return httpx.Response(status_code=200, content=ARXIV_RSS_FIXTURE)
        return httpx.Response(status_code=500)

    settings = get_settings()
    create_feed(FeedCreate(url="https://rss.arxiv.org/rss/cs.AI"))

    sync_run = run_sync(SyncRequest(), settings=settings, fetcher=arxiv_fetcher)
    assert sync_run["status"] == "success"

    with closing(connect(settings)) as connection:
        content = connection.execute(
            "SELECT content_json FROM post_content"
        ).fetchone()

    payload = json.loads(content["content_json"])
    assert "paper" in payload
    paper = payload["paper"]
    assert paper["arxiv_id"] == "2606.12345"
    assert paper["pdf_url"] == "https://arxiv.org/pdf/2606.12345"
    assert paper["primary_category"] == "cs.AI"
