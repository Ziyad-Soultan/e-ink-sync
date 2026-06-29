package com.einksync.reader.reader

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
    ): List<ReaderPage> {
        val blocks = parseBlocks(semanticJson)
        val pageBodies = if (blocks.isNotEmpty()) {
            paginateBlocks(blocks)
        } else {
            fallbackPlainText.split("\n---page---\n").map { it.trim() }.filter { it.isNotBlank() }
        }.ifEmpty {
            listOf(title)
        }

        val safeResumeIndex = resumePageIndex.coerceIn(0, pageBodies.lastIndex)
        return pageBodies.mapIndexed { index, body ->
            ReaderPage(
                postId = postId,
                title = title,
                body = body,
                pageIndex = index,
                pageCount = pageBodies.size,
                isResumePage = index == safeResumeIndex,
            )
        }
    }

    private fun parseBlocks(semanticJson: String): List<String> {
        return try {
            val blocks = JSONObject(semanticJson).optJSONArray("blocks") ?: return emptyList()
            val parsed = mutableListOf<String>()
            for (index in 0 until blocks.length()) {
                val block = blocks.optJSONArray(index) ?: continue
                val text = blockText(block)
                if (text.isNotBlank()) {
                    parsed.add(text)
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
                if (item.isBlank()) {
                    continue
                }
                if (isNotEmpty()) {
                    append('\n')
                }
                append(if (ordered) "${index + 1}. " else "- ")
                append(item)
            }
        }
    }

    private fun paginateBlocks(blocks: List<String>): List<String> {
        val pages = mutableListOf<String>()
        val current = StringBuilder()

        for (block in blocks) {
            for (chunk in splitOversizedBlock(block)) {
                if (current.isNotEmpty() && current.length + chunk.length + 2 > TARGET_PAGE_CHARS) {
                    pages.add(current.toString())
                    current.clear()
                }
                if (current.isNotEmpty()) {
                    current.append("\n\n")
                }
                current.append(chunk)
            }
        }

        if (current.isNotBlank()) {
            pages.add(current.toString())
        }

        return pages
    }

    private fun splitOversizedBlock(block: String): List<String> {
        if (block.length <= TARGET_PAGE_CHARS) {
            return listOf(block)
        }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (word in block.split(Regex("\\s+"))) {
            if (word.isBlank()) {
                continue
            }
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
            if (current.isNotEmpty()) {
                current.append(' ')
            }
            current.append(word)
        }
        if (current.isNotBlank()) {
            chunks.add(current.toString())
        }
        return chunks
    }
}
