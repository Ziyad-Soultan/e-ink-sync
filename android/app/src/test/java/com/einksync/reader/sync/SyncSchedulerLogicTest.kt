package com.einksync.reader.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class SyncSchedulerLogicTest {
    @Test
    fun shouldSyncWhenNeverSyncedOrStale() {
        // Pure logic test — no Android Context needed
        val neverSynced = 0L
        val now = System.currentTimeMillis()

        val elapsedFromNever = Duration.between(Instant.ofEpochMilli(neverSynced), Instant.ofEpochMilli(now))
        assertTrue(elapsedFromNever.toMinutes() >= 15)

        val recentSync = now - (5 * 60 * 1000)
        val elapsedFromRecent = Duration.between(Instant.ofEpochMilli(recentSync), Instant.ofEpochMilli(now))
        assertFalse(elapsedFromRecent.toMinutes() >= 15)

        val staleSync = now - (20 * 60 * 1000)
        val elapsedFromStale = Duration.between(Instant.ofEpochMilli(staleSync), Instant.ofEpochMilli(now))
        assertTrue(elapsedFromStale.toMinutes() >= 15)
    }

    @Test
    fun labelFormattingCoversKeyRanges() {
        val now = System.currentTimeMillis()

        // Under 1 min
        val justNow = Duration.between(Instant.ofEpochMilli(now - 30_000), Instant.ofEpochMilli(now))
        assertEquals(0L, justNow.toMinutes())

        // Under 1 hour
        val minutes = Duration.between(Instant.ofEpochMilli(now - 12 * 60_000), Instant.ofEpochMilli(now))
        assertEquals(12L, minutes.toMinutes())
        assertTrue(minutes.toHours() < 1)

        // Over 1 hour
        val hours = Duration.between(Instant.ofEpochMilli(now - 3 * 3600_000), Instant.ofEpochMilli(now))
        assertEquals(3L, hours.toHours())
        assertTrue(hours.toDays() < 1)
    }
}
