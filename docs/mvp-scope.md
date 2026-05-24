# MVP Scope

## MVP Promise

The MVP proves that E-Ink Sync can privately fetch longform web content, convert it into clean semantic text, sync it to an Android e-ink device, and provide a better page-based offline reading experience than generic mobile apps.

MVP sentence:

> Sync feeds and saved articles to an Android e-ink device and read them offline as static pages.

## MVP Must Include

Backend:

- Dockerized single-user backend.
- SQLite database.
- RSS/Atom feed subscription.
- Public Substack feed support via `/feed`.
- Article extraction and sanitization.
- Semantic content JSON.
- API token auth.
- Feed and post endpoints.
- Cursor-based sync endpoint.
- Read/unread/archive state.
- Basic parser and payload benchmarks.

Android:

- Native Android app.
- Backend URL/token configuration.
- Local database/cache.
- Feed/post list.
- Article sync.
- Offline article reading.
- Strict pagination.
- Next/previous tap zones.
- No reader animations.
- High-contrast reader theme.
- Reading progress persistence.

Docs:

- Setup instructions.
- API contract.
- Content model.
- Known limitations.

## MVP Should Not Include

- Multi-user accounts.
- Public SaaS onboarding.
- Billing.
- AI summaries.
- Social feeds.
- Recommendation algorithms.
- Kindle native support.
- Kobo native support.
- PDF support.
- DRM support.
- Full kiosk lockdown.
- Complex highlights/notes.
- Browser extension extraction.
- Hardware bundle.

## MVP Maybe Include If Cheap

- OPML import.
- Manual saved URL endpoint.
- Basic browser extension that posts URL only.
- Manual full-refresh button.
- Configurable font size.
- Configurable margins.

These are optional and must not delay the core reading loop.

## MVP Acceptance Test

A successful MVP demo:

1. Start backend in Docker.
2. Add several RSS feeds and Substack public feeds.
3. Sync content.
4. Open Android app on an e-ink device.
5. Download latest posts.
6. Turn off network.
7. Open a long article offline.
8. Turn pages with no animation or scrolling.
9. Mark article read.
10. Restore network and sync state back.

## First Physical Device Goal

Pick one Android e-ink device for first validation. Do not attempt broad hardware support before one device is good.

Preferred first target:

- A Boox device with reasonably recent Android and sideloading or Play Store access.

Reason:

- Boox has a large user base and better-known Android e-ink behavior than many white-label devices.

