#!/usr/bin/env bash
set -euo pipefail

SERIAL="${ADB_SERIAL:-}"
BACKEND_URL="${EINK_BACKEND_URL:-}"
TOKEN="${EINK_SYNC_API_TOKEN:-}"
ANDROID_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK="$ANDROID_DIR/app/build/outputs/apk/debug/app-debug.apk"
ARTIFACT_DIR="${EINK_SMOKE_ARTIFACT_DIR:-$ANDROID_DIR/../artifacts/device-smoke}"

if [[ -z "$BACKEND_URL" || -z "$TOKEN" ]]; then
  echo "Set EINK_BACKEND_URL and EINK_SYNC_API_TOKEN." >&2
  exit 2
fi

ADB=(adb)
if [[ -n "$SERIAL" ]]; then
  ADB+=( -s "$SERIAL" )
fi

mkdir -p "$ARTIFACT_DIR"
"${ADB[@]}" install -r "$APK" >/dev/null
"${ADB[@]}" shell am force-stop com.einksync.reader || true
"${ADB[@]}" shell am start -W -n com.einksync.reader/.MainActivity   -e eink_debug_backend_url "$BACKEND_URL"   -e eink_debug_api_token "$TOKEN"

echo "App launched. Tap Sync Now on the device, open an article, turn pages, then press Enter here."
read -r _
"${ADB[@]}" shell screencap -p /sdcard/eink-smoke.png
"${ADB[@]}" pull /sdcard/eink-smoke.png "$ARTIFACT_DIR/eink-smoke.png" >/dev/null
"${ADB[@]}" exec-out run-as com.einksync.reader cat databases/eink_sync_reader.db > "$ARTIFACT_DIR/eink_sync_reader.db" || true
"${ADB[@]}" logcat -d -t 1000 > "$ARTIFACT_DIR/logcat-tail.txt"

echo "Smoke artifacts written to $ARTIFACT_DIR"
