package com.einksync.reader.library

class LibraryState(
    val allArticles: List<ArticleListItem>,
    val isSyncing: Boolean,
    val status: String,
) {
    val visibleArticles: List<ArticleListItem> = if (allArticles.any { !it.isLocalSeed }) {
        allArticles.filterNot { it.isLocalSeed }
    } else {
        allArticles
    }

    val continueReading: List<ArticleListItem> =
        visibleArticles.filter { it.isInProgress }.sortedByDescending { it.updatedAt }

    val unreadArticles: List<ArticleListItem> =
        visibleArticles.filterNot { it.isRead }.filterNot { it.isInProgress }
            .sortedByDescending { it.updatedAt }

    val readArticles: List<ArticleListItem> =
        visibleArticles.filter { it.isRead }.sortedByDescending { it.updatedAt }

    val primaryActionLabel: String = if (isSyncing) "Syncing\u2026" else "Sync Now"

    val headerLine: String = when {
        isSyncing -> "Pulling the latest cache."
        visibleArticles.isEmpty() -> "No cached articles yet. Sync when the backend is reachable."
        else -> {
            val unread = unreadArticles.size + continueReading.size
            "${visibleArticles.size} articles \u00b7 $unread unread"
        }
    }
}
