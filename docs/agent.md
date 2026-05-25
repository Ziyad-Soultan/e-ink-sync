# Agent Protocol

This file is the durable operating guide for AI agents working on E-Ink Sync. Keep it concise, specific, and operational. Put deep product details in the linked docs instead of bloating this file.

## Load Order

Before meaningful work, read:

- [../GROUND_TRUTH.md](../GROUND_TRUTH.md)
- [mvp-scope.md](mvp-scope.md)
- [progress.md](progress.md)
- [roadmap.md](roadmap.md)
- The spec for the area being changed.

Root-level files:

- [../AGENTS.md](../AGENTS.md) is the cross-agent entrypoint.
- [../CLAUDE.md](../CLAUDE.md) imports `AGENTS.md` for Claude Code compatibility.

## Project North Star

Build a calm, private reading system for the open web and the user's own books, optimized for Android e-ink devices.

Preserve these priorities:

1. E-ink first.
2. Offline first.
3. Single-user first.
4. Semantic content over visual fidelity.
5. Simple operations over clever infrastructure.
6. Sustainable indie product, not venture-scale bloat.

## Default Work Order

1. Read the relevant docs.
2. Inspect the existing files before deciding.
3. Make the smallest coherent change that advances the current phase.
4. Validate with tests, benchmarks, or a documented manual check.
5. Update docs when behavior, architecture, or scope changes.
6. Record architecture-level decisions in [decisions.md](decisions.md).

## Current Phase Bias

Until the codebase proves otherwise, bias toward Phase 1:

- Backend sync engine.
- SQLite schema.
- RSS/Atom and public Substack feed ingestion.
- Sanitized semantic content model.
- JSON API contract.
- Parser and payload benchmarks.

Do not jump to Android, kiosk, browser extension, EPUB, or hosted SaaS unless the user explicitly asks.

## Non-Negotiables

Do not:

- Add multi-user accounts.
- Add public SaaS onboarding.
- Add billing before the core works.
- Add OAuth loops for public users.
- Make Substack premium/auth support mandatory for MVP.
- Render article content with raw WebView HTML/CSS/JS.
- Add React Native, Flutter, or cross-platform client frameworks to the core reader.
- Add smooth scrolling, fades, page curls, shimmers, spinners, or animations to reader surfaces.
- Attempt Kindle, Kobo, or Linux/Qt support before Android validation.
- Add AI features before the reading loop is excellent.
- Treat PDF as early scope.

## Backend Rules

- Keep the backend single-user.
- Use SQLite first.
- Use Docker first.
- Require API token auth even on private networks.
- Keep feed sync idempotent.
- Store sanitized semantic content as the client-facing reading format.
- Keep metadata separate from full content.
- Never log API tokens, cookies, private article bodies, or book contents.

Canonical docs:

- [backend-spec.md](backend-spec.md)
- [api-contract.md](api-contract.md)
- [content-model.md](content-model.md)
- [security-privacy.md](security-privacy.md)
- [testing-strategy.md](testing-strategy.md)

## Android Rules

- Native Android first.
- Kotlin preferred.
- Offline cache required.
- Reader must be strict pagination, not continuous scroll.
- Cache pagination before page turns.
- No reader animations.
- Use a refresh-controller abstraction because e-ink hardware refresh APIs vary by vendor.

Canonical docs:

- [android-client-spec.md](android-client-spec.md)
- [kpis-validation.md](kpis-validation.md)

## Books Rules

- EPUB before PDF.
- OPDS and Calibre integration are preferred over building a bookstore.
- No DRM support in early scope.
- Use the same semantic block/pagination engine where practical.

Canonical doc:

- [books-and-library.md](books-and-library.md)

## Research Rule

Use current official sources when facts may have changed, especially for:

- Android APIs.
- Chrome extension Manifest V3.
- Tailscale features.
- Substack behavior.
- E-ink vendor APIs.
- OpenAI/Claude/Codex agent conventions.

Add useful sources to [research-sources.md](research-sources.md).

## Documentation Rule

When a future agent needs to know it, document it.

Use:

- [decisions.md](decisions.md) for architectural decisions.
- [progress.md](progress.md) for implementation progress and spec drift.
- [roadmap.md](roadmap.md) for phase changes.
- [api-contract.md](api-contract.md) for backend/client contract changes.
- [content-model.md](content-model.md) for article/book JSON changes.
- [kpis-validation.md](kpis-validation.md) for validation requirements.

## Validation Rule

Before declaring a module complete, report:

- What was tested.
- What was not tested.
- Relevant commands.
- Relevant benchmark numbers.
- Known risks.

## Product Tone

The product should feel calm, reliable, private, and non-extractive.

Avoid:

- Growth-hacky UX.
- Engagement loops.
- Algorithmic feeds.
- Social mechanics.
- Notification spam.
- Analytics creep.

## Keeping This File Healthy

This file should remain an agent entrypoint, not a full project encyclopedia.

Update it when:

- Agents repeatedly make the same mistake.
- A new project-wide rule emerges.
- A phase changes.
- Tool-specific agent conventions change.

Move details elsewhere when:

- A section grows into a procedure.
- Rules apply only to one subsystem.
- Content duplicates another spec.
