# KPIs And Validation

## Backend KPIs

### Parser Efficiency

Target:

- Under 200 ms for a typical article payload.

Test method:

- Use a fixture set of saved HTML articles.
- Measure raw HTML to semantic JSON.
- Record median, p95, and worst case.

Current implementation:

- `post_content.extraction_ms` stores per-entry extraction timing.
- Unit tests assert mocked article and fallback extraction paths stay under 200 ms.
- A broader fixture benchmark suite is still pending.

### Payload Size

Target:

- A 2,000-word text article under 25 KB serialized JSON excluding images.

Test method:

- Generate or fixture 2,000-word article.
- Serialize content envelope.
- Measure UTF-8 byte length.

Current implementation:

- Unit tests generate a 2,000-word semantic article payload and assert it stays under 25 KB.

### Container Footprint

Target:

- Production Docker image under 150 MB.

Test method:

```bash
docker image ls
```

### Sync Robustness

Targets:

- Repeated sync does not duplicate posts.
- One bad feed does not fail all feeds.
- Abrupt restart does not corrupt DB.

## Android KPIs

### Page Turn Speed

Target:

- Under 16 ms programmatic update after pagination is cached.

Measure:

- Time page index update, page retrieval, and draw invalidation.
- Do not include physical e-ink refresh latency in this metric.

### Memory

Target:

- Under 60 MB process footprint during long-form reading where feasible.

Measure:

- Android Studio profiler.
- `adb shell dumpsys meminfo`.

### Offline First

Targets:

- Library opens offline.
- Cached articles open offline.
- Reading state persists offline.
- Pending state syncs later.

### Sync Handshake

Target:

- Full offline database sync check completes within 3 seconds after network availability in normal LAN/tailnet conditions.

Clarification:

- This is a sync check/delta sync target, not a full initial library download target.

### Zero Animation

Target:

- No reader animations.
- No navigation animation in core reading flow.
- No loading spinners in reading surface.

Validation:

- Manual e-ink device testing.
- Code review for animation APIs.
- UI tests where practical.

## Validation Artifacts

Each completed module should include:

- Test commands.
- Benchmark output.
- Known limitations.
- Device tested if Android.
- Screenshots only if useful.

## Test Locations

- Backend Python tests live in `backend/tests`.
- Future Jest CI/CD tests live in `tests/jest`.

See [testing-strategy.md](testing-strategy.md).
