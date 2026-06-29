package com.einksync.reader.config

import com.einksync.reader.config.ReaderSettings.MarginPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSettingsTest {
    @Test
    fun fontSizeStepAdjustsTextSizeIn2spIncrementsFrom20() {
        val smaller = ReaderSettings(fontSizeStep = -2)
        val default = ReaderSettings(fontSizeStep = 0)
        val larger = ReaderSettings(fontSizeStep = 3)

        assertEquals(16f, smaller.textSizeSp(20f), 0.01f)
        assertEquals(20f, default.textSizeSp(20f), 0.01f)
        assertEquals(26f, larger.textSizeSp(20f), 0.01f)
    }

    @Test
    fun fontSizeClampsToSafeRange() {
        val huge = ReaderSettings(fontSizeStep = 100)
        val tiny = ReaderSettings(fontSizeStep = -100)
        assertTrue(huge.textSizeSp(20f) <= 32f)
        assertTrue(tiny.textSizeSp(20f) >= 14f)
    }

    @Test
    fun marginPresetMapsToExpectedDp() {
        assertEquals(20, ReaderSettings(marginPreset = MarginPreset.NARROW).marginDp())
        assertEquals(34, ReaderSettings(marginPreset = MarginPreset.MEDIUM).marginDp())
        assertEquals(48, ReaderSettings(marginPreset = MarginPreset.WIDE).marginDp())
    }
}
