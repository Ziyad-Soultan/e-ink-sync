# Decisions

This file records project-level decisions that affect future implementation.

## 2026-05-24: Android First

Decision:

- Build the client for Android e-ink devices first.

Context:

- Android e-ink devices are sideloadable and can run custom apps.
- Kindle and Kobo native environments require different stacks and should not shape MVP code.

Consequences:

- No cross-platform frontend framework in early phases.
- Kobo/Linux/Qt is deferred.

## 2026-05-24: Single-User Backend

Decision:

- Backend is single-user first.

Context:

- The product is intended as a private reading appliance, not a multi-tenant SaaS.

Consequences:

- No registration.
- No teams.
- No tenant isolation.
- API token auth is enough for MVP when combined with private networking.

## 2026-05-24: Semantic Content JSON

Decision:

- Backend emits sanitized semantic content blocks instead of raw HTML.

Context:

- E-ink client needs predictable pagination and safe rendering.
- Raw web CSS/JS is unsafe, heavy, and hostile to e-ink.

Consequences:

- Parser quality is critical.
- Android reader can be simpler and faster.

## 2026-05-24: EPUB Before PDF

Decision:

- Add DRM-free EPUB support before PDF support.

Context:

- EPUB is reflowable and compatible with the article content model.
- PDF is fixed-layout and substantially more complex.

Consequences:

- Books are in scope, but PDF is deferred.

## 2026-05-24: Kiosk Later

Decision:

- Kiosk/launcher mode is Phase 2C, after the normal Android reader works.

Context:

- Kiosk mode involves Android device owner, lock task mode, vendor differences, and recovery risk.

Consequences:

- The core reader will be usable as a normal Android app first.

## 2026-05-29: Android Views First

Decision:

- Start the Android reader with native platform Views instead of Compose, WebView, Flutter, or React Native.

Context:

- The first client milestone is a predictable e-ink reading surface with no animations and strict page turns.
- Platform Views keep dependencies small and make it easier to audit animation and invalidation behavior.

Consequences:

- The reader starts as a custom `View` drawing static pages.
- Compose can be reconsidered later only for non-reader screens if it does not introduce animation or memory risk.
- WebView remains banned for article rendering.

## 2026-06-30: arXiv Source Adapter

Decision:
- arXiv feeds detected as feed_type: "arxiv" and processed through a dedicated adapter.
- arXiv entries never fetch the abs page — the RSS summary contains the authoritative abstract.
- Paper metadata (arxiv_id, pdf_url, primary_category) stored alongside semantic content.

Context:
- arXiv RSS embeds the paper abstract in <description> with boilerplate prefixes.
- The abs page renders via JavaScript, making generic HTML extraction unreliable.
- Feed summary is more trustworthy than fetched article HTML for academic papers.

Consequences:
- arXiv content extraction is fast (no HTTP fetch) and high-quality (clean abstract).
- Future PDF download, category filtering, and author search build on stored metadata.
- Other source types may need similar source-aware adapters if generic extraction proves insufficient.
