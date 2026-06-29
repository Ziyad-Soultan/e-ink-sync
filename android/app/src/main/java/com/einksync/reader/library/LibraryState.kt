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

    val primaryActionLabel: String = if (isSyncing) "Syncing…" else "Sync Now"

    val headerLine: String = when {
        isSyncing -> "Pulling the latest cache. Don’t spam the button, this is not an elevator."
        visibleArticles.isEmpty() -> "No cached articles yet. Sync when the backend is reachable."
        visibleArticles.size == 1 -> "1 article cached."
        else -> "${visibleArticles.size} articles cached."
    }
}
