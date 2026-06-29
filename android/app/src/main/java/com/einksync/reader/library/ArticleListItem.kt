package com.einksync.reader.library

data class ArticleListItem(
    val postId: String,
    val title: String,
    val feedTitle: String,
    val author: String?,
    val progressPercent: Int,
    val isRead: Boolean,
    val isFavorite: Boolean,
    val hasContent: Boolean,
    val updatedAt: String,
    val isLocalSeed: Boolean = false,
) {
    fun summaryLine(): String {
        val flags = buildList {
            if (isFavorite) add("starred")
            add(if (isRead) "read" else "unread")
            add("$progressPercent%")
            if (!hasContent) add("metadata only")
        }.joinToString(" · ")
        val byline = author?.takeIf { it.isNotBlank() }?.let { " / $it" }.orEmpty()
        return "$feedTitle$byline · $flags"
    }
}
