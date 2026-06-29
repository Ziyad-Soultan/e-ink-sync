package com.einksync.reader.reader

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticPageBuilderAnchorTest {
    @Test
    fun resumesBySemanticAnchorWhenEarlierContentShiftsTextOffset() {
        val longIntro = "i".repeat(1_800)
        val inserted = List(120) { "inserted" }.joinToString(" ")
        val target = "TARGET BLOCK: the place where the reader stopped before the article grew above it."
        val originalJson = semanticJson(
            longIntro,
            target,
            "Tail paragraph after the target.",
        )
        val originalPages = SemanticPageBuilder.buildPages(
            postId = "post_1",
            title = "Anchored",
            semanticJson = originalJson,
            fallbackPlainText = "",
            resumePageIndex = 0,
        )
        val originalTargetPage = originalPages.single { it.body.contains(target) }
        val anchor = originalTargetPage.semanticAnchor
        val anchorOffset = originalTargetPage.semanticOffset
        val originalTextStart = originalTargetPage.textStartOffset

        val changedJson = semanticJson(
            inserted,
            longIntro,
            target,
            "Tail paragraph after the target.",
        )

        val changedPages = SemanticPageBuilder.buildPages(
            postId = "post_1",
            title = "Anchored",
            semanticJson = changedJson,
            fallbackPlainText = "",
            resumePageIndex = 0,
            resumeSemanticAnchor = anchor,
            resumeSemanticOffset = anchorOffset,
        )

        val resumePage = changedPages.single { it.isResumePage }
        assertTrue(resumePage.body.contains(target))
        assertNotEquals(originalTextStart, resumePage.textStartOffset)
    }

    private fun semanticJson(vararg blocks: String): String {
        val jsonBlocks = JSONArray()
        blocks.forEach { text -> jsonBlocks.put(JSONArray().put("p").put(text)) }
        return JSONObject()
            .put("schema_version", 1)
            .put("blocks", jsonBlocks)
            .toString()
    }
}
