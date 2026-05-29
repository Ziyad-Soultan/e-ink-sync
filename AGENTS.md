# AGENTS.md

This is the cross-agent entrypoint for E-Ink Sync. Treat it as the agent README.

## Required First Reads

Before meaningful work, read:

- [GROUND_TRUTH.md](GROUND_TRUTH.md)
- [docs/agent.md](docs/agent.md)
- [docs/mvp-scope.md](docs/mvp-scope.md)
- [docs/progress.md](docs/progress.md)
- The spec for the area being changed.

## North Star

Build a calm, private reading system for the open web and the user's own books, optimized for Android e-ink devices.

## Hard Rules

- E-ink first.
- Offline first.
- Single-user first.
- Backend before Android unless the user explicitly redirects.
- Semantic content JSON instead of raw client-side web rendering.
- Native Android for the client.
- EPUB before PDF.
- Kiosk mode after the normal Android reader works.

## Do Not Do

- Do not add multi-user accounts.
- Do not add billing/public SaaS scaffolding before the core works.
- Do not make Substack premium/auth support mandatory for MVP.
- Do not use WebView as the article reader.
- Do not add React Native, Flutter, or cross-platform UI frameworks to the core reader.
- Do not add reader animations, fades, smooth scrolling, shimmers, or page curls.
- Do not attempt Kindle/Kobo native support before Android validation.

## Current Phase Bias

Prefer Phase 2A work:

- Native Android reader scaffold.
- Backend URL/token configuration.
- Local cache.
- Feed/post list.
- Article sync.
- Offline static paginated reader.
- Reader no-animation enforcement.

## Validation

Before calling work complete, report what was tested, what was not tested, and any known risks. Update docs when project behavior or architecture changes.
