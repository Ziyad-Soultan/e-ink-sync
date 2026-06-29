# Android physical-device smoke path

Use this when the first Android e-ink device arrives.

## Preconditions

- Device has USB debugging enabled.
- `adb devices` shows it as `device`.
- Backend is reachable from the device Wi-Fi.
- Debug APK is built with `./gradlew --no-daemon :app:assembleDebug`.

## Run

```bash
cd android
export ADB_SERIAL=<serial-if-more-than-one-device>
export EINK_BACKEND_URL=http://192.168.1.80:8080
export EINK_SYNC_API_TOKEN=<token>
./scripts/install-smoke.sh
```

On device:

1. Confirm the Library screen opens.
2. Tap **Sync Now**.
3. Confirm Diagnostics/Library counts show feeds/posts/content/sync cursor.
4. Open the long smoke article.
5. Turn several pages.
6. Press Enter in the terminal so the script pulls screenshot, DB, and logcat.

## Pass criteria

- No crash in logcat.
- Library lists synced articles, not only the local seed.
- Reader opens selected article.
- Page turns are static and progress persists into `page_positions` / `pending_post_states`.
- Settings are editable without reinstalling the app.
- Reset Local Cache preserves settings and repopulates the local seed.


## Evidence collected

The helper writes:

- `eink-smoke.png` — final device screenshot
- `eink_sync_reader.db` — app-local SQLite DB, when `run-as` is allowed
- `logcat-tail.txt` — last 1200 logcat lines
- `db-health.txt` — table counts and article progress when local `sqlite3` exists

If the script fails before launch, it now checks for `adb`, a built APK, required environment variables, and ambiguous/missing devices before doing anything cute.
