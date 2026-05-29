# Backend Spec

## Purpose

The backend is a lightweight single-user sync engine. It fetches sources, sanitizes content, persists a private reading library, and exposes a compact JSON API for the Android client.

## Recommended Stack

Default Phase 1 stack:

- Python.
- FastAPI or Litestar.
- SQLite.
- `httpx`.
- `feedparser`.
- `selectolax`, `lxml`, or BeautifulSoup.
- Docker.

Python is recommended first because parsing and feed handling will be the fastest path to a correct MVP. Go remains a possible future rewrite if container footprint or deployment simplicity becomes more important than parser ecosystem speed.

## Process Model

The backend can be one container with:

- HTTP API process.
- Scheduler loop or cron-triggered sync command.
- SQLite database volume.
- Config file or environment variables.

Avoid a distributed queue until proven necessary.

## SQLite Settings

Use SQLite WAL mode for better read/write behavior in a local single-user service.

Recommended pragmas:

```sql
PRAGMA journal_mode = WAL;
PRAGMA foreign_keys = ON;
PRAGMA synchronous = NORMAL;
PRAGMA busy_timeout = 5000;
```

## Database Tables

### feeds

Stores source subscriptions.

Suggested columns:

- `id`
- `url`
- `site_url`
- `title`
- `description`
- `feed_type`
- `auth_profile_id`
- `etag`
- `last_modified`
- `last_success_at`
- `last_error_at`
- `last_error_message`
- `deleted_at`
- `created_at`
- `updated_at`

### posts

Stores post/article metadata.

Suggested columns:

- `id`
- `feed_id`
- `source_guid`
- `canonical_url`
- `title`
- `author`
- `summary`
- `published_at`
- `source_updated_at`
- `first_seen_at`
- `content_hash`
- `word_count`
- `reading_time_minutes`
- `created_at`
- `updated_at`

Unique constraints:

- `feed_id`, `source_guid`
- `canonical_url` when available

### post_content

Stores sanitized content separately from metadata.

Suggested columns:

- `post_id`
- `schema_version`
- `content_json`
- `content_text`
- `payload_bytes`
- `extraction_ms`
- `extracted_at`
- `extractor_version`

### post_state

Stores reading state.

Suggested columns:

- `post_id`
- `is_read`
- `is_archived`
- `is_favorite`
- `progress_percent`
- `position_ref`
- `last_read_at`
- `updated_at`

### auth_profiles

Stores optional source authentication.

Suggested columns:

- `id`
- `source_type`
- `label`
- `domain`
- `encrypted_cookie_json`
- `expires_at`
- `created_at`
- `updated_at`

### sync_runs

Tracks sync operations.

Suggested columns:

- `id`
- `started_at`
- `finished_at`
- `status`
- `feeds_checked`
- `posts_added`
- `posts_updated`
- `errors_json`

### sync_tombstones

Tracks deleted entities for incremental client sync.

Suggested columns:

- `id`
- `entity_type`
- `entity_id`
- `deleted_at`

## API Endpoints

### Health

`GET /health`

Returns service status and version.

### Feeds

`GET /feeds`

Returns feed list and health.

`POST /feeds`

Adds a feed.

Request:

```json
{
  "url": "https://example.com/feed.xml",
  "title": "Optional Label"
}
```

`POST /feeds/import-opml`

Imports feed subscriptions from an OPML document supplied as a JSON string. Only
`outline` nodes with `xmlUrl` are imported. Duplicate and invalid feed URLs are
reported without failing the whole import.

`DELETE /feeds/{feed_id}`

Soft-deletes a feed and writes a sync tombstone. Deleted feeds are hidden from normal feed/post queries.

### Posts

`POST /saved-pages`

Fetches and stores a single article URL as semantic content under an internal
`Saved Pages` source. If `selected_text` is supplied, the backend stores that
text directly without fetching the URL. The internal source uses `feed_type: saved`
and is excluded from RSS/Atom sync fetches.

`GET /posts/latest?limit=50&cursor=...`

Returns post metadata, not full content by default.

`GET /posts/{post_id}`

Returns metadata and semantic content blocks.

`POST /posts/{post_id}/state`

Updates read state.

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

### Sync

`POST /sync`

Starts a sync. Must be idempotent or reject while running with a clear status.

`GET /sync/status`

Returns current or last sync run.

`GET /sync/changes?since={cursor}`

Returns feed, post, content, and state changes after a cursor.

### Substack Auth

`POST /auth/substack`

Stores optional private Substack session material.

`DELETE /auth/substack/{auth_id}`

Deletes stored session material.

## API Authentication

Use an API token even when behind Tailscale.

Recommended header:

```http
Authorization: Bearer <token>
```

or:

```http
X-API-Key: <token>
```

Pick one and document it in the OpenAPI schema.

## Sync Semantics

Use cursor-based sync rather than timestamp-only sync if possible.

The Android client needs:

- New posts.
- Updated posts.
- Deleted/disabled feeds.
- Changed read state.
- Changed content.
- A stable next cursor.

The backend should support idempotent repeated syncs. Re-fetching the same source must not duplicate posts.

## Parser Pipeline

1. Fetch feed.
2. Normalize entries.
3. Resolve canonical URL.
4. Fetch article HTML only when needed.
5. Extract main content.
6. Sanitize to allowed semantic blocks.
7. Generate plain text and word count.
8. Compute content hash.
9. Store content and metadata.
10. Record parser timing and payload size.

Current implementation note:

- Linked article pages are fetched during feed sync.
- If article fetching or extraction fails, RSS/Atom summary text is stored as a fallback semantic block.
- Parser benchmark reporting is still pending.

## Container Footprint

Target image size:

- Under 150 MB at rest.

Practical strategies:

- Use slim base image.
- Avoid browser automation in the backend image.
- Avoid heavyweight NLP/AI packages.
- Multi-stage build if native wheels or build tools are needed.
- Keep debug tools out of production image.

## Error Handling

Every feed should track:

- Last success time.
- Last error time.
- Last error message.
- Consecutive failure count.

One bad feed must not fail the entire sync.
