# Android Client

This directory contains the native Android client scaffold for E-Ink Sync.

## Current State

Phase 2A has started with a minimal Kotlin Android project using platform Android Views.

Implemented in this scaffold:

- Native Android project structure.
- No Compose, Flutter, React Native, or WebView reader surface.
- A high-contrast reader shell.
- Discrete left/right tap zones for previous/next page.
- A generic refresh-controller abstraction.
- App/window animation disabling at the activity/theme level.
- Backend URL/token storage using private `SharedPreferences`.
- Direct SQLite local cache schema for feeds, posts, semantic article content, page positions, pending state changes, and sync metadata.
- Dependency-free backend sync client using `HttpURLConnection` and Android `org.json`.
- Background sync from `/sync`, `/sync/changes`, and `/posts/{post_id}` into the local cache.
- Reading page-position persistence with pending state push to `POST /posts/{post_id}/state`.
- Non-destructive feed/post cache upserts so metadata refreshes do not delete cached article bodies.
- Semantic block parsing for backend content JSON.
- Static reader-page generation with a cached `reader_pages` table.
- Android debug APK build validation through the tracked Gradle wrapper.
- Android unit test coverage for oversized semantic block pagination.

Not implemented yet:

- Device-measured pagination boundaries.
- Device-specific e-ink refresh APIs.

## Toolchain

This project expects:

- JDK 17 or newer.
- Android SDK with `compileSdk` 35 installed.

The repository now tracks a Gradle wrapper. From this directory, prefer `./gradlew` over a system Gradle install.

## Validation Commands

From this directory, once the Android toolchain exists:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Device smoke check once ADB is available:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.einksync.reader/.MainActivity
```

## E-Ink Constraints

Keep these rules intact:

- No reader animations.
- No smooth scrolling.
- No WebView article rendering.
- No loading spinner in the reader surface.
- Pure black text on pure white background.
- Static page turns only.
- Cache pagination before page turns once real content is wired in.

## Local Cache Shape

The first cache schema is direct Android SQLite rather than Room. This keeps the early APK dependency footprint small while the reader loop is still being proven.

Tables:

- `feeds`
- `posts`
- `post_content`
- `reader_pages`
- `page_positions`
- `pending_post_states`
- `sync_meta`

`post_content.semantic_json` stores the backend semantic content envelope. The reader now parses supported semantic blocks into static pages and caches those pages in `reader_pages` by content update timestamp. `post_content.plain_text` remains as a fallback for malformed or legacy cached content.

The current page builder uses a conservative character budget per page. It is intentionally static and scroll-free, and oversized semantic blocks are split so one long paragraph cannot overflow into a single giant page. It is still not yet device-measured pagination against actual e-ink font metrics.

## Sync Path

The first sync path is intentionally dependency-free:

- `POST /sync` triggers backend feed ingestion.
- `GET /sync/changes` pulls feed, post, state, and tombstone deltas.
- `GET /posts/{post_id}` fetches full article bodies for changed posts.
- `POST /posts/{post_id}/state` pushes pending reading progress before pulling new deltas.
- The latest cursor is stored in `sync_meta`.

This currently runs as a simple background thread from `MainActivity`. Replace it with a lifecycle-aware scheduler or WorkManager after the Android toolchain and first device validation are in place.
