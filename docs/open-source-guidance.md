# Open-Source Guidance

## Purpose

There is plenty of existing open-source software to learn from. The goal is to borrow proven ideas without cloning product scope or inheriting unnecessary complexity.

## Projects To Study

### KOReader

Why:

- Mature e-ink reader.
- Supports many document formats.
- Strong OPDS and Calibre workflows.
- Useful reference for reader settings, pagination expectations, and e-ink device realities.

Use for:

- Reading UX ideas.
- OPDS/Calibre workflows.
- Device-specific lessons.

Do not copy:

- Multi-platform complexity into MVP.

### Miniflux

Why:

- Minimalist self-hosted feed reader.
- Clean API.
- Opinionated scope.

Use for:

- Feed sync concepts.
- API simplicity.
- Token auth model.

### FreshRSS

Why:

- Popular self-hosted RSS aggregator.
- Client API compatibility.

Use for:

- Feed management lessons.
- Interop expectations.
- OPML import/export ideas.

### Wallabag

Why:

- Self-hosted read-it-later app.
- Focuses on saved webpage extraction.

Use for:

- Article extraction concepts.
- Browser extension workflows.
- Read-it-later UX.

### Calibre And Calibre-Web

Why:

- Mature ebook library management.
- OPDS and personal library workflows.

Use for:

- Book metadata.
- OPDS catalog behavior.
- Import/sync strategy.

## Borrowing Strategy

Borrow:

- Concepts.
- File format support ideas.
- API lessons.
- UX patterns that work on e-ink.
- Test fixtures and edge cases if licenses permit.

Avoid:

- Pulling in huge dependencies prematurely.
- Recreating every feature.
- Multi-platform architecture before Android proof.
- PDF complexity early.

## Licensing Note

Before copying code, check license compatibility. Prefer learning from behavior and writing clean-room implementations unless a dependency is intentionally adopted.

