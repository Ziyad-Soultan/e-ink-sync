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
)


def extract_semantic_blocks(html: str | bytes) -> list[list[Any]]:
    parser = SelectolaxParser(html)

    for node in parser.css(", ".join(BOILERPLATE_SELECTORS)):
        node.decompose()

    root = first_node(parser, ["article", "main", '[role="main"]', "body"])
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

    return dedupe_adjacent_blocks(blocks)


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
