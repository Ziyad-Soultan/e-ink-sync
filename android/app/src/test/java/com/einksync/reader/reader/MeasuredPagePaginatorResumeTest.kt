package com.einksync.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuredPagePaginatorResumeTest {
    @Test
    fun resumesSavedMeasuredPageWhenLayoutSignatureMatches() {
        val source = ReaderPage(
            postId = "post_1",
            title = "Measured",
            body = "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu",
            pageIndex = 0,
            pageCount = 1,
            isResumePage = true,
            resumePageIndex = 2,
            layoutSignature = "layout-a",
        )

        val pages = MeasuredPagePaginator.paginate(
            sourcePages = listOf(source),
            maxBodyHeightPx = 20,
            layoutSignature = "layout-a",
            measurer = FakeMeasuredText(maxCharsPerLine = 12, lineHeightPx = 10),
        )

        assertTrue(pages.size > 2)
        assertEquals(2, pages.indexOfFirst { it.isResumePage })
        assertEquals("layout-a", pages[2].layoutSignature)
    }

    @Test
    fun fallsBackToFirstChunkWhenLayoutSignatureChanges() {
        val source = ReaderPage(
            postId = "post_1",
            title = "Measured",
            body = "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu",
            pageIndex = 0,
            pageCount = 1,
            isResumePage = true,
            resumePageIndex = 2,
            layoutSignature = "old-layout",
        )

        val pages = MeasuredPagePaginator.paginate(
            sourcePages = listOf(source),
            maxBodyHeightPx = 20,
            layoutSignature = "new-layout",
            measurer = FakeMeasuredText(maxCharsPerLine = 12, lineHeightPx = 10),
        )

        assertEquals(0, pages.indexOfFirst { it.isResumePage })
        assertEquals("new-layout", pages.first().layoutSignature)
    }

    private class FakeMeasuredText(
        private val maxCharsPerLine: Int,
        private val lineHeightPx: Int,
    ) : MeasuredText {
        override fun fitEnd(text: String, maxHeightPx: Int): Int {
            val maxLines = maxOf(1, maxHeightPx / lineHeightPx)
            val maxChars = maxCharsPerLine * maxLines
            return text.length.coerceAtMost(maxChars)
        }
    }
}
