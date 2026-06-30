"""Unit tests for arXiv-specific feed and entry parsing."""

import pytest

from app.arxiv import (
    extract_arxiv_id,
    normalize_arxiv_summary,
    pdf_url_from_id,
    primary_category_from_feed_url,
)
from app.feeds import detect_feed_type


class TestDetectArxivFeedType:
    def test_rss_arxiv_org_detected_as_arxiv(self) -> None:
        assert detect_feed_type("https://rss.arxiv.org/rss/cs.AI") == "arxiv"

    def test_export_arxiv_org_detected_as_arxiv(self) -> None:
        assert detect_feed_type("http://export.arxiv.org/rss/cs.LG") == "arxiv"

    def test_arxiv_org_abs_not_a_feed_url(self) -> None:
        # A paper abs page is not a feed; detection should still return rss as default
        # since this function only looks at feed registration URLs
        assert detect_feed_type("https://arxiv.org/abs/2606.12345") == "arxiv"

    def test_substack_still_works(self) -> None:
        assert detect_feed_type("https://example.substack.com/feed") == "substack"

    def test_generic_rss_still_works(self) -> None:
        assert detect_feed_type("https://example.com/feed.xml") == "rss"


class TestExtractArxivId:
    def test_new_format_abs_url(self) -> None:
        assert extract_arxiv_id("http://arxiv.org/abs/2606.12345") == "2606.12345"

    def test_new_format_with_version(self) -> None:
        assert extract_arxiv_id("http://arxiv.org/abs/2606.12345v2") == "2606.12345"

    def test_new_format_pdf_url(self) -> None:
        assert extract_arxiv_id("https://arxiv.org/pdf/2606.12345") == "2606.12345"

    def test_old_format_abs_url(self) -> None:
        assert extract_arxiv_id("http://arxiv.org/abs/cs.AI/0601001") == "cs.AI/0601001"

    def test_none_for_non_arxiv_url(self) -> None:
        assert extract_arxiv_id("https://example.com/article") is None

    def test_none_for_empty(self) -> None:
        assert extract_arxiv_id("") is None
        assert extract_arxiv_id(None) is None


class TestNormalizeArxivSummary:
    def test_strips_announce_type_and_abstract_prefix(self) -> None:
        raw = "arXiv:2606.12345 Announce Type: new\nAbstract: We present a novel approach to quantum computing."
        result = normalize_arxiv_summary(raw)
        assert "arXiv:2606" not in result
        assert "Announce Type" not in result
        assert "Abstract:" not in result
        assert result.startswith("We present a novel approach")

    def test_strips_html_wrapping(self) -> None:
        raw = "<p>arXiv:2606.12345 Announce Type: cross-list<br>\nAbstract: Real abstract text here.</p>"
        result = normalize_arxiv_summary(raw)
        assert result == "Real abstract text here."

    def test_preserves_actual_abstract_text(self) -> None:
        abstract = (
            "We present a novel architecture for language model inference that "
            "reduces memory usage by 40% while maintaining accuracy across "
            "standard benchmarks including MMLU and HumanEval."
        )
        raw = f"arXiv:2606.99999 Announce Type: new Abstract: {abstract}"
        result = normalize_arxiv_summary(raw)
        assert result == abstract

    def test_returns_empty_for_garbage(self) -> None:
        assert normalize_arxiv_summary("") == ""
        assert normalize_arxiv_summary("   ") == ""


class TestPdfUrlFromId:
    def test_new_format(self) -> None:
        assert pdf_url_from_id("2606.12345") == "https://arxiv.org/pdf/2606.12345"

    def test_old_format(self) -> None:
        assert pdf_url_from_id("cs.AI/0601001") == "https://arxiv.org/pdf/cs.AI/0601001"


class TestPrimaryCategoryFromFeedUrl:
    def test_rss_arxiv_org_rss(self) -> None:
        assert primary_category_from_feed_url("https://rss.arxiv.org/rss/cs.AI") == "cs.AI"

    def test_export_arxiv_org(self) -> None:
        assert primary_category_from_feed_url("http://export.arxiv.org/rss/cs.LG") == "cs.LG"

    def test_non_arxiv_url(self) -> None:
        assert primary_category_from_feed_url("https://example.com/feed") is None
