package com.einksync.reader.reader

import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

object SemanticPageBuilder {
    private const val TARGET_PAGE_CHARS = 1_800

    fun buildPages(
        postId: String,
        title: String,
        semanticJson: String,
        fallbackPlainText: String,
        resumePageIndex: Int,
        resumeSemanticAnchor: String? = null,
        resumeSemanticOffset: Int? = null,
    ): List<ReaderPage> {
        val blocks = parseBlocks(semanticJson)
        val pageSpecs = if (blocks.isNotEmpty()) {
            paginateBlocks(blocks)
        } else {
            paginateFallback(fallbackPlainText)
        }.ifEmpty {
            listOf(PageSpec(body = title, textStartOffset = 0, textEndOffset = title.length))
        }

        val semanticResumeIndex = if (!resumeSemanticAnchor.isNullOrBlank()) {
            pageSpecs.indexOfFirst { spec ->
                spec.segments.any { segment ->
                    segment.anchor == resumeSemanticAnchor &&
                        (resumeSemanticOffset == null || resumeSemanticOffset in segment.startOffset..segment.endOffset)
                }
            }.takeIf { it >= 0 }
        } else {
            null
        }
        val safeResumeIndex = (semanticResumeIndex ?: resumePageIndex.coerceIn(0, pageSpecs.lastIndex))
            .coerceIn(0, pageSpecs.lastIndex)

        return pageSpecs.mapIndexed { index, spec ->
            ReaderPage(
                postId = postId,
                title = title,
                body = spec.body,
                pageIndex = index,
                pageCount = pageSpecs.size,
                isResumePage = index == safeResumeIndex,
                textStartOffset = spec.textStartOffset,
                textEndOffset = spec.textEndOffset,
                semanticAnchor = spec.segments.firstOrNull()?.anchor,
                semanticOffset = spec.segments.firstOrNull()?.startOffset,
                resumeSemanticAnchor = resumeSemanticAnchor,
                resumeSemanticOffset = resumeSemanticOffset,
            )
        }
    }

    private fun parseBlocks(semanticJson: String): List<SemanticBlock> {
        return try {
            val blocks = JSONObject(semanticJson).optJSONArray("blocks") ?: return emptyList()
            val parsed = mutableListOf<SemanticBlock>()
            for (index in 0 until blocks.length()) {
                val block = blocks.optJSONArray(index) ?: continue
                val type = block.optString(0)
                val text = blockText(block)
                if (text.isNotBlank()) {
                    parsed.add(SemanticBlock(anchor = blockAnchor(type, text), text = text))
                }
            }
            parsed
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun blockText(block: JSONArray): String {
        val type = block.optString(0)
        val value = block.opt(1)
        return when (type) {
            "h1", "h2", "h3" -> value?.toString()?.trim().orEmpty()
            "p", "blockquote", "pre" -> value?.toString()?.trim().orEmpty()
            "ul" -> listText(value, ordered = false)
            "ol" -> listText(value, ordered = true)
            "hr" -> "-----"
            else -> value?.toString()?.trim().orEmpty()
        }
    }

    private fun listText(value: Any?, ordered: Boolean): String {
        val items = value as? JSONArray ?: return ""
        return buildString {
            for (index in 0 until items.length()) {
                val item = items.optString(index).trim()
                if (item.isBlank()) continue
                if (isNotEmpty()) append('\n')
                append(if (ordered) "${index + 1}. " else "- ")
                append(item)
            }
        }
    }

    private fun paginateBlocks(blocks: List<SemanticBlock>): List<PageSpec> {
        val pages = mutableListOf<PageSpec>()
        val current = StringBuilder()
        val currentSegments = mutableListOf<PageSegment>()
        var runningTextOffset = 0

        fun flushCurrent() {
            if (current.isNotBlank()) {
                pages.add(
                    PageSpec(
                        body = current.toString(),
                        textStartOffset = currentSegments.firstOrNull()?.absoluteTextStart ?: runningTextOffset,
                        textEndOffset = currentSegments.lastOrNull()?.absoluteTextEnd ?: runningTextOffset,
                        segments = currentSegments.toList(),
                    ),
                )
                current.clear()
                currentSegments.clear()
            }
        }

        for (block in blocks) {
            val chunks = splitOversizedBlock(block.text)
            var blockOffset = 0
            chunks.forEach { chunk ->
                if (current.isNotEmpty() && current.length + chunk.length + 2 > TARGET_PAGE_CHARS) {
                    flushCurrent()
                }
                if (current.isNotEmpty()) {
                    current.append("\n\n")
                    runningTextOffset += 2
                }
                val chunkStart = runningTextOffset
                current.append(chunk)
                runningTextOffset += chunk.length
                currentSegments.add(
                    PageSegment(
                        anchor = block.anchor,
                        startOffset = blockOffset,
                        endOffset = blockOffset + chunk.length,
                        absoluteTextStart = chunkStart,
                        absoluteTextEnd = runningTextOffset,
                    ),
                )
                blockOffset += chunk.length
            }
        }
        flushCurrent()
        return pages
    }

    private fun paginateFallback(fallbackPlainText: String): List<PageSpec> {
        var runningTextOffset = 0
        return fallbackPlainText.split("\n---page---\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { body ->
                val start = runningTextOffset
                val end = start + body.length
                runningTextOffset = end
                PageSpec(body = body, textStartOffset = start, textEndOffset = end)
            }
    }

    private fun splitOversizedBlock(block: String): List<String> {
        if (block.length <= TARGET_PAGE_CHARS) return listOf(block)
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (word in block.split(Regex("\\s+"))) {
            if (word.isBlank()) continue
            if (word.length > TARGET_PAGE_CHARS) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString())
                    current.clear()
                }
                chunks.addAll(word.chunked(TARGET_PAGE_CHARS))
                continue
            }
            val separatorLength = if (current.isEmpty()) 0 else 1
            if (current.isNotEmpty() && current.length + separatorLength + word.length > TARGET_PAGE_CHARS) {
                chunks.add(current.toString())
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
        }
        if (current.isNotBlank()) chunks.add(current.toString())
        return chunks
    }

    private fun blockAnchor(type: String, text: String): String {
        val normalized = text.trim().replace(Regex("\\s+"), " ")
        val input = "$type:$normalized"
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.take(8).joinToString("") { byte -> "%02x".format(byte) }
    }

    private data class SemanticBlock(val anchor: String, val text: String)

    private data class PageSpec(
        val body: String,
        val textStartOffset: Int,
        val textEndOffset: Int,
        val segments: List<PageSegment> = emptyList(),
    )

    private data class PageSegment(
        val anchor: String,
        val startOffset: Int,
        val endOffset: Int,
        val absoluteTextStart: Int,
        val absoluteTextEnd: Int,
    )
}
