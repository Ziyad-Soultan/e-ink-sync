package com.einksync.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class MeasuredPagePaginatorCachedSourceResumeTest {
    @Test
    fun resumesTextOffsetAcrossCachedSourcePages() {
        val body = List(7) { sourceIndex ->
            List(360) { "w$sourceIndex" }.joinToString(" ").take(1800)
        }
        val sourcePages = body.mapIndexed { index, chunk ->
            val start = body.take(index).sumOf { it.length }
            ReaderPage(
                postId = "post_1",
                title = "Long",
                body = chunk,
                pageIndex = index,
                pageCount = body.size,
                isResumePage = index == 2,
                textStartOffset = start,
                textEndOffset = start + chunk.length,
                resumeTextOffset = 5395,
            )
        }

        val pages = MeasuredPagePaginator.paginate(
            sourcePages = sourcePages,
            maxBodyHeightPx = 20,
            layoutSignature = "layout-b",
            measurer = FakeMeasuredText(maxCharsPerLine = 12, lineHeightPx = 10),
        )

        val resume = pages.single { it.isResumePage }
        assertEquals(true, resume.textStartOffset <= 5395 && 5395 < resume.textEndOffset)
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
