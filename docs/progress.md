# Progress And Spec Drift

This is the living project ledger. Use it to keep future agents aligned on what is implemented, what is still planned, and where implementation has intentionally diverged from the spec docs.

## Current Phase

Phase 2A: Android reader foundation.

## Implemented

- Project documentation set.
- Root `AGENTS.md` and `CLAUDE.md` agent instruction files.
- Private GitHub repository.
- Local `.env` plus tracked `.env.example`.
- `.gitignore` and `.gitattributes`.
- Docker Compose backend service definition.
- FastAPI backend scaffold.
- SQLite schema initialization with WAL mode.
- Health endpoint.
- API token auth dependency.
- Feed registration endpoint.
- Feed listing endpoint.
- OPML feed import endpoint.
- Python backend tests.
- Placeholder Jest test-suite directory at `tests/jest`.
- RSS/Atom feed sync ingestion.
- Latest posts endpoint backed by SQLite.
- Sync status endpoint backed by SQLite.
- Full article HTML fetching for feed entries with canonical links.
- Feed sync now prefers feed-provided full HTML content when present and falls back to feed summaries when fetched article pages are much worse than the feed summary.
- Manual saved URL endpoint backed by semantic extraction.
- Semantic HTML extraction for headings, paragraphs, blockquotes, lists, rules, and preformatted text.
- Post detail endpoint backed by stored semantic content.
- Parser extraction timing stored on `post_content.extraction_ms`.
- Payload-size KPI tests for generated 2,000-word semantic articles.
- Parser fixture tests for semantic block order, boilerplate stripping, extraction timing, and payload size.
- Post read/archive/favorite/progress state update endpoint.
- Cursor-based `GET /sync/changes` endpoint for feeds, post summaries, and post states.
- Opaque `/sync/changes` cursors with per-bucket tie-breakers for same-timestamp rows.
- Feed soft delete endpoint.
- Feed tombstones in `GET /sync/changes`.
- Post tombstones in `GET /sync/changes` when deleting a feed.
- Homelab LXC smoke environment created and verified.
- Native Android project scaffold under `android`.
- Platform-Views-only reader shell with no WebView, no Compose, no cross-platform UI framework, and no reader animations.
- Static high-contrast reader surface with discrete left/right tap zones.
- Generic Android refresh-controller abstraction.
- Android backend URL/token setup screen using platform Views.
- Android direct SQLite cache schema for feeds, posts, semantic content, page positions, pending states, and sync metadata.
- Android dependency-free sync client for `/sync`, `/sync/changes`, and `/posts/{post_id}`.
- Android sync cursor persistence and cache upserts for feed/post/state changes and tombstones.
- Android reading progress persistence and pending state push to `POST /posts/{post_id}/state`.
- Android feed/post metadata upserts no longer use destructive SQLite `REPLACE`.
- Android semantic content parser for headings, paragraphs, blockquotes, lists, rules, and preformatted blocks.
- Android cached static reader-page generation in `reader_pages`.
- Content extraction tries content:encoded from feeds before article fetch.
- Summary-fallback prefers longer feed summaries over low-quality fetched HTML.
- arXiv source adapter: detects arXiv feeds, normalises abstract boilerplate, extracts paper metadata.
- arXiv entries skip abs-page fetching; abstract comes from RSS summary.
- Paper metadata (arxiv_id, pdf_url, primary_category) stored in content_json.
- Auth profiles CRUD: create, list, get, delete cookie sessions for paywalled feeds.
- Auth profile API endpoints: POST/GET/DELETE /auth/substack.
- Cookie-aware sync: feeds with auth_profile_id inject session cookies into fetch requests.
- Feed-to-auth binding via update_feed_auth().
- Extractor hardened: strips comments, share buttons, ad slots, related-content widgets.
- Extractor extracts img alt/title as paragraph blocks (xkcd-style comics).
- Comic containers preferred as content roots for image-heavy pages.
- Android `ReaderView` re-paginates cached reader pages against measured `StaticLayout` body height/width after the view has real device dimensions.
- Android build validation with JDK 17, Android SDK 35, Gradle wrapper, and `:app:assembleDebug`.
- Android unit test coverage for oversized semantic-block pagination.
- Headless Android API 35 emulator smoke harness on main-pc for pre-device validation.
- Emulator install/launch smoke showing setup screen, native reader screen, and tap-based page turn against synced backend content.
- Debug-only Android launch extras for backend URL/API token smoke configuration.
- Backend deterministic long emulator pagination fixture for measured page/progress smoke tests.
- Android cache upgrades now use explicit migrations instead of dropping reader tables.
- Reader exposes a debug status page with sync/cache/progress diagnostics.
- Physical-device smoke script and runbook are available under `android/scripts/install-smoke.sh` and `docs/android-device-smoke.md`.
- Reader footer/top tap zones provide a quiet return-to-library affordance.
- Library and reader use a warmer minimal e-ink theme and hide the local seed when real articles exist.
- Sync Now is guarded against double taps and records a last-sync timestamp.
- Manual Sync Now, Diagnostics, Settings, and Reset Local Cache controls exist for emulator/first-device testing.
- Library screen lists cached articles and opens a selected article instead of always entering the first readable post.

## In Progress

- Validate semantic-anchor resume behavior on physical e-ink hardware once available.

## Next Planned

- Install and smoke-test the debug APK on the first physical Android e-ink device once available.

## Spec Drift Log

Use this section whenever implementation differs from existing docs or when docs need follow-up.

| Date | Area | Change From Spec | Reason | Follow-Up |
| --- | --- | --- | --- | --- |
| 2026-05-24 | Testing | Added a future Jest suite placeholder before JS/TS code exists. | User wants Jest to become the eventual CI/CD contract/integration suite. | Activate when backend contract tests or browser extension work begins. |
| 2026-05-24 | Posts DB | Used `source_updated_at` for source-provided post update time and kept `updated_at` for local row update time. | Avoided duplicate column names while preserving both concepts. | Ensure API maps this cleanly for clients. |
| 2026-05-24 | Sync | Feed ingestion falls back to RSS/Atom summaries when article fetch or extraction fails. | This preserves offline readability even for blocked or malformed article pages. | Add extractor metrics so fallback rates are visible. |
| 2026-05-26 | Extraction | xkcd smoke test exposed boilerplate extraction on pages without clean article markup. | The simple extractor currently prioritizes structural tags and lacks readability scoring. | Add readability-quality filtering before relying on broad web extraction. |
| 2026-05-26 | Docker | Initial backend Docker image measured 176 MB, above the 150 MB target; removing `uvicorn[standard]` reduced it to 152 MB; installing without bytecode reduced it to 146 MB. | Extra runtime dependencies and bytecode pushed the image over target. | Keep the backend image under 150 MB as dependencies are added. |
| 2026-05-29 | Extraction | Extractor now strips common page chrome and walks semantic nodes in DOM order instead of grouped selector order. | Parser fixtures exposed out-of-order blocks and boilerplate leaking into body fallback payloads. | Still add readability scoring for pages with weak markup. |
| 2026-05-29 | Sync | `/sync/changes` now returns opaque `syncv1:` cursors instead of timestamp-only cursors. | Timestamp-only pagination can skip rows when multiple changes share the same millisecond timestamp. | Keep accepting legacy ISO cursors until no local clients depend on them. |
| 2026-05-29 | Sync Deletes | Deleting a feed now emits post tombstones for posts under that feed. | Offline clients need explicit purge records for cached posts, not only a parent feed tombstone. | Add individual post delete only if the product needs it. |
| 2026-05-29 | Feeds | Added JSON-based OPML import instead of multipart upload. | Avoids adding `python-multipart` and keeps the backend image small while proving import behavior. | Add multipart file upload only if client UX needs it. |
| 2026-05-29 | Saved Pages | Saved pages use an internal `Saved Pages` feed with `feed_type: saved`; normal sync fetches only `rss` and `substack` feeds. | Avoids a separate source table while preventing the internal saved-page source from being fetched as RSS. | Revisit if saved pages need their own source metadata. |
| 2026-06-29 | Sync Extraction | Feed sync now prefers entry `content` HTML when a feed exposes it, and rejects fetched article bodies that are dramatically worse than the feed summary. | Public Substack feeds often ship the full post in the feed, while arXiv abstract pages and similar pages can extract boilerplate that is worse than the feed summary. | xkcd-style weak-markup pages still need stronger readability filtering or source-specific handling. |
| 2026-05-29 | Android | Started with platform Android Views and a custom reader surface instead of Compose. | The reader needs auditable no-animation behavior and a small dependency footprint for low-spec e-ink devices. | Revisit Compose only for non-reader screens after the native reader loop is proven. |
| 2026-05-29 | Android Validation | Android scaffold was added without local APK build validation. | The current machine has no Java, Gradle, ADB, or Android SDK on PATH. | Install Android toolchain or add CI before claiming Android build success. |
| 2026-05-31 | Android Cache | Android cache uses direct `SQLiteOpenHelper` instead of Room. | Avoids adding AndroidX dependencies before the APK build/device validation path exists. | Revisit Room if direct SQLite becomes migration-heavy. |
| 2026-05-31 | Android Secrets | Backend API token is stored in app-private `SharedPreferences` for the scaffold. | Keeps the first setup flow dependency-free. | Move token storage to Android Keystore or encrypted storage before real device use. |
| 2026-05-31 | Android Content | Cache stores `semantic_json` plus derived `plain_text` for temporary rendering. | The current reader shell cannot parse semantic blocks yet. | Remove or demote `plain_text` once semantic block pagination is implemented. |
| 2026-05-31 | Android Sync | Sync runs from a simple background `Thread` instead of WorkManager. | Avoids AndroidX dependencies while local build/device validation is still absent. | Replace with lifecycle-aware scheduling after APK validation. |
| 2026-06-07 | Android Cache | Feed and post metadata upserts now avoid SQLite `CONFLICT_REPLACE`. | `REPLACE` deletes then inserts, which can cascade-delete cached post bodies through foreign keys. | Keep cache mutation reviews focused on SQLite conflict semantics. |
| 2026-06-07 | Android Cache | Cache database version bumped to 2. | `pending_post_states` now includes `position_ref` for backend state sync. | Add real migrations instead of destructive `onUpgrade` before any user-facing release. |
| 2026-06-07 | Android Progress | Page progress persistence is scheduled onto a single background queue and pushed on the next sync. | Page-turn code must not block on local database writes or network calls. | Replace the scaffold queue with lifecycle-aware scheduling after APK validation. |
| 2026-06-07 | Android Pagination | Added semantic block parsing and cached reader pages using a character-budget heuristic instead of measured Android text layout pagination. | Keeps the reader scroll-free and semantic-JSON-first while the Android build/device validation path is still unavailable. | Replace heuristic pagination with measured `StaticLayout` boundaries after toolchain/device validation. |
| 2026-06-07 | Android Cache | Cache database version bumped to 3. | Added `reader_pages` for cached static page bodies tied to content update timestamps. | Add real migrations instead of destructive `onUpgrade` before any user-facing release. |
| 2026-06-29 | Android Validation | Added a tracked Gradle wrapper and validated `:app:assembleDebug` on main-pc with JDK 17 and Android SDK 35. | Android source is no longer build-validation-only-by-inspection. | Still needs install/run validation on a real Android e-ink device. |
| 2026-06-29 | Android Pagination | Oversized semantic blocks are split into static page chunks under the character budget and covered by a unit test. | A single very long paragraph could previously become one oversized page. | Replace the character-budget heuristic with measured `StaticLayout` pagination after device/toolchain validation. |
| 2026-06-29 | Android Emulation | Added a headless Android API 35 tablet AVD smoke path on main-pc. | No physical e-ink device is available yet, but APK install/launch/page-turn behavior needs continuous validation. | Real e-ink refresh behavior still requires physical hardware. |
| 2026-06-29 | Android Debug Smoke | Added debug-only launch extras for backend URL/API token configuration. | Avoids brittle `run-as` SharedPreferences injection during emulator smoke tests. | Keep release builds ignoring debug extras; move to a real debug settings surface only if needed. |
| 2026-06-29 | Android Pagination | `ReaderView` now re-paginates cached reader pages with `StaticLayout` after it knows the actual view width and body height. | Character-budget cached pages were a safe backend/cache scaffold but not a real device pagination boundary. | Progress resume still needs physical-device validation. |
| 2026-06-29 | Android Progress | Saved Android page positions now carry a measured layout signature, and matching layouts resume at the saved measured page index. | Measured visible pages no longer have to masquerade as cached heuristic pages across restart. | Layout changes deliberately fall back to the first chunk of the saved article until a richer anchor model exists. |
| 2026-06-29 | Android Emulation | Added a deterministic long backend saved-page fixture for emulator pagination smoke tests. | The previous live smoke article was too short to force page turns or prove measured progress persistence end-to-end. | Next: move from page-index resume to text/semantic-block anchors. |
| 2026-06-29 | Android Progress | Saved Android page positions now include text offsets and use `text:<offset>` position refs. | Text offsets survive layout/font changes better than page indexes. | Add semantic block IDs if content-edit drift becomes a real problem. |
| 2026-06-29 | Android Progress | Saved Android page positions now include semantic block anchors plus intra-block offsets. | Stable block hashes let resume survive inserted content before the saved location better than absolute text offsets alone. | Replace hash-derived anchors with backend-provided block IDs if/when the semantic schema grows them. |
| 2026-06-29 | Android Cache | Android cache upgrades now run explicit v1→v6 migrations instead of dropping all reader tables. | Installed clients must preserve cached content and reading progress across schema additions. | Add real instrumentation migration tests if the app adopts Room or a broader Android test harness. |
| 2026-06-29 | Android Diagnostics | Added a reader-facing debug status page showing sync result, cache counts, cursor presence, current article, and progress. | Debugging only through adb was too painful before physical-device testing. | Replace with a proper diagnostics/settings screen once navigation exists. |
| 2026-06-29 | Android UX | Added a library-first flow with manual sync, diagnostics, settings edit, and reset-local-cache controls. | The app needs to be operable on physical e-ink hardware without adb babysitting. | Add richer filtering/search only after first device testing. |
| 2026-06-29 | Android UX | Polished the library and reader with a warmer e-ink theme, cleaner typography, hidden seed article, sync-locking, and quiet reader return zones. | The target taste is minimal and functional without looking like stock Android scaffolding. | Tune margins/typefaces on real e-ink hardware. |

## Agent Notes

When adding an entry:

- Be specific.
- Link to the doc or code area if useful.
- If behavior changed from the docs, either update the docs immediately or add a follow-up here.
