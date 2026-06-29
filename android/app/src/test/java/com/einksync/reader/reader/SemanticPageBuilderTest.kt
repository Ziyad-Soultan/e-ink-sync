package com.einksync.reader.reader

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticPageBuilderTest {
    @Test
    fun longSingleParagraphIsSplitAcrossStaticPages() {
        val longParagraph = List(420) { "word" }.joinToString(" ")
        val semanticJson = JSONObject()
            .put("schema_version", 1)
            .put("blocks", JSONArray().put(JSONArray().put("p").put(longParagraph)))
            .toString()

        val pages = SemanticPageBuilder.buildPages(
            postId = "post_1",
            title = "Long paragraph",
            semanticJson = semanticJson,
            fallbackPlainText = "",
            resumePageIndex = 0,
        )

        assertTrue(
            "expected long paragraph to be split, got ${pages.size}: ${pages.map { it.body.length }}",
            pages.size > 1,
        )
        assertTrue(
            "all generated page bodies should stay within the character budget",
            pages.all { it.body.length <= 1_800 },
        )
        assertEquals(pages.size, pages.first().pageCount)
    }
}
