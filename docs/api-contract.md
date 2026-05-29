# API Contract V1

This is the intended backend/client contract for the first implementation. The backend may expose OpenAPI docs, but this file is the human-readable source of truth.

## General Rules

Base format:

- JSON request and response bodies.
- UTF-8.
- ISO 8601 timestamps in UTC.
- Stable IDs as strings.
- Cursor-based sync.

Authentication:

```http
Authorization: Bearer <api_token>
```

All endpoints except `GET /health` require auth unless explicitly documented otherwise.

## Error Shape

All errors should use:

```json
{
  "error": {
    "code": "feed_fetch_failed",
    "message": "Human readable message",
    "details": {}
  }
}
```

Use stable machine-readable codes.

## Health

### GET /health

Response:

```json
{
  "status": "ok",
  "version": "0.1.0",
  "database": "ok"
}
```

## Feeds

### GET /feeds

Response:

```json
{
  "feeds": [
    {
      "id": "feed_01HX...",
      "url": "https://example.com/feed.xml",
      "site_url": "https://example.com",
      "title": "Example",
      "feed_type": "rss",
      "last_success_at": "2026-05-24T12:00:00Z",
      "last_error_at": null,
      "last_error_message": null,
      "consecutive_failure_count": 0,
      "created_at": "2026-05-24T12:00:00Z",
      "updated_at": "2026-05-24T12:00:00Z",
      "unread_count": 12
    }
  ]
}
```

### POST /feeds

Request:

```json
{
  "url": "https://example.com/feed.xml",
  "title": "Optional display title"
}
```

Response:

```json
{
  "feed": {
    "id": "feed_01HX...",
    "url": "https://example.com/feed.xml",
    "site_url": null,
    "title": "Example",
    "description": null,
    "feed_type": "rss",
    "last_success_at": null,
    "last_error_at": null,
    "last_error_message": null,
    "consecutive_failure_count": 0,
    "deleted_at": null,
    "created_at": "2026-05-24T12:00:00Z",
    "updated_at": "2026-05-24T12:00:00Z",
    "unread_count": 0
  }
}
```

Errors:

- `422 invalid_feed_url`
- `409 duplicate_feed`

### POST /feeds/import-opml

Imports feed subscriptions from an OPML document. The current endpoint accepts OPML
as a JSON string instead of multipart upload to avoid extra backend dependencies.

Request:

```json
{
  "opml": "<?xml version=\"1.0\"?><opml version=\"2.0\">...</opml>"
}
```

Response:

```json
{
  "import_result": {
    "created_count": 1,
    "skipped_count": 1,
    "invalid_count": 1,
    "created": [
      {
        "id": "feed_01HX...",
        "url": "https://example.com/feed.xml",
        "site_url": null,
        "title": "Example Feed",
        "description": null,
        "feed_type": "rss",
        "last_success_at": null,
        "last_error_at": null,
        "last_error_message": null,
        "consecutive_failure_count": 0,
        "deleted_at": null,
        "created_at": "2026-05-29T12:00:00Z",
        "updated_at": "2026-05-29T12:00:00Z",
        "unread_count": 0
      }
    ],
    "skipped": [
      {
        "url": "https://example.com/already-added.xml",
        "reason": "duplicate_feed",
        "feed_id": "feed_01HX..."
      }
    ],
    "invalid": [
      {
        "url": "not-a-url",
        "reason": "invalid_feed_url"
      }
    ]
  }
}
```

Implementation notes:

- Only OPML `outline` nodes with `xmlUrl` are imported.
- Nested folders are supported.
- `title` is preferred for display title; `text` is used as fallback.
- Duplicate URLs already in the database are skipped.
- Duplicate URLs within the same import are skipped.

Errors:

- `422 invalid_opml`

### DELETE /feeds/{feed_id}

Response:

```json
{
  "status": "deleted",
  "feed_id": "feed_01HX...",
  "deleted_at": "2026-05-24T12:00:00Z"
}
```

Feeds are soft-deleted. Deleted feeds are hidden from normal feed/post responses and returned through `/sync/changes` tombstones.
Deleting a feed also emits post tombstones for posts that belonged to that feed so offline clients can purge cached article records explicitly.

Errors:

- `404 feed_not_found`

## Posts

### GET /posts/latest

Query parameters:

- `limit`: default 50, max 200.
- `cursor`: optional pagination cursor.
- `state`: optional filter such as `unread`, `read`, `archived`, `all`.

Response:

```json
{
  "posts": [
    {
      "id": "post_01HX...",
      "feed_id": "feed_01HX...",
      "feed_title": "Example Feed",
      "title": "Example Article",
      "author": "Author Name",
      "summary": "Short sanitized summary...",
      "canonical_url": "https://example.com/article",
      "published_at": "2026-05-24T12:00:00Z",
      "updated_at": "2026-05-24T12:00:00Z",
      "word_count": 2034,
      "reading_time_minutes": 10,
      "created_at": "2026-05-24T12:00:00Z",
      "state": {
        "is_read": false,
        "is_archived": false,
        "is_favorite": false,
        "progress_percent": 0,
        "position_ref": null
      }
    }
  ],
  "next_cursor": "cursor_..."
}
```

### GET /posts/{post_id}

Response:

```json
{
  "post": {
    "schema_version": 1,
    "id": "post_01HX...",
    "source_id": "feed_01HX...",
    "source_title": "Example Feed",
    "title": "Example Article",
    "subtitle": null,
    "author": "Author Name",
    "canonical_url": "https://example.com/article",
    "published_at": "2026-05-24T12:00:00Z",
    "updated_at": "2026-05-24T12:00:00Z",
    "word_count": 2034,
    "reading_time_minutes": 10,
    "content_hash": "sha256:...",
    "blocks": [
      ["h1", "Example Article"],
      ["p", "First paragraph..."]
    ],
    "state": {
      "is_read": false,
      "is_archived": false,
      "is_favorite": false,
      "progress_percent": 0,
      "position_ref": null
    }
  }
}
```

### POST /posts/{post_id}/state

Request:

```json
{
  "is_read": true,
  "is_archived": false,
  "is_favorite": false,
  "progress_percent": 82,
  "position_ref": "page:17"
}
```

Response:

```json
{
  "state": {
    "post_id": "post_01HX...",
    "is_read": true,
    "is_archived": false,
    "is_favorite": false,
    "progress_percent": 82,
      "position_ref": "page:17",
      "last_read_at": "2026-05-24T12:00:00Z",
      "updated_at": "2026-05-24T12:00:00Z"
  }
}
```

Request fields are partial. Omitted fields preserve their current values.

Errors:

- `404 post_not_found`
- `422 validation_error`

## Sync

### POST /sync

Starts a sync run.

Request:

```json
{
  "feed_ids": ["feed_01HX..."],
  "force": false
}
```

`feed_ids` may be omitted to sync all feeds.

Response:

```json
{
  "sync_run": {
    "id": "sync_01HX...",
    "status": "success",
    "started_at": "2026-05-24T12:00:00Z",
    "finished_at": "2026-05-24T12:00:05Z",
    "feeds_checked": 5,
    "posts_added": 12,
    "posts_updated": 3,
    "errors": []
  }
}
```

Initial implementation runs sync synchronously. Future background scheduling may return `running`.

Current implementation note:

- Feed sync fetches linked article pages and stores sanitized semantic content blocks.
- If article fetch or extraction fails, sync falls back to sanitized RSS/Atom summaries.

### GET /sync/status

Response:

```json
{
  "sync_run": {
    "id": "sync_01HX...",
    "status": "success",
    "started_at": "2026-05-24T12:00:00Z",
    "finished_at": "2026-05-24T12:00:05Z",
    "feeds_checked": 5,
    "posts_added": 12,
    "posts_updated": 3,
    "errors": []
  }
}
```

### GET /sync/changes

Query parameters:

- `since`: opaque cursor returned by a previous `/sync/changes` response; omit for initial sync.
- `limit`: optional.

Response:

```json
{
  "cursor": "syncv1:opaque_cursor_token",
  "feeds": [
    {
      "id": "feed_01HX...",
      "url": "https://example.com/feed.xml",
      "site_url": "https://example.com",
      "title": "Example",
      "description": null,
      "feed_type": "rss",
      "last_success_at": "2026-05-24T12:00:00Z",
      "last_error_at": null,
      "last_error_message": null,
      "consecutive_failure_count": 0,
      "created_at": "2026-05-24T12:00:00Z",
      "updated_at": "2026-05-24T12:00:00Z",
      "unread_count": 12
    }
  ],
  "posts": [
    {
      "id": "post_01HX...",
      "feed_id": "feed_01HX...",
      "feed_title": "Example",
      "title": "Example Article",
      "author": "Author Name",
      "summary": "Short sanitized summary...",
      "canonical_url": "https://example.com/article",
      "published_at": "2026-05-24T12:00:00Z",
      "updated_at": "2026-05-24T12:00:00Z",
      "word_count": 2034,
      "reading_time_minutes": 10,
      "created_at": "2026-05-24T12:00:00Z",
      "state": {
        "is_read": false,
        "is_archived": false,
        "is_favorite": false,
        "progress_percent": 0,
        "position_ref": null
      }
    }
  ],
  "states": [
    {
      "post_id": "post_01HX...",
      "is_read": false,
      "is_archived": false,
      "is_favorite": false,
      "progress_percent": 0,
      "position_ref": null,
      "last_read_at": null,
      "updated_at": "2026-05-24T12:00:00Z"
    }
  ],
  "deleted": [
    {
      "entity_type": "feed",
      "entity_id": "feed_01HX...",
      "deleted_at": "2026-05-24T12:00:00Z"
    }
  ],
  "has_more": false
}
```

Initial sync may return metadata first and allow the client to fetch article bodies lazily.

Current implementation:

- `since` is an opaque cursor string returned by a previous `/sync/changes` response.
- Legacy ISO 8601 timestamp cursors are accepted for compatibility with early local builds.
- Cursors include per-bucket tie-breakers so rows sharing the same timestamp are not skipped.
- Omit `since` for initial sync.
- `posts` are metadata summaries; clients fetch full content via `GET /posts/{post_id}`.
- `deleted` contains tombstones for soft-deleted entities. Deleting a feed emits one `feed`
  tombstone plus `post` tombstones for posts under that feed.

Errors:

- `422 invalid_sync_cursor`

## Auth Profiles

### POST /auth/substack

Request:

```json
{
  "label": "My Substack Session",
  "domain": "substack.com",
  "cookie_json": {
    "substack.sid": "..."
  },
  "expires_at": "2026-08-24T12:00:00Z"
}
```

Response:

```json
{
  "auth_profile": {
    "id": "auth_01HX...",
    "source_type": "substack",
    "label": "My Substack Session",
    "domain": "substack.com",
    "expires_at": "2026-08-24T12:00:00Z"
  }
}
```

Never return stored cookie values after creation.

### DELETE /auth/substack/{auth_id}

Response:

```json
{
  "status": "deleted",
  "auth_id": "auth_01HX..."
}
```

## Saved Pages

### POST /saved-pages

Fetches and stores a single article URL as semantic content. This is the backend
primitive for future browser-extension saves and Android share-sheet saves.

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
  "saved_page": {
    "post_id": "post_01HX...",
    "feed_id": "feed_saved_pages",
    "created": true,
    "updated": false,
    "url": "https://example.com/article",
    "title": "Example Article",
    "word_count": 2034,
    "reading_time_minutes": 10,
    "payload_bytes": 24000,
    "extraction_ms": 42.5,
    "extractor_version": "saved-page-html-v1"
  }
}
```

Implementation notes:

- Saved pages are stored under an internal `Saved Pages` feed.
- The internal saved-pages feed has `feed_type: saved` and is not fetched by `POST /sync`.
- If `selected_text` is supplied, the backend stores that text directly and does not fetch the URL.
- If `selected_text` is omitted, the backend fetches the URL and extracts semantic article blocks.
- Saving the same canonical URL again updates the existing post content.

Errors:

- `422 invalid_saved_page_url`
- `422 saved_page_not_extractable`
- `502 saved_page_fetch_failed`
