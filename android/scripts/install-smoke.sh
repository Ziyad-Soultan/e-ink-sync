#!/usr/bin/env bash
set -euo pipefail

SERIAL="${ADB_SERIAL:-}"
BACKEND_URL="${EINK_BACKEND_URL:-}"
TOKEN="${EINK_SYNC_API_TOKEN:-}"
ANDROID_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK="$ANDROID_DIR/app/build/outputs/apk/debug/app-debug.apk"
ARTIFACT_DIR="${EINK_SMOKE_ARTIFACT_DIR:-$ANDROID_DIR/../artifacts/device-smoke}"
PACKAGE="com.einksync.reader"
ACTIVITY="$PACKAGE/.MainActivity"

fail() { echo "error: $*" >&2; exit 2; }

command -v adb >/dev/null 2>&1 || fail "adb is not on PATH"
[[ -f "$APK" ]] || fail "debug APK missing at $APK; run ./gradlew --no-daemon :app:assembleDebug first"
[[ -n "$BACKEND_URL" ]] || fail "set EINK_BACKEND_URL, e.g. http://192.168.1.80:8080"
[[ -n "$TOKEN" ]] || fail "set EINK_SYNC_API_TOKEN"

ADB=(adb)
if [[ -n "$SERIAL" ]]; then
  ADB+=( -s "$SERIAL" )
else
  mapfile -t DEVICES < <(adb devices | awk 'NR>1 && $2=="device" {print $1}')
  if [[ "${#DEVICES[@]}" -eq 0 ]]; then
    fail "no adb device found; enable USB debugging and approve the computer"
  fi
  if [[ "${#DEVICES[@]}" -gt 1 ]]; then
    printf 'Multiple devices detected:
' >&2
    printf '  %s
' "${DEVICES[@]}" >&2
    fail "set ADB_SERIAL to choose one"
  fi
  ADB+=( -s "${DEVICES[0]}" )
fi

mkdir -p "$ARTIFACT_DIR"
echo "Installing $APK"
"${ADB[@]}" install -r "$APK" >/dev/null
"${ADB[@]}" logcat -c || true
"${ADB[@]}" shell am force-stop "$PACKAGE" || true

echo "Launching against $BACKEND_URL"
"${ADB[@]}" shell am start -W -n "$ACTIVITY" \
  -e eink_debug_backend_url "$BACKEND_URL" \
  -e eink_debug_api_token "$TOKEN"

cat <<'PROMPT'

On the device:
  1. Confirm the Library screen appears.
  2. Tap Sync Now.
  3. Open an article.
  4. Turn at least 3 pages.
  5. Tap the footer/top edge to return to Library.
  6. Open Diagnostics.

Then press Enter here to collect evidence.
PROMPT
read -r _

"${ADB[@]}" shell screencap -p /sdcard/eink-smoke.png
"${ADB[@]}" pull /sdcard/eink-smoke.png "$ARTIFACT_DIR/eink-smoke.png" >/dev/null
"${ADB[@]}" exec-out run-as "$PACKAGE" cat databases/eink_sync_reader.db > "$ARTIFACT_DIR/eink_sync_reader.db" || true
"${ADB[@]}" logcat -d -t 1200 > "$ARTIFACT_DIR/logcat-tail.txt"

if command -v sqlite3 >/dev/null 2>&1 && [[ -s "$ARTIFACT_DIR/eink_sync_reader.db" ]]; then
  sqlite3 "$ARTIFACT_DIR/eink_sync_reader.db" <<'SQL' > "$ARTIFACT_DIR/db-health.txt"
.headers on
.mode column
select 'feeds' as table_name, count(*) as rows from feeds union all
select 'posts', count(*) from posts union all
select 'post_content', count(*) from post_content union all
select 'reader_pages', count(*) from reader_pages union all
select 'page_positions', count(*) from page_positions union all
select 'pending_post_states', count(*) from pending_post_states union all
select 'sync_meta', count(*) from sync_meta;
select title, progress from posts order by updated_at desc limit 10;
SQL
  cat "$ARTIFACT_DIR/db-health.txt"
fi

echo "Smoke artifacts written to $ARTIFACT_DIR"
