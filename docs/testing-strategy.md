# Testing Strategy

## Purpose

Testing should grow with the project instead of arriving as a painful retrofit. Use focused tests close to each subsystem, plus a top-level Jest suite for future CI/CD contract and integration checks.

## Backend Python Tests

Location:

- `backend/tests`

Use for:

- SQLite schema and migrations.
- API endpoint behavior.
- Feed parsing units.
- Content sanitization units.
- Parser timing and payload-size benchmarks where practical.

Parser fixtures:

- Store saved HTML fixtures in `backend/tests/fixtures/html`.
- Assert semantic block order, boilerplate stripping, extraction timing, and compact payload size.
- Prefer deterministic local fixtures over live web requests in CI.

Run from `backend`:

```bash
pytest
```

## Jest Test Suite

Location:

- `tests/jest`

Purpose:

- Future cross-project CI/CD suite.
- Backend API contract tests.
- Content JSON schema regression tests.
- Browser extension tests.
- End-to-end smoke tests.

Current state:

- Placeholder directory only.
- Jest is not installed yet.

When to activate:

- Add `package.json` and Jest config when the first JavaScript/TypeScript or HTTP contract test is ready.
- Keep contract tests independent from private `.env` secrets.
- Prefer a test backend instance with a temporary SQLite database.

## Android Tests

Future locations:

- Android unit tests inside the Android project.
- Instrumented tests for reader rendering and local cache behavior.

Focus:

- Pagination boundaries.
- No-animation reader behavior.
- Offline cache.
- Read-state persistence.

Current state:

- Android project scaffold exists under `android`.
- Android setup/cache code is source-level only until the Android toolchain is installed.
- Android sync client code is source-level only until the Android toolchain is installed.
- Android reading-progress code is source-level only until the Android toolchain is installed.
- Android semantic page-cache code is source-level only until the Android toolchain is installed.
- Local Android build/tests are not validated yet because Java, Gradle, ADB, and Android SDK are not installed on the current machine PATH.

## CI/CD Direction

Initial GitHub Actions should eventually run:

- Python backend tests.
- Ruff linting.
- Jest contract suite once activated.
- Docker build smoke test.

Do not add CI/CD secrets or deployment automation until the core backend is stable.
