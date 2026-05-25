import json
from time import perf_counter

from app.sync import CONTENT_SCHEMA_VERSION, build_content_json


def test_generated_2000_word_article_payload_stays_under_25kb() -> None:
    words = [f"word{i}" for i in range(2000)]
    paragraphs = [" ".join(words[index : index + 100]) for index in range(0, len(words), 100)]
    blocks = [["p", paragraph] for paragraph in paragraphs]
    content_hash = "0" * 64

    payload = json.dumps(
        build_content_json(
            post_id="post_test",
            feed_id="feed_test",
            feed_title="Fixture Feed",
            title="Fixture Article",
            author="Fixture Author",
            canonical_url="https://example.com/article",
            published_at="2026-05-25T00:00:00Z",
            source_updated_at=None,
            word_count=2000,
            reading_time_minutes=9,
            content_hash=content_hash,
            blocks=blocks,
        ),
        separators=(",", ":"),
    )

    assert CONTENT_SCHEMA_VERSION == 1
    assert len(payload.encode("utf-8")) < 25_000


def test_semantic_payload_serialization_is_fast_for_2000_word_article() -> None:
    blocks = [["p", " ".join(["word"] * 100)] for _ in range(20)]

    start = perf_counter()
    payload = json.dumps(
        build_content_json(
            post_id="post_perf",
            feed_id="feed_perf",
            feed_title="Fixture Feed",
            title="Fixture Article",
            author=None,
            canonical_url=None,
            published_at=None,
            source_updated_at=None,
            word_count=2000,
            reading_time_minutes=9,
            content_hash="1" * 64,
            blocks=blocks,
        ),
        separators=(",", ":"),
    )
    elapsed_ms = (perf_counter() - start) * 1000

    assert payload
    assert elapsed_ms < 200
