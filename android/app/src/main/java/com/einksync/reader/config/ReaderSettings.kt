package com.einksync.reader.config

import android.content.Context

data class ReaderSettings(
    val fontSizeStep: Int = 0,
    val marginPreset: MarginPreset = MarginPreset.MEDIUM,
    val lineSpacingMultiplier: Float = 1.0f,
) {
    fun textSizeSp(base: Float): Float {
        return (base + fontSizeStep * 2f).coerceIn(14f, 32f)
    }

    fun marginDp(): Int {
        return when (marginPreset) {
            MarginPreset.NARROW -> 20
            MarginPreset.MEDIUM -> 34
            MarginPreset.WIDE -> 48
        }
    }

    enum class MarginPreset {
        NARROW, MEDIUM, WIDE,
    }
}

class ReaderSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReaderSettings {
        return ReaderSettings(
            fontSizeStep = prefs.getInt(KEY_FONT_STEP, 0),
            marginPreset = ReaderSettings.MarginPreset.entries.getOrElse(prefs.getInt(KEY_MARGIN, 1)) { ReaderSettings.MarginPreset.MEDIUM },
            lineSpacingMultiplier = prefs.getFloat(KEY_LINE_SPACING, 1.0f),
        )
    }

    fun save(settings: ReaderSettings) {
        prefs.edit()
            .putInt(KEY_FONT_STEP, settings.fontSizeStep)
            .putInt(KEY_MARGIN, settings.marginPreset.ordinal)
            .putFloat(KEY_LINE_SPACING, settings.lineSpacingMultiplier)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "reader_settings"
        const val KEY_FONT_STEP = "font_size_step"
        const val KEY_MARGIN = "margin_preset"
        const val KEY_LINE_SPACING = "line_spacing"
    }
}
