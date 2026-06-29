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

## Current known result

The emulator launches the setup screen, accepts app-private backend settings, opens the native reader, and renders the local seed article as static high-contrast pages. A right-side tap advances to the sync-status page.

Live backend sync currently reaches the backend path but returns `401 Unauthorized` with the local repo `.env` token; use the deployed LXC token or replace the smoke backend token before claiming end-to-end sync from Android.
