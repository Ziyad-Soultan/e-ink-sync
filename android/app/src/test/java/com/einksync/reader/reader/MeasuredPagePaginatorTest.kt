package com.einksync.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuredPagePaginatorTest {
    @Test
    fun splitsReaderPagesUsingMeasuredFitInsteadOfCharacterBudget() {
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
            measurer = FakeMeasuredText(maxCharsPerLine = 12, lineHeightPx = 10),
        )

        assertTrue("expected measured pagination to split body", pages.size > 1)
        assertEquals(pages.indices.toList(), pages.map { it.pageIndex })
        assertTrue(pages.all { it.pageCount == pages.size })
        assertTrue(pages.first().isResumePage)
        assertTrue(pages.drop(1).none { it.isResumePage })
        assertEquals(source.postId, pages.first().postId)
        assertEquals(source.title, pages.first().title)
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
