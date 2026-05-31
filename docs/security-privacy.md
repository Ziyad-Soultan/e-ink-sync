# Security And Privacy

## Security Philosophy

The product is single-user and private, but it still stores sensitive data:

- Reading history.
- Saved URLs.
- Feed subscriptions.
- Auth cookies for private sources.
- Potentially personal books and notes.

Private network access is not enough. Use defense in depth.

## Default Network Posture

Default:

- Bind to private interface or localhost where possible.
- Expose through Tailscale Serve, LAN, or reverse proxy only when configured.
- Require API token for mutating and sync endpoints.

Avoid by default:

- Public internet exposure.
- Tailscale Funnel.
- Anonymous write endpoints.

## API Authentication

Use a static API token for MVP.

Requirements:

- Token generated during setup.
- Token not committed to source.
- Token sent in header.
- Token redacted in logs.

Possible later:

- Rotatable tokens.
- Separate extension token.
- Separate Android token.

Android scaffold:

- Backend URL and API token are currently stored in app-private `SharedPreferences`.
- This is acceptable only for the dependency-free scaffold.
- Move Android token storage to Android Keystore or encrypted storage before real device use.

## Cookie Storage

Substack or other authenticated source cookies are sensitive.

Requirements:

- Never log cookies.
- Never return cookies through normal API responses.
- Store encrypted at rest if practical.
- Track expiry.
- Allow deletion.
- Treat cookie auth as optional advanced behavior.

## Data Retention

Self-hosted:

- User owns local database.
- Backups are user responsibility unless documented otherwise.

Hosted future:

- Publish retention policy.
- Support export.
- Support account deletion.
- Avoid selling or mining reading data.

## Logging

Logs should include:

- Feed ID.
- Post ID.
- Timing.
- Status codes.
- Error categories.

Logs should not include:

- API tokens.
- Cookies.
- Full article body.
- Private URLs if avoidable.
- Book contents.

## Threat Model

Primary threats:

- Token leak from Android device.
- Cookie leak from backend.
- Accidental public exposure.
- Malicious feed content.
- Parser crash from malformed HTML.
- Database corruption from abrupt shutdown.

Mitigations:

- Token auth.
- Sanitization.
- No client-side raw HTML execution.
- SQLite WAL and backups.
- Redacted logs.
- Narrow extension permissions.
- Optional encrypted secrets.

## Browser Extension Security

Extension should:

- Use narrow permissions.
- Store only backend URL and token.
- Avoid analytics.
- Avoid sending page data to third parties.
- Prefer saving URL to backend over extracting full page content in the browser.
