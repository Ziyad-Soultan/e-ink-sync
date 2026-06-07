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
            if (current.isNotEmpty() && current.length + block.length + 2 > TARGET_PAGE_CHARS) {
                pages.add(current.toString())
                current.clear()
            }
            if (current.isNotEmpty()) {
                current.append("\n\n")
            }
            current.append(block)
        }

        if (current.isNotBlank()) {
            pages.add(current.toString())
        }

        return pages
    }
}
