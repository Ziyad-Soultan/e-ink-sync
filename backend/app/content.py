from html.parser import HTMLParser
from re import sub
from typing import Any

from selectolax.parser import HTMLParser as SelectolaxParser


class TextExtractor(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self._parts: list[str] = []

    def handle_data(self, data: str) -> None:
        self._parts.append(data)

    def text(self) -> str:
        return normalize_whitespace(" ".join(self._parts))


def html_to_text(value: str | None) -> str:
    if not value:
        return ""

    parser = TextExtractor()
    parser.feed(value)
    return parser.text()


def normalize_whitespace(value: str) -> str:
    text = sub(r"\s+", " ", value).strip()
    return sub(r"\s+([,.;:!?])", r"\1", text)


def blocks_from_text(value: str) -> list[list[str]]:
    text = normalize_whitespace(value)
    if not text:
        return []
    return [["p", text]]


BOILERPLATE_SELECTORS = (
    "script",
    "style",
    "iframe",
    "form",
    "input",
    "button",
    "svg",
    "noscript",
    "nav",
    "header",
    "footer",
    "aside",
    "menu",
    '[role="navigation"]',
    '[role="banner"]',
    '[role="contentinfo"]',
    '[aria-hidden="true"]',
    '[id*="comment"]',
    '[class*="comment"]',
    '[class*="share"]',
    '[class*="share-button"]',
    '[class*="adsbygoogle"]',
    '[class*="ad-slot"]',
    '[data-ad-slot]',
    '[class*="related"]',
    '[id*="comicNav"]',
    '[class*="comicNav"]',
)

# Tags that are walked out of the chosen content root in document order.
SEMANTIC_TAGS: set[str] = {"h1", "h2", "h3", "p", "blockquote", "pre", "ul", "ol", "hr"}
SEMANTIC_SELECTOR = ", ".join(sorted(SEMANTIC_TAGS))

# A paragraph needs at least this many characters to count as "real" prose for
# readability scoring. Matches the threshold used by Mozilla Readability.
MIN_PARAGRAPH_LENGTH = 25

# Element tags that may act as a content container candidate.
CONTAINER_TAGS: set[str] = {
    "article",
    "main",
    "section",
    "div",
    "body",
    "td",
    "li",
    "blockquote",
}

# Explicit, high-priority content roots considered before Readability scoring.
PRIORITY_ROOT_SELECTORS: tuple[str, ...] = (
    "article",
    "main",
    '[role="main"]',
    "#comic",
    '[id*="comic"]',
    "body",
)


def extract_semantic_blocks(html: str | bytes) -> list[list[Any]]:
    parser = SelectolaxParser(html)

    for node in parser.css(", ".join(BOILERPLATE_SELECTORS)):
        node.decompose()

    root = select_content_root(parser)
    if root is None:
        return []

    blocks: list[list[Any]] = []
    for node in root.traverse():
        tag = node.tag
        if tag in {"h1", "h2", "h3", "p", "blockquote", "pre"} and has_ancestor_tag(
            node,
            {"ul", "ol"},
        ):
            continue
        if tag in {"h1", "h2", "h3", "p", "blockquote", "pre"}:
            text = normalize_whitespace(node.text(separator=" "))
            if text:
                blocks.append([tag, text])
        elif tag in {"ul", "ol"}:
            items = [
                normalize_whitespace(item.text(separator=" "))
                for item in node.css("li")
                if normalize_whitespace(item.text(separator=" "))
            ]
            if items:
                blocks.append([tag, items])
        elif tag == "hr":
            blocks.append(["hr"])
        elif tag == "img":
            title = node.attributes.get("title", "")
            alt = node.attributes.get("alt", "")
            img_text = normalize_whitespace(title or alt)
            if len(img_text) > 10:
                blocks.append(["p", img_text])

    return dedupe_adjacent_blocks(blocks)


def select_content_root(parser: SelectolaxParser) -> Any | None:
    """Pick the highest-scoring content container.

    Mirrors the first pass of Mozilla Readability: collect candidate containers
    (explicit semantic roots plus the direct parents of substantial paragraphs),
    score each for readability quality, and prefer the best. When no candidate
    has any real prose we fall back to the original structural priority order so
    heading/list-only pages keep their existing behaviour.
    """
    # Prefer comic containers for image-heavy pages (e.g. xkcd) where the real
    # content lives in img title/alt attributes rather than paragraph text.
    comic_root = first_node(parser, ["#comic", '[id*="comic"]'])
    if comic_root is not None:
        return comic_root

    candidates: list[Any] = []

    # Explicit semantic containers are always candidates and are placed first so
    # that `max()` breaks score ties in their favour (e.g. <article> over <body>).
    for selector in ("article", "main", '[role="main"]'):
        candidates.extend(parser.css(selector))

    # The direct parent of every substantial paragraph is the classic Readability
    # candidate. Restricting to direct parents stops a broad ancestor (typically
    # <body>) from winning simply by aggregating all paragraph text on the page.
    for paragraph in parser.css("p"):
        if len(normalize_whitespace(paragraph.text(separator=" "))) < MIN_PARAGRAPH_LENGTH:
            continue
        parent = paragraph.parent
        if parent is not None and parent.tag in CONTAINER_TAGS:
            candidates.append(parent)

    if not candidates:
        return first_node(parser, list(PRIORITY_ROOT_SELECTORS))

    best = max(candidates, key=readability_score)
    if readability_score(best) <= 0.0:
        return first_node(parser, list(PRIORITY_ROOT_SELECTORS))
    return best


def readability_score(node: Any) -> float:
    """Heuristic content-quality score for a candidate container node.

    Combines three readability signals, all measured over the node's subtree:

    * **paragraph density** -- how much of the text lives in substantial ``<p>``
      blocks rather than scattered snippets;
    * **link density** -- the share of text wrapped in anchors. Navigation,
      sidebars, comments and related-link widgets run link-hot, so a high value
      deprioritises a container;
    * **text-to-tag ratio** -- characters of text per element node. Dense prose
      scores higher than markup-heavy chrome.

    Returns ``0.0`` for nodes with no readable text.
    """
    total_text = normalize_whitespace(node.text(separator=" "))
    total_text_len = len(total_text)
    if total_text_len == 0:
        return 0.0

    meaningful_paras = 0
    para_text_len = 0
    total_paragraphs = 0
    for paragraph in node.css("p"):
        total_paragraphs += 1
        para_text = normalize_whitespace(paragraph.text(separator=" "))
        if len(para_text) >= MIN_PARAGRAPH_LENGTH:
            meaningful_paras += 1
            para_text_len += len(para_text)

    link_text_len = sum(
        len(normalize_whitespace(anchor.text(separator=" "))) for anchor in node.css("a")
    )
    link_density = min(link_text_len / total_text_len, 1.0)

    # `css("*")` is subtree-bounded and includes the container itself, so it is a
    # stable proxy for the amount of markup under the candidate.
    element_count = max(len(node.css("*")), 1)
    text_to_tag_ratio = total_text_len / element_count
    para_density = meaningful_paras / element_count

    # Base score rewards concentrated paragraph prose (Readability-style).
    score = meaningful_paras + para_text_len / 100.0
    # Reward dense, low-markup text.
    score += para_density * 10.0
    score += text_to_tag_ratio * 0.1
    # Penalise link-heavy containers (nav, sidebar, comments, related links).
    score *= 1.0 - link_density
    return score


def first_node(parser: SelectolaxParser, selectors: list[str]) -> Any | None:
    for selector in selectors:
        node = parser.css_first(selector)
        if node is not None:
            return node
    return None


def has_ancestor_tag(node: Any, tags: set[str]) -> bool:
    parent = node.parent
    while parent is not None:
        if parent.tag in tags:
            return True
        parent = parent.parent
    return False


def block_text(blocks: list[list[Any]]) -> str:
    parts: list[str] = []
    for block in blocks:
        if len(block) == 1:
            continue
        value = block[1]
        if isinstance(value, list):
            parts.extend(str(item) for item in value)
        else:
            parts.append(str(value))
    return normalize_whitespace(" ".join(parts))


def dedupe_adjacent_blocks(blocks: list[list[Any]]) -> list[list[Any]]:
    deduped: list[list[Any]] = []
    for block in blocks:
        if deduped and deduped[-1] == block:
            continue
        deduped.append(block)
    return deduped
