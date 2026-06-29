package com.einksync.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuredPagePaginatorTextAnchorTest {
    @Test
    fun resumesNearestMeasuredPageFromSavedTextOffsetWhenLayoutChanges() {
        val source = ReaderPage(
            postId = "post_1",
            title = "Measured",
            body = "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu nu xi omicron pi",
            pageIndex = 0,
            pageCount = 1,
            isResumePage = true,
            resumeTextOffset = 32,
            layoutSignature = "old-layout",
        )

        val pages = MeasuredPagePaginator.paginate(
            sourcePages = listOf(source),
            maxBodyHeightPx = 20,
            layoutSignature = "new-layout",
            measurer = FakeMeasuredText(maxCharsPerLine = 12, lineHeightPx = 10),
        )

        val resumeIndex = pages.indexOfFirst { it.isResumePage }
        assertTrue("expected a resume page", resumeIndex >= 0)
        assertTrue(pages[resumeIndex].textStartOffset <= 32)
        assertTrue(32 < pages[resumeIndex].textEndOffset)
        assertEquals(32, pages[resumeIndex].resumeTextOffset)
        assertEquals("new-layout", pages[resumeIndex].layoutSignature)
    }

    @Test
    fun assignsStableTextOffsetsToMeasuredPages() {
        val source = ReaderPage(
            postId = "post_1",
            title = "Measured",
            body = "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu",
            pageIndex = 0,
            pageCount = 1,
            isResumePage = true,
        )

        val pages = MeasuredPagePaginator.paginate(
            sourcePages = listOf(source),
            maxBodyHeightPx = 20,
            layoutSignature = "layout-a",
            measurer = FakeMeasuredText(maxCharsPerLine = 12, lineHeightPx = 10),
        )

        assertEquals(0, pages.first().textStartOffset)
        assertTrue(pages.zipWithNext().all { (left, right) -> left.textEndOffset <= right.textStartOffset })
        assertTrue(pages.last().textEndOffset <= source.body.length)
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
