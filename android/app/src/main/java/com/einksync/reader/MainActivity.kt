package com.einksync.reader

import android.app.Activity
import android.os.Bundle
import com.einksync.reader.reader.GenericRefreshController
import com.einksync.reader.reader.ReaderPage
import com.einksync.reader.reader.ReaderView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setWindowAnimations(0)

        val readerView = ReaderView(
            context = this,
            refreshController = GenericRefreshController(fullRefreshEveryTurns = 8),
        )
        readerView.setPages(samplePages())

        setContentView(readerView)
        overridePendingTransition(0, 0)
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    private fun samplePages(): List<ReaderPage> {
        return listOf(
            ReaderPage(
                title = "E-Ink Sync",
                body = """
                    Native Android reader scaffold.

                    This page is intentionally boring: pure black text, pure white background, hard borders, and no animations. Tap the right side for next page and the left side for previous page.

                    The real client will replace this sample content with cached semantic JSON from the backend.
                """.trimIndent(),
            ),
            ReaderPage(
                title = "Reader Rules",
                body = """
                    No WebView.

                    No smooth scrolling.

                    No fade, page curl, shimmer, spinner, or animated reader transition.

                    Page turns must become a cheap page index swap after pagination boundaries are cached.
                """.trimIndent(),
            ),
        )
    }
}
