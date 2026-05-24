# Android Client Spec

## Purpose

The Android client is the primary reading experience. It must be optimized for e-ink hardware, low refresh rates, ghosting, low memory, and offline reading.

## Target Devices

Primary target:

- Android e-ink devices with sideloading or Google Play access.

Likely device families:

- Onyx Boox.
- Meebook.
- Bigme.
- Hisense.
- White-label Android e-ink devices.

Out of scope for early phases:

- Kindle native apps.
- Kobo native apps.
- reMarkable native apps.
- Cross-platform desktop clients.

## Recommended Stack

Default:

- Kotlin.
- Native Android.
- Room or direct SQLite.
- WorkManager for background sync.
- Custom reader view for paginated text.

Avoid for the core reader:

- WebView article rendering.
- Flutter.
- React Native.
- Heavy animation/navigation libraries.

Compose is not banned, but it must be used carefully. Traditional Android Views may be more predictable for a strict e-ink reader.

## Non-Negotiable E-Ink Rules

- No animations.
- No smooth scrolling in reader.
- No page curl.
- No fade.
- No shimmer.
- No spinner on reading surface.
- No parallax.
- No low-contrast gray text.
- No drop shadows.
- No subtle gradients.
- No gesture requiring continuous visual tracking.

Use:

- Static pages.
- Next/previous tap zones.
- Hard borders.
- Pure black text.
- Pure white background.
- Coarse grayscale only where necessary.
- Large tap targets.
- Explicit loading text outside the reader surface.

## Reading Surface

The reading surface should render a single page at a time.

Recommended approach:

- Parse semantic blocks from local database.
- Compute pagination before reading or during article open.
- Cache page boundaries.
- On page turn, update current page index and redraw only the static page.

Android APIs to investigate:

- `StaticLayout` for text measurement/drawing.
- `TextPaint`.
- Canvas drawing.
- Custom View invalidation.

## Pagination Requirements

Pagination must account for:

- Screen width and height.
- Insets.
- Margins.
- Font size.
- Typeface.
- Line height.
- Paragraph spacing.
- Heading spacing.
- List indentation.
- Orientation.
- User settings.

Pagination is invalidated when:

- Font changes.
- Font size changes.
- Margins change.
- Orientation changes.
- Display size changes.
- Content changes.

Pagination output should be cached as page boundary references, not duplicated page text where possible.

## Page Turn Target

Once pagination is cached:

- Programmatic page update target: under 16 ms.
- Physical e-ink refresh latency is allowed to be slower.

Page turn should not do:

- Network requests.
- Full article parsing.
- Full re-pagination.
- Database writes on the UI thread.
- Animation scheduling.

## Refresh Controller

Implement a `RefreshController` abstraction:

```text
RefreshController
- requestFullRefresh()
- requestPartialRefresh()
- isHardwareRefreshAvailable()
- getDeviceProfile()
```

Implementations:

- Generic fallback.
- Onyx/Boox optional implementation.
- Bigme optional implementation.
- Manual user-trigger fallback.

Full refresh policy:

- Configurable every 5 to 10 page turns.
- User can manually refresh.
- Device profile may override defaults.

Do not assume there is a universal Android e-ink refresh API.

## Local Storage

The client must be useful offline.

Store:

- Feed list.
- Post metadata.
- Full semantic article content.
- Book metadata.
- EPUB-derived chapter content when added.
- Read/unread/archive/favorite state.
- Progress and page position.
- Last sync cursor.

## Sync Behavior

The client should:

- Sync opportunistically when backend is reachable.
- Fail gracefully when offline.
- Never block reading because network is unavailable.
- Treat local state changes as durable pending changes.
- Reconcile with backend via cursor-based sync.

## Kiosk/Launcher Mode

Kiosk mode is later Phase 2C.

Possible layers:

- Normal app mode.
- Home launcher app mode.
- Android lock task mode.
- Device owner provisioning for dedicated hardware.

Important: Android lock task mode and device owner behavior vary by Android version and device policy setup. Do not make kiosk mode a prerequisite for the core reader.

## Accessibility

Even with a minimal e-ink UI:

- Support large font sizes.
- Preserve contrast.
- Use large tap zones.
- Do not rely on color alone.
- Keep controls predictable.

## Memory Target

Long-form reading session target:

- Under 60 MB process footprint where feasible.

Strategies:

- Do not keep many articles fully parsed in memory.
- Cache current article and nearby metadata only.
- Use compact content blocks.
- Avoid WebView.
- Avoid image-heavy rendering by default.

