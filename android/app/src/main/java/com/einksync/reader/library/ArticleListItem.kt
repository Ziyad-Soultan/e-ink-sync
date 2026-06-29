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
    val readingTimeMinutes: Int = 0,
) {
    val isInProgress: Boolean
        get() = progressPercent > 0 && progressPercent < 100

    val readingTimeLabel: String
        get() = when {
            readingTimeMinutes <= 0 -> ""
            readingTimeMinutes == 1 -> "1 min"
            else -> "$readingTimeMinutes min"
        }

    fun summaryLine(): String {
        val flags = buildList {
            add(if (isRead) "read" else "unread")
            if (readingTimeMinutes > 0) add(readingTimeLabel)
            if (!hasContent) add("metadata only")
        }.joinToString(" \u00b7 ")
        val byline = author?.takeIf { it.isNotBlank() }?.let { " / $it" }.orEmpty()
        return "$feedTitle$byline \u00b7 $flags"
    }
}
