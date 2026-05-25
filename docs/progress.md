# Progress And Spec Drift

This is the living project ledger. Use it to keep future agents aligned on what is implemented, what is still planned, and where implementation has intentionally diverged from the spec docs.

## Current Phase

Phase 1A: Backend core.

## Implemented

- Project documentation set.
- Root `AGENTS.md` and `CLAUDE.md` agent instruction files.
- Private GitHub repository.
- Local `.env` plus tracked `.env.example`.
- `.gitignore` and `.gitattributes`.
- Docker Compose backend service definition.
- FastAPI backend scaffold.
- SQLite schema initialization with WAL mode.
- Health endpoint.
- API token auth dependency.
- Feed registration endpoint.
- Feed listing endpoint.
- Python backend tests.
- Placeholder Jest test-suite directory at `tests/jest`.
- RSS/Atom feed sync ingestion.
- Latest posts endpoint backed by SQLite.
- Sync status endpoint backed by SQLite.

## In Progress

- Full article fetching and sanitization beyond feed summaries.

## Next Planned

- Full article fetching.
- HTML sanitization into semantic content blocks.
- Parser benchmarks.
- Payload-size tests.
- Cursor-based sync changes endpoint.

## Spec Drift Log

Use this section whenever implementation differs from existing docs or when docs need follow-up.

| Date | Area | Change From Spec | Reason | Follow-Up |
| --- | --- | --- | --- | --- |
| 2026-05-24 | Testing | Added a future Jest suite placeholder before JS/TS code exists. | User wants Jest to become the eventual CI/CD contract/integration suite. | Activate when backend contract tests or browser extension work begins. |
| 2026-05-24 | Posts DB | Used `source_updated_at` for source-provided post update time and kept `updated_at` for local row update time. | Avoided duplicate column names while preserving both concepts. | Ensure API maps this cleanly for clients. |
| 2026-05-24 | Sync | Feed ingestion stores RSS/Atom summaries as temporary semantic content blocks. | This lets the sync path produce offline-readable placeholders before full article fetching is implemented. | Replace or enrich with full article extraction and sanitization. |

## Agent Notes

When adding an entry:

- Be specific.
- Link to the doc or code area if useful.
- If behavior changed from the docs, either update the docs immediately or add a follow-up here.
