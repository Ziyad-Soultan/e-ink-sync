package com.einksync.reader.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import com.einksync.reader.R
import kotlin.math.max

class ReaderView(
    context: Context,
    private val refreshController: GenericRefreshController,
    private val onPageChanged: (ReaderPage) -> Unit = {},
) : View(context) {
    private val marginPx = resources.getDimensionPixelSize(R.dimen.reader_margin)
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = resources.getDimension(R.dimen.reader_text_size) * 1.25f
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
    }
    private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = resources.getDimension(R.dimen.reader_text_size)
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL)
    }
    private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = resources.getDimension(R.dimen.reader_footer_text_size)
        typeface = android.graphics.Typeface.MONOSPACE
    }
    private val borderPaint = Paint().apply {
        color = Color.BLACK
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    private var sourcePages: List<ReaderPage> = emptyList()
    private var pages: List<ReaderPage> = emptyList()
    private var pageIndex: Int = 0
    private var lastTurnDurationMs: Double = 0.0

    init {
        setBackgroundColor(Color.WHITE)
        isClickable = true
        isFocusable = true
    }

    fun setPages(nextPages: List<ReaderPage>) {
        sourcePages = nextPages
        repaginateForCurrentSize()
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width != oldWidth || height != oldHeight) {
            repaginateForCurrentSize()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)
        canvas.drawRect(0f, 0f, width.toFloat() - 1f, height.toFloat() - 1f, borderPaint)

        val page = pages.getOrNull(pageIndex) ?: return
        val contentWidth = max(1, width - marginPx * 2)

        canvas.save()
        canvas.translate(marginPx.toFloat(), marginPx.toFloat())
        val titleLayout = buildLayout(page.title, titlePaint, contentWidth)
        titleLayout.draw(canvas)
        canvas.translate(0f, titleLayout.height + marginPx * 0.75f)
        buildLayout(page.body, bodyPaint, contentWidth).draw(canvas)
        canvas.restore()

        val footer = "${pageIndex + 1}/${pages.size}  ${"%.2f".format(lastTurnDurationMs)}ms"
        canvas.drawText(footer, marginPx.toFloat(), height - marginPx * 0.75f, footerPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP || pages.isEmpty()) {
            return true
        }

        val startedAt = SystemClock.elapsedRealtimeNanos()
        val nextIndex = if (event.x < width / 2f) {
            max(0, pageIndex - 1)
        } else {
            minOf(pages.lastIndex, pageIndex + 1)
        }

        if (nextIndex != pageIndex) {
            pageIndex = nextIndex
            refreshController.recordPageTurn(this)
            val currentPage = pages[pageIndex]
            post { onPageChanged(currentPage) }
        }

        lastTurnDurationMs = (SystemClock.elapsedRealtimeNanos() - startedAt) / 1_000_000.0
        return true
    }

    private fun repaginateForCurrentSize() {
        if (sourcePages.isEmpty()) {
            pages = emptyList()
            pageIndex = 0
            return
        }

        pages = if (width > 0 && height > 0) {
            val contentWidth = max(1, width - marginPx * 2)
            val titleHeight = buildLayout(sourcePages.first().title, titlePaint, contentWidth).height
            val bodyHeight = max(
                1,
                height - (marginPx * 2) - titleHeight - (marginPx * 2),
            )
            MeasuredPagePaginator.paginate(
                sourcePages = sourcePages,
                maxBodyHeightPx = bodyHeight,
                layoutSignature = measuredLayoutSignature(contentWidth, bodyHeight),
                measurer = StaticLayoutMeasuredText(bodyPaint, contentWidth),
            )
        } else {
            sourcePages
        }

        val resumeIndex = pages.indexOfFirst { it.isResumePage }
        pageIndex = if (resumeIndex >= 0) resumeIndex else pageIndex.coerceIn(0, pages.lastIndex)
    }

    private fun measuredLayoutSignature(contentWidth: Int, bodyHeight: Int): String {
        return "staticlayout:v1:w=$contentWidth:h=$bodyHeight:text=${bodyPaint.textSize}"
    }

    private fun buildLayout(text: String, paint: TextPaint, contentWidth: Int): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(false)
            .build()
    }
}
