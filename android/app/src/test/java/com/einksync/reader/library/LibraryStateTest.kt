package com.einksync.reader.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LibraryStateTest {
    @Test
    fun hidesLocalSeedAndGroupsByProgressState() {
        val seed = item("seed", isLocalSeed = true)
        val inProgress = item("progress", isLocalSeed = false, progress = 50)
        val unread = item("unread", isLocalSeed = false, progress = 0)
        val read = item("read", isLocalSeed = false, progress = 100, isRead = true)

        val state = LibraryState(
            allArticles = listOf(seed, inProgress, unread, read),
            isSyncing = true,
            status = "Syncing…",
        )

        assertEquals(listOf(inProgress), state.continueReading)
        assertEquals(listOf(unread), state.unreadArticles)
        assertEquals(listOf(read), state.readArticles)
        assertEquals("Syncing…", state.primaryActionLabel)
        assertFalse(state.headerLine.contains("seed"))
    }

    @Test
    fun headerLineShowsUnreadCount() {
        val state = LibraryState(
            allArticles = listOf(
                item("a", progress = 0),
                item("b", progress = 0),
                item("c", progress = 100, isRead = true),
            ),
            isSyncing = false,
            status = "ok",
        )
        assertEquals("3 articles · 2 unread", state.headerLine)
    }

    private fun item(
        id: String,
        isLocalSeed: Boolean = false,
        progress: Int = 0,
        isRead: Boolean = false,
    ): ArticleListItem {
        return ArticleListItem(
            postId = id,
            title = id,
            feedTitle = "Feed",
            author = null,
            progressPercent = progress,
            isRead = isRead,
            isFavorite = false,
            hasContent = true,
            updatedAt = "2026-06-29T00:00:00Z",
            isLocalSeed = isLocalSeed,
            readingTimeMinutes = 5,
        )
    }
}
