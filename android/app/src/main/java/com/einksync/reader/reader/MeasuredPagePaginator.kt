package com.einksync.reader.reader

interface MeasuredText {
    fun fitEnd(text: String, maxHeightPx: Int): Int
}

object MeasuredPagePaginator {
    fun paginate(
        sourcePages: List<ReaderPage>,
        maxBodyHeightPx: Int,
        layoutSignature: String? = null,
        measurer: MeasuredText,
    ): List<ReaderPage> {
        if (sourcePages.isEmpty() || maxBodyHeightPx <= 0) {
            return sourcePages
        }

        val savedMeasuredResumeIndex = sourcePages.firstNotNullOfOrNull { source ->
            val savedPageIndex = source.resumePageIndex ?: source.pageIndex
            if (source.isResumePage && source.layoutSignature == layoutSignature && layoutSignature != null) {
                savedPageIndex
            } else {
                null
            }
        }
        var runningPageIndex = 0

        val chunks = mutableListOf<MeasuredChunk>()
        for (source in sourcePages) {
            val bodyChunks = splitBody(source.body, maxBodyHeightPx, measurer).ifEmpty { listOf(source.body) }
            bodyChunks.forEachIndexed { index, body ->
                chunks.add(
                    MeasuredChunk(
                        source = source,
                        body = body,
                        isResumeChunk = if (savedMeasuredResumeIndex != null) {
                            runningPageIndex == savedMeasuredResumeIndex
                        } else {
                            source.isResumePage && index == 0
                        },
                    ),
                )
                runningPageIndex += 1
            }
        }

        return chunks.mapIndexed { index, chunk ->
            chunk.source.copy(
                body = chunk.body,
                pageIndex = index,
                pageCount = chunks.size,
                isResumePage = chunk.isResumeChunk,
                resumePageIndex = if (chunk.isResumeChunk) index else null,
                layoutSignature = layoutSignature,
            )
        }
    }

    private fun splitBody(body: String, maxBodyHeightPx: Int, measurer: MeasuredText): List<String> {
        val remaining = body.trim()
        if (remaining.isBlank()) {
            return listOf("")
        }

        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < remaining.length) {
            val nextText = remaining.substring(cursor).trimStart()
            if (nextText.isBlank()) {
                break
            }
            val consumedLeading = remaining.substring(cursor).length - nextText.length
            cursor += consumedLeading

            val measuredEnd = measurer.fitEnd(nextText, maxBodyHeightPx).coerceIn(1, nextText.length)
            val splitEnd = chooseSplitEnd(nextText, measuredEnd)
            chunks.add(nextText.substring(0, splitEnd).trim())
            cursor += splitEnd
        }
        return chunks.filter { it.isNotBlank() }
    }

    private fun chooseSplitEnd(text: String, measuredEnd: Int): Int {
        if (measuredEnd >= text.length) {
            return text.length
        }

        val boundary = text.lastIndexOfAny(charArrayOf(' ', '\n', '\t'), startIndex = measuredEnd - 1)
        return if (boundary > 0) boundary else measuredEnd
    }

    private data class MeasuredChunk(
        val source: ReaderPage,
        val body: String,
        val isResumeChunk: Boolean,
    )
}
