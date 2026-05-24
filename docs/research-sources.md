# Research Sources

This file captures useful references as of 2026-05-24.

## Market And Product Context

- [Pocket shutdown support article](https://support.mozilla.org/en-GB/kb/future-of-pocket): Mozilla states Pocket shut down on July 8, 2025, export ended November 12, 2025, and the API was disabled.
- [Readwise Reader docs](https://docs.readwise.io/reader/docs): Reader validates a broad all-in-one reading model covering articles, newsletters, EPUBs, PDFs, RSS, highlights, and notes.
- [Matter App Store listing](https://apps.apple.com/us/app/matter-read-listen-learn/id1501592184?platform=iphone): Shows modern read-later competition with save, read, RSS/newsletter, notes, and TTS features.
- [Instapaper help](https://www.instapaper.com/help): Useful competitive reference for classic read-it-later behavior and Kindle delivery.
- [Grand View Research e-readers statistic page](https://www.grandviewresearch.com/horizon/statistics/consumer-electronics-market/product/e-readers/global): Market-size reference, useful only as directional research.

## Self-Hosted Reading Tools

- [Miniflux API documentation](https://miniflux.app/docs/api.html): Reference for simple feed-reader API design and token auth.
- [FreshRSS documentation](https://freshrss.github.io/FreshRSS/en/): Reference for self-hosted RSS, Google Reader API compatibility, and native client interoperability.
- [wallabag website](https://wallabag.org/): Reference for self-hosted read-it-later positioning.
- [wallabag documentation](https://doc.wallabag.org/en/): Reference for read-it-later content extraction and API ecosystem.
- [KOReader user guide](https://koreader.rocks/koreader-user-guide.pdf): Reference for mature e-ink reading features, OPDS, Calibre workflows, and multi-device reader behavior.

## Feeds And Substack

- [Substack RSS support article](https://support.substack.com/hc/en-us/articles/360038239391-Is-there-an-RSS-feed-for-my-publication): Official source confirming publication feeds at `https://your.substack.com/feed`.
- [RSS-Bridge Substack bridge docs](https://rss-bridge.github.io/rss-bridge/Bridge_Specific/Substack.html): Practical reference for Substack RSS limitations and cookie-based paid-content behavior. Treat as unofficial and sensitive.

## Android And E-Ink

- [Android lock task mode](https://developer.android.google.cn/work/dpc/dedicated-devices/lock-task-mode?hl=en): Official Android docs for kiosk-like dedicated device behavior.
- [Android StaticLayout API](https://developer.android.com/reference/android/text/StaticLayout.html): Reference for measuring and drawing laid-out text on Canvas.
- [Android Room docs](https://developer.android.com/jetpack/androidx/releases/room3?hl=en): Reference for Android local SQLite abstraction.
- [Android Compose animation docs](https://developer.android.com/develop/ui/compose/animation/quick-guide?hl=en): Useful mainly as a list of APIs to avoid in the reader.
- [OnyxAndroidDemo reference](https://p.codekk.com/detail/Android/onyx-intl/OnyxAndroidDemo): Unofficially indexed reference to Onyx demo APIs such as EPD refresh control. Validate against current SDK before relying on it.

## Books And Library Standards

- [EPUB 3.3 W3C](https://www.w3.org/publishing/epub3/): Official EPUB specification reference.
- [OPDS specifications](https://specs.opds.io/): Reference for OPDS 1.x and 2.0 catalog models.

## Infrastructure

- [SQLite WAL documentation](https://www.sqlite.org/wal.html): Official SQLite write-ahead logging reference.
- [Dockerfile best practices](https://docs.docker.com/engine/userguide/eng-image/dockerfile_best-practices/): Docker guidance for small, maintainable images.
- [Tailscale Funnel docs](https://tailscale.com/docs/features/tailscale-funnel): Documents that Funnel exposes local services to the broader internet.
- [Tailscale Docker parameters](https://tailscale.com/docs/features/containers/docker/docker-params): Reference for running Tailscale in containerized environments.
- [Chrome extension messaging docs](https://developer.chrome.com/docs/extensions/mv3/messaging): Reference for Manifest V3 extension communication.
- [Chrome native messaging docs](https://developer.chrome.com/docs/apps/nativeMessaging): Reference only if a future extension truly needs a native host. Avoid for MVP.

## Agent Instruction Files

- [AGENTS.md project](https://github.com/agentsmd/agents.md): Describes `AGENTS.md` as a simple open format and "README for agents" with examples for dev environment, testing, and PR instructions.
- [Claude Code memory docs](https://code.claude.com/docs/en/memory): Documents `CLAUDE.md` scope, loading behavior, concise instruction best practices, target size guidance, and the recommendation to import `AGENTS.md` from `CLAUDE.md` for shared cross-agent instructions.
