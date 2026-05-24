# Architecture

## System Overview

E-Ink Sync is built around a private sync backend and an offline-first Android e-ink client.

```mermaid
flowchart LR
    Sources["RSS, Atom, Substack, saved URLs, EPUB"] --> Backend["Backend Sync Engine"]
    Backend --> DB["SQLite Library"]
    Backend --> API["Private JSON API"]
    API --> Android["Android E-Ink Client"]
    Android --> LocalDB["On-device Cache"]
    Android --> Reader["Paginated Reader"]
    Browser["Browser Extension"] --> API
```

## Backend Responsibilities

- Fetch feeds and saved URLs.
- Normalize source metadata.
- Extract readable content.
- Sanitize HTML into semantic blocks.
- Persist feeds, posts, content, auth material, and sync state.
- Expose a private JSON API.
- Track read/unread/archive/progress state.
- Package content efficiently for offline clients.

## Android Responsibilities

- Maintain a local offline cache.
- Sync changes with the backend when reachable.
- Render post lists without animation-heavy UI.
- Render article and book content as static pages.
- Cache pagination boundaries.
- Track reading state locally and sync back.
- Request full-screen refreshes through a refresh abstraction.

## Network Model

Default deployment assumes:

- Backend runs in a private environment such as Proxmox.
- Android device reaches backend over Tailscale, LAN, or another private network.
- API still requires an API token.
- Public exposure is not required for MVP.

Tailscale Serve can expose services within the tailnet. Tailscale Funnel exposes services to the broader internet and should not be used for the default private product.

## Data Flow

1. Scheduler triggers feed sync.
2. Backend fetches feed metadata.
3. Backend identifies new or changed posts.
4. Backend fetches article pages when needed.
5. Backend sanitizes content to semantic blocks.
6. Backend stores metadata and content in SQLite.
7. Android client asks for changes since its last cursor.
8. Android stores metadata and content locally.
9. Reader computes and caches pagination.
10. User state changes sync back to backend.

## Key Boundaries

Client-facing content boundary:

- Backend emits semantic JSON.
- Client never receives raw web runtime as the reading source.

Backend storage boundary:

- Raw fetch artifacts may be stored only for debugging if explicitly enabled.
- The durable reading format is sanitized content JSON.

Authentication boundary:

- API token protects backend endpoints.
- Tailscale or LAN privacy is defense in depth, not the only auth layer.

## Future Extensions

- Browser extension save endpoint.
- Hosted sync deployment.
- EPUB import and OPDS catalog ingestion.
- Calibre integration.
- Device-owner kiosk provisioning.
- Vendor-specific refresh APIs.

