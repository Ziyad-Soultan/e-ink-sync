package com.einksync.reader.debug

data class ReaderDebugStatus(
    val databaseVersion: Int,
    val feedCount: Int,
    val postCount: Int,
    val contentCount: Int,
    val readerPageCount: Int,
    val pagePositionCount: Int,
    val pendingStateCount: Int,
    val hasSyncCursor: Boolean,
    val currentTitle: String?,
    val currentProgressPercent: Double?,
    val currentPositionRef: String?,
    val syncStatus: String?,
) {
    fun toDisplayText(): String {
        return buildString {
            appendLine("Debug Status")
            appendLine("DB v$databaseVersion")
            appendLine()
            appendLine(syncStatus ?: "Sync status: not run yet")
            appendLine()
            appendLine("Feeds: $feedCount")
            appendLine("Posts: $postCount")
            appendLine("Content bodies: $contentCount")
            appendLine("Reader pages: $readerPageCount")
            appendLine("Page positions: $pagePositionCount")
            appendLine("Pending states: $pendingStateCount")
            appendLine("Sync cursor: ${if (hasSyncCursor) "yes" else "no"}")
            appendLine()
            appendLine("Current: ${currentTitle ?: "none"}")
            appendLine("Progress: ${currentProgressPercent?.let { "%.1f%%".format(it) } ?: "n/a"}")
            appendLine("Position ref:")
            appendLine(currentPositionRef ?: "n/a")
        }.trimEnd()
    }
}
