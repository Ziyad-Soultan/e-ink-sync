"""arXiv source adapter.

Detects arXiv feeds, normalizes arXiv RSS summary boilerplate, and extracts
paper-specific metadata (arxiv_id, pdf_url, primary_category).

For arXiv entries the RSS summary contains the authoritative abstract text.
Fetching the abs page is counter-productive because arxiv.org renders via
JavaScript and the HTML chrome is lower-quality than the feed summary itself.
"""

import re
from urllib.parse import urlparse

from app.content import html_to_text, normalize_whitespace

# Matches the path component after /abs/ or /pdf/ in an arXiv URL.
# Supports both new format (YYMM.NNNNN) and old format (subject/NNNNNNN).
_ARXIV_ID_RE = re.compile(
    r"(?:abs|pdf)/"
    r"("
    r"(?:[a-z.\-]+/\d{7})"   # old: cs.AI/0601001
    r"|"
    r"\d{4}\.\d{4,5}"        # new: 2606.12345
    r")"
    r"(?:v\d+)?",            # optional version
    re.IGNORECASE,
)

# Strips the arXiv boilerplate prefix that appears in RSS <description>.
# Example: "arXiv:2606.12345 Announce Type: new Abstract: <actual text>"
_BOILERPLATE_PREFIX_RE = re.compile(
    r"^arXiv:\S+\s+Announce\s+Type:\s+\S+\s+Abstract:\s*",
    re.IGNORECASE,
)

# Extracts the subject category from an arXiv RSS feed URL.
# e.g. https://rss.arxiv.org/rss/cs.AI → cs.AI
_CATEGORY_RE = re.compile(r"/rss/(.+?)/?$", re.IGNORECASE)


def extract_arxiv_id(url: str | None) -> str | None:
    """Extract an arXiv paper identifier from an abs or pdf URL."""
    if not url:
        return None
    match = _ARXIV_ID_RE.search(url)
    return match.group(1) if match else None


def normalize_arxiv_summary(raw: str) -> str:
    """Strip arXiv RSS boilerplate from a raw summary/description string.

    Removes HTML tags, the ``arXiv:ID Announce Type: … Abstract:`` prefix,
    and trailing metadata like ``Authors: …``.
    """
    text = html_to_text(raw)
    text = normalize_whitespace(text)
    cleaned = _BOILERPLATE_PREFIX_RE.sub("", text)
    return normalize_whitespace(cleaned)


def pdf_url_from_id(arxiv_id: str) -> str:
    """Construct the canonical PDF download URL for an arXiv paper ID."""
    return f"https://arxiv.org/pdf/{arxiv_id}"


def primary_category_from_feed_url(url: str) -> str | None:
    """Extract the primary subject category from an arXiv RSS feed URL.

    Only matches ``arxiv.org`` domains.
    """
    parsed = urlparse(url)
    if not parsed.netloc.endswith("arxiv.org"):
        return None
    match = _CATEGORY_RE.search(parsed.path)
    return match.group(1) if match else None


def is_arxiv_feed_url(url: str) -> bool:
    """Return True if the URL points at arxiv.org (any subdomain)."""
    parsed = urlparse(url)
    return parsed.netloc.endswith("arxiv.org")
