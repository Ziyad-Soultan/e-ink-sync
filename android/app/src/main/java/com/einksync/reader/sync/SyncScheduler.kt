package com.einksync.reader.sync

import android.content.Context
import java.time.Duration
import java.time.Instant

class SyncScheduler(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun recordSyncTime() {
        prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
    }

    fun shouldAutoSync(): Boolean {
        val last = prefs.getLong(KEY_LAST_SYNC, 0L)
        if (last == 0L) return true
        val elapsed = Duration.between(Instant.ofEpochMilli(last), Instant.now())
        return elapsed.toMinutes() >= STALE_THRESHOLD_MINUTES
    }

    fun lastSyncLabel(): String {
        val last = prefs.getLong(KEY_LAST_SYNC, 0L)
        if (last == 0L) return "Never synced"
        val elapsed = Duration.between(Instant.ofEpochMilli(last), Instant.now())
        return when {
            elapsed.toMinutes() < 1 -> "Synced just now"
            elapsed.toHours() < 1 -> "Synced ${elapsed.toMinutes()} min ago"
            elapsed.toDays() < 1 -> "Synced ${elapsed.toHours()} h ago"
            else -> "Synced ${elapsed.toDays()} d ago"
        }
    }

    private companion object {
        const val PREFS_NAME = "sync_schedule"
        const val KEY_LAST_SYNC = "last_sync_epoch"
        const val STALE_THRESHOLD_MINUTES = 15L
    }
}
