package com.einksync.reader.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LibraryStateTest {
    @Test
    fun hidesLocalSeedWhenRealArticlesExistAndLocksPrimaryActionWhileSyncing() {
        val seed = item("seed", isLocalSeed = true)
        val real = item("real", isLocalSeed = false)

        val state = LibraryState(
            allArticles = listOf(seed, real),
            isSyncing = true,
            status = "Syncing…",
        )

        assertEquals(listOf(real), state.visibleArticles)
        assertEquals("Syncing…", state.primaryActionLabel)
        assertFalse(state.headerLine.contains("2 articles"))
    }

    private fun item(id: String, isLocalSeed: Boolean): ArticleListItem {
        return ArticleListItem(
            postId = id,
            title = id,
            feedTitle = "Feed",
            author = null,
            progressPercent = 0,
            isRead = false,
            isFavorite = false,
            hasContent = true,
            updatedAt = "2026-06-29T00:00:00Z",
            isLocalSeed = isLocalSeed,
        )
    }
}
