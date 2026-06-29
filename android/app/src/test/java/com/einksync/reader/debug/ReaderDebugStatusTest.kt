package com.einksync.reader.debug

import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderDebugStatusTest {
    @Test
    fun formatsLocalCacheAndProgressStateForReaderStatusPage() {
        val status = ReaderDebugStatus(
            databaseVersion = 6,
            feedCount = 2,
            postCount = 3,
            contentCount = 3,
            readerPageCount = 8,
            pagePositionCount = 1,
            pendingStateCount = 1,
            hasSyncCursor = true,
            currentTitle = "Long Emulator Pagination Smoke",
            currentProgressPercent = 50.0,
            currentPositionRef = "semantic:abc:offset:10:text:20:layout:staticlayout:v1:page:3",
            syncStatus = "Sync complete: 1 posts, 1 bodies, 1 state pushes.",
        )

        val text = status.toDisplayText()

        assertTrue(text.contains("DB v6"))
        assertTrue(text.contains("Feeds: 2"))
        assertTrue(text.contains("Posts: 3"))
        assertTrue(text.contains("Content bodies: 3"))
        assertTrue(text.contains("Reader pages: 8"))
        assertTrue(text.contains("Page positions: 1"))
        assertTrue(text.contains("Pending states: 1"))
        assertTrue(text.contains("Sync cursor: yes"))
        assertTrue(text.contains("Current: Long Emulator Pagination Smoke"))
        assertTrue(text.contains("Progress: 50.0%"))
        assertTrue(text.contains("semantic:abc"))
    }
}
