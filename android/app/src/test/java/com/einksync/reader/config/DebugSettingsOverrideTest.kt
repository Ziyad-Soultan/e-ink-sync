package com.einksync.reader.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DebugSettingsOverrideTest {
    @Test
    fun buildsSettingsOnlyForDebugLaunchWithBothValues() {
        val override = DebugSettingsOverride.fromExtras(
            isDebugBuild = true,
            extras = mapOf(
                DebugSettingsOverride.EXTRA_BACKEND_URL to " http://192.168.1.80:8080/ ",
                DebugSettingsOverride.EXTRA_API_TOKEN to " token-value ",
            ),
        )

        assertEquals("http://192.168.1.80:8080", override?.backendUrl)
        assertEquals("token-value", override?.apiToken)
    }

    @Test
    fun ignoresOverridesOutsideDebugBuilds() {
        val override = DebugSettingsOverride.fromExtras(
            isDebugBuild = false,
            extras = mapOf(
                DebugSettingsOverride.EXTRA_BACKEND_URL to "http://192.168.1.80:8080",
                DebugSettingsOverride.EXTRA_API_TOKEN to "token-value",
            ),
        )

        assertNull(override)
    }

    @Test
    fun ignoresPartialOverrides() {
        assertNull(
            DebugSettingsOverride.fromExtras(
                isDebugBuild = true,
                extras = mapOf(DebugSettingsOverride.EXTRA_BACKEND_URL to "http://192.168.1.80:8080"),
            ),
        )
    }
}
