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
- Device-measured `StaticLayout` re-pagination in the reader view once real view dimensions are known.

Not implemented yet:

- Physical-device validation of measured-page resume behavior.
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

Upgrade path: `ReaderDatabaseMigrations` applies explicit v1→v6 schema changes without dropping cache/progress tables; destructive upgrades are no longer acceptable for installed clients.

`post_content.semantic_json` stores the backend semantic content envelope. The reader now parses supported semantic blocks into static pages and caches those pages in `reader_pages` by content update timestamp. `post_content.plain_text` remains as a fallback for malformed or legacy cached content.

The cache page builder still uses a conservative character budget so content can be stored before a device surface exists. At render time, `ReaderView` now re-paginates those cached bodies with Android `StaticLayout` using the actual view width and available body height. That keeps page turns static and scroll-free while moving the visible reader boundary away from pure character counts. Saved positions include a semantic block anchor, intra-block offset, absolute text offset, and measured layout signature, so layout/font changes and inserted content before the saved location can resume near the same article text instead of pretending cached heuristic page indexes and measured visible page indexes are the same thing.

## Sync Path

The first sync path is intentionally dependency-free:

- `POST /sync` triggers backend feed ingestion.
- `GET /sync/changes` pulls feed, post, state, and tombstone deltas.
- `GET /posts/{post_id}` fetches full article bodies for changed posts.
- `POST /posts/{post_id}/state` pushes pending reading progress before pulling new deltas.
- The latest cursor is stored in `sync_meta`.

This currently runs as a simple background thread from `MainActivity`. Replace it with a lifecycle-aware scheduler or WorkManager after the Android toolchain and first device validation are in place.

## Debug status

After sync, the reader appends a status page containing DB version, sync result, cache table counts, sync cursor presence, current article, progress, and position reference. This is intentionally plain platform-Views text for emulator and first-device diagnostics.

## Library and diagnostics flow

Configured launches now open a Library screen instead of immediately opening the first post. The Library lists cached articles, offers Sync Now, Diagnostics, Settings, and Reset Local Cache, and opens a selected article in the same static reader surface. Android back returns from reader/diagnostics to Library.

Physical-device smoke instructions live in `../docs/android-device-smoke.md`; the repeatable helper is `scripts/install-smoke.sh`.

## UI direction

The UI deliberately uses plain Android Views with a warm paper palette, serif reading typography, sparse borders, and no animation. That keeps the app e-ink-safe while avoiding the stock Android settings-screen corpse aesthetic. Real device testing should tune type size, margins, contrast, and refresh cadence.
