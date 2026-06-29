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

        val resumeTextOffset = sourcePages.firstNotNullOfOrNull { it.resumeTextOffset }
        val savedMeasuredResumeIndex = sourcePages.firstNotNullOfOrNull { source ->
            val savedPageIndex = source.resumePageIndex ?: source.pageIndex
            if (resumeTextOffset == null && source.isResumePage && source.layoutSignature == layoutSignature && layoutSignature != null) {
                savedPageIndex
            } else {
                null
            }
        }

        val chunks = mutableListOf<MeasuredChunk>()
        var runningPageIndex = 0
        var fallbackSourceOffset = 0
        for (source in sourcePages) {
            val sourceStartOffset = if (source.textStartOffset != 0 || source.pageIndex == 0) {
                source.textStartOffset
            } else {
                fallbackSourceOffset
            }
            var localOffset = 0
            val bodyChunks = splitBody(source.body, maxBodyHeightPx, measurer).ifEmpty { listOf(source.body) }
            bodyChunks.forEachIndexed { index, body ->
                val chunkStart = sourceStartOffset + localOffset + leadingWhitespaceLength(source.body, localOffset)
                val chunkEnd = (chunkStart + body.length).coerceAtLeast(chunkStart)
                chunks.add(
                    MeasuredChunk(
                        source = source,
                        body = body,
                        textStartOffset = chunkStart,
                        textEndOffset = chunkEnd,
                        isResumeChunk = when {
                            resumeTextOffset != null -> resumeTextOffset in chunkStart until chunkEnd
                            savedMeasuredResumeIndex != null -> runningPageIndex == savedMeasuredResumeIndex
                            else -> source.isResumePage && index == 0
                        },
                    ),
                )
                localOffset = (chunkEnd - sourceStartOffset).coerceAtLeast(localOffset)
                runningPageIndex += 1
            }
            fallbackSourceOffset = sourceStartOffset + source.body.length
        }

        val normalizedChunks = ensureOneResumeChunk(chunks, resumeTextOffset)
        return normalizedChunks.mapIndexed { index, chunk ->
            chunk.source.copy(
                body = chunk.body,
                pageIndex = index,
                pageCount = normalizedChunks.size,
                isResumePage = chunk.isResumeChunk,
                resumePageIndex = if (chunk.isResumeChunk) index else null,
                layoutSignature = layoutSignature,
                textStartOffset = chunk.textStartOffset,
                textEndOffset = chunk.textEndOffset,
                resumeTextOffset = if (chunk.isResumeChunk) resumeTextOffset ?: chunk.textStartOffset else null,
                semanticOffset = chunk.source.semanticOffset?.let { it + (chunk.textStartOffset - chunk.source.textStartOffset).coerceAtLeast(0) },
                resumeSemanticAnchor = chunk.source.resumeSemanticAnchor,
                resumeSemanticOffset = chunk.source.resumeSemanticOffset,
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

    private fun leadingWhitespaceLength(text: String, startIndex: Int): Int {
        var index = startIndex.coerceIn(0, text.length)
        while (index < text.length && text[index].isWhitespace()) {
            index += 1
        }
        return index - startIndex.coerceIn(0, text.length)
    }

    private fun ensureOneResumeChunk(chunks: List<MeasuredChunk>, resumeTextOffset: Int?): List<MeasuredChunk> {
        if (chunks.isEmpty()) {
            return chunks
        }
        val firstResumeIndex = chunks.indexOfFirst { it.isResumeChunk }.let { foundIndex ->
            if (foundIndex >= 0) {
                foundIndex
            } else if (resumeTextOffset != null && resumeTextOffset >= chunks.last().textEndOffset) {
                chunks.lastIndex
            } else {
                0
            }
        }
        return chunks.mapIndexed { index, chunk ->
            chunk.copy(isResumeChunk = index == firstResumeIndex)
        }.let { normalized ->
            val resumes = normalized.withIndex().filter { it.value.isResumeChunk }
            if (resumes.size <= 1) normalized else normalized.mapIndexed { index, chunk -> chunk.copy(isResumeChunk = index == resumes.first().index) }
        }
    }

    private data class MeasuredChunk(
        val source: ReaderPage,
        val body: String,
        val textStartOffset: Int,
        val textEndOffset: Int,
        val isResumeChunk: Boolean,
    )
}
