# Android Emulator Smoke Harness

This project can be smoke-tested before physical e-ink hardware arrives with a headless Android tablet AVD on `main-pc`.

## What this validates

- APK installs and launches on Android API 35.
- The platform-Views reader surface renders in a high-contrast, no-scroll, page-based layout.
- Discrete tap page-turning works.
- App-private `SharedPreferences` setup and local SQLite cache are usable under the Android app sandbox.
- Android system animations can be disabled to approximate e-ink constraints.

This does **not** validate real e-ink refresh behavior, vendor refresh APIs, ghosting, latency, or device-specific full-refresh controls.

## Tool locations on main-pc

```bash
export JAVA_HOME=/mnt/archives/dev/_tools/jdk-17
export ANDROID_HOME=/mnt/archives/dev/android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
```

## AVD

The current smoke AVD is:

```text
eink_tablet_api35
```

It uses:

```text
system-images;android-35;google_apis;x86_64
pixel_tablet
```

Boot it headlessly:

```bash
emulator -avd eink_tablet_api35   -no-window   -no-audio   -no-boot-anim   -gpu swiftshader_indirect   -netdelay none   -netspeed full   -no-snapshot   -port 5554
```

Wait for boot:

```bash
adb -s emulator-5554 wait-for-device
adb -s emulator-5554 shell getprop sys.boot_completed
```

## E-ink-ish emulator constraints

Disable Android animations:

```bash
adb -s emulator-5554 shell settings put global window_animation_scale 0
adb -s emulator-5554 shell settings put global transition_animation_scale 0
adb -s emulator-5554 shell settings put global animator_duration_scale 0
```

Optionally enable Android's monochromacy/daltonizer filter:

```bash
adb -s emulator-5554 shell settings put secure accessibility_display_daltonizer_enabled 1
adb -s emulator-5554 shell settings put secure accessibility_display_daltonizer 0
```

## Build, install, launch

```bash
cd /mnt/archives/dev/eink/android
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -W -n com.einksync.reader/.MainActivity
```

Capture evidence:

```bash
mkdir -p ../artifacts/emulator
adb -s emulator-5554 shell screencap -p /sdcard/eink-sync-reader.png
adb -s emulator-5554 pull /sdcard/eink-sync-reader.png ../artifacts/emulator/eink-sync-reader.png
```


## Seed long pagination smoke article

The backend includes a deterministic long saved-page fixture for emulator pagination/progress checks:

```bash
cd /mnt/archives/dev/eink/backend
PYTHONPATH=. python scripts/seed_long_emulator_article.py
```

It creates/updates `Long Emulator Pagination Smoke` at `https://eink-sync.local/smoke/long-emulator-pagination`. Use that article before emulator DB checks that need multiple measured pages and `page_positions.layout_signature` evidence.

## Debug backend settings override

Debug builds accept launch extras so emulator smoke runs do not need `run-as` shared-preferences surgery:

```bash
adb -s emulator-5554 shell am start -W \
  -n com.einksync.reader/.MainActivity \
  -e eink_debug_backend_url http://192.168.1.80:8080 \
  -e eink_debug_api_token "$EINK_SYNC_API_TOKEN"
```

The override is gated by `BuildConfig.DEBUG` and ignored for non-debug builds.

## Current known result

The emulator launches the setup screen, accepts debug launch settings, opens the native reader, and renders synced backend content as static high-contrast pages. A right-side tap advances pages without scrolling.

Live backend sync has been validated against the homelab LXC backend when using the deployed token from CT `107`.
