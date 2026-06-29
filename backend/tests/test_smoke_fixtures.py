from app.config import get_settings
from app.posts import get_post
from app.smoke_fixtures import seed_long_emulator_article
from app.sync import sync_changes


def test_seed_long_emulator_article_creates_deterministic_multi_page_saved_post() -> None:
    result = seed_long_emulator_article(settings=get_settings())

    assert result["title"] == "Long Emulator Pagination Smoke"
    assert result["word_count"] >= 900
    assert result["url"] == "https://eink-sync.local/smoke/long-emulator-pagination"

    post = get_post(result["post_id"], settings=get_settings())
    assert post is not None
    assert post["title"] == "Long Emulator Pagination Smoke"
    assert len(post["blocks"]) >= 12
    assert "MEASURED-PAGINATION-SMOKE-ANCHOR" in str(post["blocks"])

    changes = sync_changes(settings=get_settings())
    matching_posts = [post for post in changes["posts"] if post["id"] == result["post_id"]]
    assert len(matching_posts) == 1
    assert matching_posts[0]["word_count"] >= 900
