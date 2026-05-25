from html.parser import HTMLParser
from re import sub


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
    return sub(r"\s+", " ", value).strip()


def blocks_from_text(value: str) -> list[list[str]]:
    text = normalize_whitespace(value)
    if not text:
        return []
    return [["p", text]]

