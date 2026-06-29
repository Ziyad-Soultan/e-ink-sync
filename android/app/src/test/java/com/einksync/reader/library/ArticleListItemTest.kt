package com.einksync.reader.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleListItemTest {
    @Test
    fun summaryIncludesFeedAuthorReadingTimeAndState() {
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
            readingTimeMinutes = 5,
        )

        val expected = "Saved Pages / Astro · unread · 5 min · metadata only"
        assertEquals(expected, item.summaryLine())
    }

    @Test
    fun isInProgressTrueWhenProgressBetweenZeroAndHundred() {
        assertTrue(item(progress = 50).isInProgress)
        assertFalse(item(progress = 0).isInProgress)
        assertFalse(item(progress = 100).isInProgress)
    }

    @Test
    fun readingTimeLabelFormatsCorrectly() {
        assertEquals("", item(readingTime = 0).readingTimeLabel)
        assertEquals("1 min", item(readingTime = 1).readingTimeLabel)
        assertEquals("12 min", item(readingTime = 12).readingTimeLabel)
    }

    private fun item(progress: Int = 0, readingTime: Int = 0): ArticleListItem {
        return ArticleListItem(
            postId = "x",
            title = "x",
            feedTitle = "Feed",
            author = null,
            progressPercent = progress,
            isRead = progress >= 100,
            isFavorite = false,
            hasContent = true,
            updatedAt = "2026-06-29T00:00:00Z",
            readingTimeMinutes = readingTime,
        )
    }
}
