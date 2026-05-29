# Roadmap

## Phase 0: Documentation And Decisions

Status: usable, ongoing maintenance.

Deliverables:

- Ground truth docs.
- Architecture docs.
- API and content model draft.
- Roadmap.
- Research notes.

Exit criteria:

- Future agents can understand what to build without re-litigating the product direction.

## Phase 1A: Backend Core

Status: implemented for MVP baseline; still needs hardening.

Deliverables:

- Project scaffold.
- SQLite schema.
- Backend unit tests for database initialization.
- Feed registration.
- RSS/Atom fetch.
- Public Substack `/feed` support.
- Sanitization pipeline.
- Post metadata and content persistence.
- Health endpoint.
- Dockerfile.

Exit criteria:

- Backend can ingest at least 5 feeds.
- Backend stores sanitized content blocks.
- Parser timing and payload size are logged or testable.

## Phase 1B: API And Sync Contract

Status: implemented for MVP baseline; still needs client validation.

Deliverables:

- Feed endpoints.
- Post endpoints.
- Read-state endpoint.
- Sync trigger endpoint.
- Sync status endpoint.
- Cursor-based changes endpoint.
- API token auth.
- OpenAPI docs.

Exit criteria:

- A script can simulate client sync.
- Repeated sync does not duplicate posts.
- Client can fetch metadata separately from full content.

## Phase 1C: Authenticated Source Prototype

Deliverables:

- Auth profile table.
- Cookie storage design.
- Optional encrypted cookie payload.
- Private Substack authenticated fetch prototype.

Exit criteria:

- Public feed support remains unaffected.
- Auth failure does not break sync.
- Cookie material is never logged.

## Phase 2A: Android Reader MVP

Status: started.

Deliverables:

- Native Android project.
- Backend configuration screen.
- Local database.
- Feed/post list.
- Article download.
- Offline article open.
- Static paginated reader.

Exit criteria:

- Read an article offline.
- Page turns use no animations.
- Reading state persists.

## Phase 2B: E-Ink Optimization

Deliverables:

- High-contrast theme.
- Tap zones.
- Cached pagination.
- Refresh controller abstraction.
- Configurable full refresh interval.
- Device profile settings.

Exit criteria:

- Page turn code path is under target after pagination cache.
- Long session memory is measured.
- User can manually force refresh.

## Phase 2C: Kiosk/Launcher Mode

Deliverables:

- Launcher manifest mode.
- Lock task mode research implementation.
- Device owner setup notes.
- Escape/recovery procedure.

Exit criteria:

- Test device can boot into reader-oriented launcher mode.
- There is a documented safe way to exit or recover.

## Phase 3A: EPUB Support

Deliverables:

- EPUB import.
- Metadata extraction.
- Spine/chapter parsing.
- XHTML-to-block conversion.
- Chapter pagination.

Exit criteria:

- A DRM-free EPUB can be imported and read offline with the same reader engine.

## Phase 3B: Library Integrations

Deliverables:

- OPDS catalog support.
- Calibre/Calibre-Web guidance.
- Book sync/import flow.

Exit criteria:

- User can browse/import from a personal catalog.

## Phase 4: Platform Expansion

Deferred until Android is validated.

Possible work:

- Kobo/Linux/Qt.
- Desktop companion.
- Other e-ink vendor integrations.
