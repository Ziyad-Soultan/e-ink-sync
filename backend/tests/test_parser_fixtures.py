import json
from pathlib import Path
from time import perf_counter

import pytest

from app.content import block_text, extract_semantic_blocks
from app.sync import build_content_json

FIXTURE_DIR = Path(__file__).parent / "fixtures" / "html"


@pytest.mark.parametrize(
    ("fixture_name", "expected_blocks", "forbidden_text"),
    [
        (
            "article_semantic.html",
            [
                ["h1", "Readable Fixture"],
                ["p", "First paragraph with useful text for the reader."],
                ["h2", "Section Heading"],
                ["p", "Second paragraph keeps semantic order intact."],
                ["blockquote", "A calm reader beats an engagement feed."],
                ["ul", ["Offline first", "E-ink first"]],
                ["ol", ["Fetch", "Sanitize", "Read"]],
                ["pre", "preformatted text survives"],
                ["hr"],
            ],
            [
                "Site chrome should not be extracted.",
                "Navigation should not be extracted.",
                "Footer should not be extracted.",
            ],
        ),
        (
            "body_fallback_with_chrome.html",
            [
                ["h1", "Body Fallback Article"],
                ["p", "The extractor should still find readable content without article markup."],
                ["p", "Chrome around the article should not leak into the e-ink payload."],
            ],
            [
                "Publication Header",
                "Subscribe, share, and follow everywhere.",
                "Related stories and advertisement copy.",
                "Legal, privacy, and social links.",
            ],
        ),
        (
            "nested_noise.html",
            [
                ["h1", "Nested Noise Fixture"],
                ["p", "Text can contain inline emphasis, links, and messy spacing."],
                [
                    "blockquote",
                    "The semantic text should normalize whitespace without keeping unsafe markup.",
                ],
            ],
            ["Hidden decorative text should not be extracted."],
        ),
    ],
)
def test_html_fixture_extracts_expected_semantic_blocks(
    fixture_name: str,
    expected_blocks: list[list[object]],
    forbidden_text: list[str],
) -> None:
    html = (FIXTURE_DIR / fixture_name).read_bytes()

    blocks = extract_semantic_blocks(html)
    text = block_text(blocks)

    assert blocks == expected_blocks
    for value in forbidden_text:
        assert value not in text


def test_html_fixture_extraction_stays_under_200ms_budget() -> None:
    html = (FIXTURE_DIR / "article_semantic.html").read_bytes()
    start = perf_counter()

    blocks = extract_semantic_blocks(html)
    elapsed_ms = (perf_counter() - start) * 1000

    assert blocks
    assert elapsed_ms < 200


def test_generated_long_fixture_payload_stays_under_25kb_and_200ms() -> None:
    paragraphs = []
    for paragraph_index in range(20):
        words = [f"w{paragraph_index}_{word_index}" for word_index in range(100)]
        paragraphs.append(f"<p>{' '.join(words)}</p>")
    html = f"<article><h1>Long Fixture</h1>{''.join(paragraphs)}</article>"

    start = perf_counter()
    blocks = extract_semantic_blocks(html)
    payload = json.dumps(
        build_content_json(
            post_id="post_fixture_long",
            feed_id="feed_fixture",
            feed_title="Fixture Feed",
            title="Long Fixture",
            author=None,
            canonical_url="https://example.com/long",
            published_at="2026-05-29T00:00:00Z",
            source_updated_at=None,
            word_count=2002,
            reading_time_minutes=9,
            content_hash="2" * 64,
            blocks=blocks,
        ),
        separators=(",", ":"),
    )
    elapsed_ms = (perf_counter() - start) * 1000

    assert len(blocks) == 21
    assert len(payload.encode("utf-8")) < 25_000
    assert elapsed_ms < 200
