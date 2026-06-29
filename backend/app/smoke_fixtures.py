from __future__ import annotations

from typing import Any

import httpx

from app.config import Settings, get_settings
from app.saved_pages import SavedPageCreate, save_page

LONG_EMULATOR_ARTICLE_URL = "https://eink-sync.local/smoke/long-emulator-pagination"
LONG_EMULATOR_ARTICLE_TITLE = "Long Emulator Pagination Smoke"
LONG_EMULATOR_ARTICLE_ANCHOR = "MEASURED-PAGINATION-SMOKE-ANCHOR"


def long_emulator_article_html() -> bytes:
    paragraphs = []
    for index in range(1, 19):
        paragraphs.append(
            " ".join(
                [
                    f"Section {index} keeps this emulator article intentionally long and deterministic.",
                    "It exists so Android smoke tests can create several measured StaticLayout reader pages.",
                    "The prose is boring on purpose because the test needs predictable length, not literature.",
                    "Each paragraph repeats enough real words to cross page boundaries on tablet and e-ink layouts.",
                    "Progress persistence can then be verified through SQLite page_positions and pending_post_states.",
                    LONG_EMULATOR_ARTICLE_ANCHOR if index == 9 else "Measured pagination remains the behavior under test.",
                ]
            )
        )
    body = "\n".join(f"<p>{paragraph}</p>" for paragraph in paragraphs)
    return f"""<!doctype html>
<html>
  <body>
    <article>
      <h1>{LONG_EMULATOR_ARTICLE_TITLE}</h1>
      {body}
    </article>
  </body>
</html>
""".encode("utf-8")


def seed_long_emulator_article(settings: Settings | None = None) -> dict[str, Any]:
    settings = settings or get_settings()

    def fetcher(url: str, _: dict[str, str], __: float) -> httpx.Response:
        if url != LONG_EMULATOR_ARTICLE_URL:
            return httpx.Response(status_code=404)
        return httpx.Response(status_code=200, content=long_emulator_article_html())

    return save_page(
        SavedPageCreate(url=LONG_EMULATOR_ARTICLE_URL, title=LONG_EMULATOR_ARTICLE_TITLE),
        settings=settings,
        fetcher=fetcher,
    )
