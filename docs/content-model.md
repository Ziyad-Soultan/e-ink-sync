# Content Model

## Why This Matters

The content model is the spine of the whole product. The backend must convert messy web content into a compact semantic representation that the Android reader can paginate quickly and safely.

The Android reader should never need to parse arbitrary website HTML, CSS, or JavaScript.

## Design Goals

- Compact enough for low-bandwidth sync.
- Stable enough for cached pagination.
- Simple enough for Android to render without WebView.
- Expressive enough for longform reading.
- Safe by construction.
- Friendly to articles and EPUB chapters.

## Article Envelope

```json
{
  "schema_version": 1,
  "id": "post_01HX...",
  "source_id": "feed_01HX...",
  "source_title": "Example Feed",
  "title": "Example Article",
  "subtitle": "Optional subtitle",
  "author": "Author Name",
  "canonical_url": "https://example.com/article",
  "published_at": "2026-05-24T12:00:00Z",
  "updated_at": "2026-05-24T12:00:00Z",
  "word_count": 2034,
  "reading_time_minutes": 10,
  "content_hash": "sha256:...",
  "blocks": [
    ["h1", "Example Article"],
    ["p", "First paragraph..."]
  ]
}
```

## Block Format

Use a compact tuple-like array format:

```json
["p", "Paragraph text"]
```

This is smaller than verbose AST JSON and easier for low-memory Android parsing.

## Allowed Blocks

### Heading

```json
["h1", "Title"]
["h2", "Section"]
["h3", "Subsection"]
```

### Paragraph

```json
["p", "Paragraph text"]
```

### Blockquote

```json
["blockquote", "Quoted text"]
```

### Lists

```json
["ul", ["Item one", "Item two"]]
["ol", ["First", "Second"]]
```

### Rule

```json
["hr"]
```

### Preformatted

```json
["pre", "code or preformatted text"]
```

## Optional Later Blocks

Add only when needed:

- `image`
- `caption`
- `table`
- `footnote`
- `aside`
- `code`
- `math`

Images should be optional and never block article reading.

## Inline Formatting

Avoid complex inline styling in v1.

Allowed v1 behavior:

- Preserve text.
- Preserve paragraph boundaries.
- Preserve list structure.
- Preserve headings.
- Preserve blockquotes.

Defer:

- Bold/italic spans.
- Inline links.
- Superscript/subscript.
- Rich footnotes.

If inline links are needed, use a separate optional field later:

```json
["p", "A paragraph with a link.", {"links": [{"text": "link", "url": "https://example.com"}]}]
```

## Sanitization Rules

Remove:

- `script`
- `style`
- `iframe`
- `form`
- `input`
- `button`
- `svg`
- tracking pixels
- comments
- inline event handlers
- unknown embeds
- social widgets
- newsletter signup boxes
- related-post modules

Current backend extractor:

- Fetches linked article HTML during feed sync when a canonical URL is available.
- Extracts from `article`, `main`, `[role="main"]`, or `body`, in that order.
- Emits `h1`, `h2`, `h3`, `p`, `blockquote`, `pre`, `ul`, `ol`, and `hr` blocks.
- Falls back to feed summary text when article fetch or extraction fails.

Normalize:

- Whitespace.
- Unicode smart punctuation only if already present in source text.
- Repeated blank lines.
- Nested list depth.
- Heading levels.

## Payload Target

A 2,000-word article should serialize under 25 KB excluding images.

Ways to hit this:

- Use compact blocks.
- Do not include raw HTML.
- Do not include duplicate plain text unless needed by a specific endpoint.
- Strip layout metadata.
- Store metadata once.

## EPUB Compatibility

EPUB chapters can be transformed into the same block model:

- EPUB spine item becomes a chapter.
- XHTML headings map to heading blocks.
- Paragraphs map to `p`.
- Lists map to `ul` or `ol`.
- Images are optional.

This lets the Android reader use one pagination/rendering engine for articles and EPUB books.

## Versioning

Every content payload must include `schema_version`.

Breaking changes require:

- New schema version.
- Migration or compatibility layer.
- Documentation update.
