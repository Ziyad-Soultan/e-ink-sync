package com.einksync.reader.reader

data class ReaderPage(
    val postId: String,
    val title: String,
    val body: String,
    val pageIndex: Int = 0,
    val pageCount: Int = 1,
    val isResumePage: Boolean = false,
    val resumePageIndex: Int? = null,
    val layoutSignature: String? = null,
    val textStartOffset: Int = 0,
    val textEndOffset: Int = body.length,
    val resumeTextOffset: Int? = null,
    val semanticAnchor: String? = null,
    val semanticOffset: Int? = null,
    val resumeSemanticAnchor: String? = null,
    val resumeSemanticOffset: Int? = null,
)
