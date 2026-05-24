# Books And Library

## Strategic Role

Books make E-Ink Sync feel like a personal reading library rather than just an RSS utility.

Long-term product promise:

> Articles, newsletters, feeds, and books in one calm e-ink library.

## Scope

Early book support should mean:

- DRM-free EPUB import.
- Reading progress.
- Chapter navigation.
- Same paginated reader engine as articles.
- OPDS catalog support.
- Calibre or Calibre-Web integration.

Not early scope:

- Kindle DRM.
- Kobo DRM.
- Bookstore purchases.
- Audiobooks.
- Complex PDF annotation.
- Cloud drive sync unless explicitly prioritized.

## EPUB First

EPUB is reflowable and can map into the same content block model as articles.

Recommended flow:

1. Import EPUB.
2. Read package metadata.
3. Walk spine.
4. Convert XHTML chapter content to semantic blocks.
5. Store book metadata and chapters locally.
6. Paginate chapters on Android.

## OPDS

OPDS support gives compatibility with existing ebook catalog tooling.

Useful integrations:

- Calibre.
- Calibre-Web.
- Public domain catalogs.
- Personal library catalogs.

OPDS 1.x is Atom-based. OPDS 2.0 is JSON-LD based and aligned with Readium Web Publication Manifest concepts.

## Calibre Strategy

Preferred path:

- Do not compete with Calibre as a library manager.
- Integrate with it.
- Let users manage book files and metadata in Calibre if they already do.
- Pull books via OPDS or a documented import directory.

## PDF Policy

PDF is deferred.

Reason:

- PDF is fixed-layout.
- Pagination and rendering are fundamentally different from reflowable articles and EPUB.
- Good PDF support requires zoom, pan, OCR, annotation, and page image/text-layer handling.

PDF can be revisited after:

- Article reading is stable.
- EPUB reading is stable.
- Android rendering and memory targets are understood.

## Highlights

Highlights are valuable but should come after core reading.

Minimal highlight model:

- `document_id`
- `document_type`
- `locator`
- `selected_text`
- `note`
- `created_at`
- `updated_at`

For EPUB, use a stable chapter and text locator. Avoid page-number-only highlights because pagination changes with display settings.

