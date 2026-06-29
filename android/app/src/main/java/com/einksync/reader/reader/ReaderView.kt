package com.einksync.reader.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import com.einksync.reader.R
import com.einksync.reader.config.ReaderSettings
import com.einksync.reader.ui.EinkTheme
import kotlin.math.max

class ReaderView(
    context: Context,
    private val refreshController: GenericRefreshController,
    private val onPageChanged: (ReaderPage) -> Unit = {},
    private val onExitRequested: () -> Unit = {},
    private val settings: ReaderSettings = ReaderSettings(),
) : View(context) {
    private val marginPx = (settings.marginDp() * resources.displayMetrics.density).toInt().coerceAtLeast(12)
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = EinkTheme.Ink
        textSize = settings.textSizeSp(20f) * 1.25f
        typeface = EinkTheme.DisplayFace
    }
    private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = EinkTheme.Ink
        textSize = settings.textSizeSp(20f)
        typeface = EinkTheme.BodyFace
    }
    private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = EinkTheme.Ink
        textSize = resources.getDimension(R.dimen.reader_footer_text_size)
        typeface = EinkTheme.MonoFace
    }
    private val borderPaint = Paint().apply {
        color = EinkTheme.Ink
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    private var sourcePages: List<ReaderPage> = emptyList()
    private var pages: List<ReaderPage> = emptyList()
    private var pageIndex: Int = 0
    private var lastTurnDurationMs: Double = 0.0

    init {
        setBackgroundColor(EinkTheme.Paper)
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
        canvas.drawColor(EinkTheme.Paper)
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

        val footer = "‹ Library        ${pageIndex + 1}/${pages.size}        ${"%.1f".format(lastTurnDurationMs)}ms"
        canvas.drawText(footer, marginPx.toFloat(), height - marginPx * 0.75f, footerPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP || pages.isEmpty()) {
            return true
        }

        if (event.y > height - marginPx * 2.2f || event.y < marginPx * 1.8f) {
            onExitRequested()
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
            .setLineSpacing(0f, settings.lineSpacingMultiplier)
            .setIncludePad(false)
            .build()
    }
}
