package com.einksync.reader.reader

import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

class StaticLayoutMeasuredText(
    private val paint: TextPaint,
    private val widthPx: Int,
) : MeasuredText {
    override fun fitEnd(text: String, maxHeightPx: Int): Int {
        if (text.isBlank()) {
            return text.length
        }

        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(false)
            .build()

        if (layout.height <= maxHeightPx) {
            return text.length
        }

        for (lineIndex in 0 until layout.lineCount) {
            if (layout.getLineBottom(lineIndex) > maxHeightPx) {
                return if (lineIndex == 0) {
                    layout.getLineEnd(0).coerceAtLeast(1)
                } else {
                    layout.getLineEnd(lineIndex - 1).coerceAtLeast(1)
                }
            }
        }

        return text.length
    }
}
