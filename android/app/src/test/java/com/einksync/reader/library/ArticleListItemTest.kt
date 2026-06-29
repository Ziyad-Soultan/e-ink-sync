package com.einksync.reader.library

import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleListItemTest {
    @Test
    fun summaryIncludesFeedAuthorProgressAndMetadataState() {
        val item = ArticleListItem(
            postId = "post-1",
            title = "A Saved Thing",
            feedTitle = "Saved Pages",
            author = "Astro",
            progressPercent = 42,
            isRead = false,
            isFavorite = true,
            hasContent = false,
            updatedAt = "2026-06-29T00:00:00Z",
            isLocalSeed = false,
        )

        assertEquals("Saved Pages / Astro · starred · unread · 42% · metadata only", item.summaryLine())
    }
}
