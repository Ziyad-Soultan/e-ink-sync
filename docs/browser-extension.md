# Browser Extension

## Purpose

The browser extension is a future convenience layer for saving pages into the E-Ink Sync library.

The user has a Chrome extension environment available, but extension work should not precede the backend content API.

## MVP Extension Scope

First version:

- Save current URL to backend.
- Optional title capture.
- Optional selected text.
- Show success/error status.

Avoid first:

- Full article extraction in the browser.
- Complex account systems.
- Native messaging.
- Offline queue across many devices.
- AI summaries.

## Preferred Flow

```mermaid
sequenceDiagram
    participant User
    participant Extension
    participant Backend
    participant Parser

    User->>Extension: Click Save
    Extension->>Backend: POST /saved-pages
    Backend->>Parser: Fetch and sanitize
    Parser->>Backend: Semantic content
    Backend->>Extension: Saved
```

## API Endpoint

Future endpoint:

`POST /saved-pages`

Request:

```json
{
  "url": "https://example.com/article",
  "title": "Optional title",
  "selected_text": "Optional selected text"
}
```

Response:

```json
{
  "status": "queued",
  "post_id": "post_01HX..."
}
```

## Chrome Extension Notes

Chrome extensions use Manifest V3. A simple extension can use:

- `activeTab`
- `scripting` if page metadata extraction is needed
- `storage` for backend URL/token settings
- `host_permissions` for the backend URL

Native messaging is not needed for the MVP if the extension can call the backend HTTP API directly.

## Security

The extension should store:

- Backend URL.
- API token.

Protect by:

- Keeping permissions narrow.
- Avoiding broad host permissions unless needed.
- Never sending page content to third-party services.
- Avoiding embedded analytics.

