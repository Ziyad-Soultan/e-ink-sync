package com.einksync.reader


import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManifestPolicyTest {
    @Test
    fun manifestAllowsPrivateLanCleartextBackendForMvp() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertTrue(
            "MVP Android emulator/device smoke uses a private LAN HTTP backend; manifest must opt in explicitly.",
            manifest.contains("android:usesCleartextTraffic=\"true\""),
        )
    }
}
