# E-Ink Sync Ground Truth

Last updated: 2026-05-24

This document is the canonical source of truth for agents working on E-Ink Sync. If another document conflicts with this one, this one wins until explicitly updated.

## Product Vision

E-Ink Sync is a private, distraction-free reading ecosystem for serious readers who want feeds, newsletters, saved articles, and books on e-ink without algorithmic feeds, ads, social pressure, or fragile SaaS lock-in.

The product should feel like a quiet personal library, not a content engagement platform.

Core positioning:

> Read the open web and your own books like a calm e-reader library.

Primary audience:

- Android e-ink users.
- RSS and longform readers.
- Self-hosters and privacy-conscious readers.
- Researchers, writers, academics, and developers.
- People leaving read-it-later services or wanting an offline-first alternative.

Non-goals:

- Do not build a social network.
- Do not build a public multi-user SaaS first.
- Do not build a bookstore.
- Do not support Kindle/Kobo native platforms in early phases.
- Do not render arbitrary webpage CSS/JS on device.
- Do not chase animation-heavy mobile UX conventions.

## Target Architecture

The system has two primary components:

- Backend sync engine: a lightweight single-user service running in Docker, likely on Proxmox, reachable over a private network such as Tailscale.
- Android e-ink client: a native Android app optimized for page-based reading, high contrast, offline cache, and low-memory devices.

Future components:

- Browser extension for saving pages.
- Hosted sync option for paid convenience.
- EPUB and OPDS/Calibre integration.
- Kiosk/launcher mode for dedicated devices.
- Linux/Qt/Kobo support only after the Android path is validated.

## Business Intent

This is not being built as a venture-backed startup. The preferred model is sustainable indie cash flow:

- Open-source core for trust and community adoption.
- Paid convenience and polish for recurring or one-time revenue.
- Optional hosted sync for users who do not want to self-host.
- Optional pro Android app, device profiles, and advanced reading features.
- Possible future reading appliance bundle if the software becomes mature.

Realistic validation target:

- First goal: 100 paying users.
- Healthy side income goal: USD 500 to USD 2,000 per month.
- Serious indie goal: USD 5,000 to USD 10,000 per month.
- Retirement-level outcome is possible only if the product becomes the default niche solution or expands into hardware/hosted services, but should not be assumed.

## Product Principles

1. E-ink first, not mobile first.
2. Offline first, not network first.
3. Private by default.
4. Single-user first.
5. Semantic content over visual fidelity.
6. No raw web runtime on the reading device.
7. Simple operations over clever infrastructure.
8. Durable local data over opaque cloud dependency.
9. Books are part of the long-term reading library, but EPUB first and PDF later.
10. Kiosk mode is a later hardening layer, not the first reader milestone.

## Scope Order

Phase 1: Backend sync engine and content model.

- RSS/Atom ingestion.
- Public Substack RSS ingestion.
- Sanitized semantic article model.
- SQLite persistence.
- JSON API.
- Docker deployment.
- API token authentication.
- Benchmarks for parser speed and payload size.

See [docs/mvp-scope.md](docs/mvp-scope.md) for the first shippable scope and [docs/api-contract.md](docs/api-contract.md) for the V1 backend/client contract.

Phase 2A: Android reader app.

- Native Android app.
- Local cache.
- Article list.
- Strict pagination.
- Static page turns.
- Offline reading.

Phase 2B: E-ink optimization.

- Hard no-animation enforcement.
- High contrast visual system.
- Page-boundary caching.
- Refresh controller abstraction.
- Vendor-specific e-ink tuning where available.

Phase 2C: Dedicated-device mode.

- Launcher behavior.
- Android lock task mode investigation.
- Device owner provisioning.
- White-label/kiosk deployment strategy.

Phase 3: Books and library expansion.

- EPUB import.
- OPDS catalog support.
- Calibre or Calibre-Web integration.
- Reading progress and highlights.
- PDF only after EPUB reading is stable.

Phase 4: Deferred platform expansion.

- Kobo/Linux/Qt experiments.
- Other dedicated readers.
- Cross-platform clients only after Android proves product-market fit.

## Hard Android E-Ink Rules

These are non-negotiable:

- No animations.
- No fades.
- No smooth scrolling in the reader.
- No loading spinners in reading surfaces.
- No subtle shadows or low-contrast UI.
- No WebView-based article reading.
- No raw CSS/JS rendering from the web.
- Use discrete pages with next/previous tap zones.
- Use pure black, pure white, and simple grayscale only.
- Cache pagination before page turns.
- Trigger or request a full-page refresh every configurable 5 to 10 page turns.

The device may not expose a universal hardware refresh API. Implement refresh as an abstraction with generic fallback and optional vendor implementations.

## Backend Ground Rules

- Single-user only.
- SQLite first.
- Docker first.
- Private network first.
- Keep container image small and operationally boring.
- Use token auth even on Tailscale.
- Store content as semantic text blocks, not raw HTML.
- Strip scripts, styles, tracking, embeds, layout CSS, and unsafe tags.
- Persist normalized article bodies for offline use.
- Do not implement multi-tenant auth, billing, teams, public OAuth loops, or shared accounts in the core backend.

Substack:

- Public Substack feeds use `https://publication.substack.com/feed`.
- Premium Substack handling is optional and sensitive.
- Authenticated cookies may be supported only as a private, user-supplied feature.
- Cookies must be encrypted or otherwise protected at rest.
- Do not make premium Substack support a blocker for the core product.

## Content Model

The project succeeds or fails on the content model.

The backend should emit compact semantic JSON optimized for page layout. The client should not parse raw HTML.

Canonical article body shape:

```json
{
  "schema_version": 1,
  "id": "post_01HX...",
  "source_id": "feed_01HX...",
  "title": "Example Article",
  "author": "Author Name",
  "canonical_url": "https://example.com/article",
  "published_at": "2026-05-24T12:00:00Z",
  "updated_at": "2026-05-24T12:00:00Z",
  "word_count": 2034,
  "reading_time_minutes": 10,
  "blocks": [
    ["h1", "Example Article"],
    ["p", "First paragraph..."],
    ["blockquote", "Quoted text..."],
    ["ul", ["Item one", "Item two"]]
  ]
}
```

Allowed block types for early versions:

- `h1`
- `h2`
- `h3`
- `p`
- `blockquote`
- `ul`
- `ol`
- `hr`
- `pre`

Images are out of the early critical path. Strip by default or represent them as optional placeholders with alt text and dimensions. Do not block MVP on image handling.

## API Shape

The initial API should include:

- `GET /health`
- `GET /feeds`
- `POST /feeds`
- `DELETE /feeds/{feed_id}`
- `GET /posts/latest`
- `GET /posts/{post_id}`
- `POST /posts/{post_id}/state`
- `POST /sync`
- `GET /sync/status`
- `GET /sync/changes?since={cursor}`
- `POST /auth/substack`
- `DELETE /auth/substack/{auth_id}`

All mutating endpoints require an API token. The API should be boring JSON over HTTP.

## Validation KPIs

Backend:

- Sanitization under 200 ms for typical article payloads.
- 2,000-word article JSON under 25 KB excluding images.
- Docker image target under 150 MB.
- Sync operation should be idempotent.
- Database must survive abrupt process restarts.

Android:

- Programmatic page turn under 16 ms after pagination is cached.
- Long reading session memory target under 60 MB.
- Offline library opens without network.
- Sync check completes within 3 seconds after network availability in normal LAN/tailnet conditions.
- Zero reader animations.

## Recommended Technical Defaults

Backend default:

- Python for Phase 1 due to parsing ecosystem.
- FastAPI or Litestar for API.
- SQLite with WAL mode.
- `httpx` for HTTP.
- `feedparser` for RSS/Atom.
- `selectolax`, `lxml`, or BeautifulSoup for parsing/sanitization.
- Docker multi-stage or slim production image.

Android default:

- Kotlin.
- Native Android Views or carefully controlled minimal Compose.
- Prefer custom `ReaderView`/Canvas or text layout engine for reading surface.
- Room or direct SQLite for local cache.
- WorkManager for background sync.
- Avoid WebView for article reading.
- Avoid Flutter/React Native for the core e-ink reader.

Books default:

- EPUB first.
- OPDS support for catalogs.
- Calibre/Calibre-Web compatibility.
- Avoid DRM and bookstore features.
- Defer PDF until the core reflowable reading engine is proven.

## Open Questions

These are known decisions that should be resolved deliberately:

- Backend language: Python now, or Go for long-term small images?
- Android UI layer: traditional Views, Compose with strict rules, or hybrid?
- Article ID format: ULID, UUIDv7, or integer IDs?
- Cookie encryption method and key management.
- Hosted sync business model and data retention policy.
- Browser extension scope: save URL only, save full extracted article, or communicate with local backend?
- EPUB engine: custom extraction to semantic blocks, Readium integration, or reuse existing libraries?
- Device targets for first physical validation.

## Agent Rule

When an agent starts work, it must read this file and [docs/agent.md](docs/agent.md) before making implementation decisions. Codex-style agents should also find [AGENTS.md](AGENTS.md), and Claude Code should load [CLAUDE.md](CLAUDE.md), which imports the shared agent entrypoint.
