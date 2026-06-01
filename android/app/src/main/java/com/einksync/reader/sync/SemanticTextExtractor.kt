package com.einksync.reader.sync

import org.json.JSONArray
import org.json.JSONObject

object SemanticTextExtractor {
    fun plainText(post: JSONObject): String {
        val blocks = post.optJSONArray("blocks") ?: return post.optString("title", "Untitled")
        val parts = mutableListOf<String>()

        for (index in 0 until blocks.length()) {
            val block = blocks.optJSONArray(index) ?: continue
            val type = block.optString(0)
            val value = block.opt(1)
            val text = blockText(type, value)
            if (text.isNotBlank()) {
                parts.add(text)
            }
        }

        return parts.joinToString(separator = "\n\n").ifBlank {
            post.optString("title", "Untitled")
        }
    }

    private fun blockText(type: String, value: Any?): String {
        return when (value) {
            is JSONArray -> listText(type, value)
            null -> if (type == "hr") "-----" else ""
            else -> value.toString().trim()
        }
    }

    private fun listText(type: String, value: JSONArray): String {
        val ordered = type == "ol"
        return buildString {
            for (index in 0 until value.length()) {
                val item = value.optString(index).trim()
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
}
