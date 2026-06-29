package com.einksync.reader.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderDatabaseMigrationsTest {
    @Test
    fun migratesVersionOneToCurrentWithoutDroppingUserTables() {
        val target = RecordingMigrationTarget()

        ReaderDatabaseMigrations.migrate(target, oldVersion = 1, newVersion = 6)

        assertFalse(target.sql.any { it.startsWith("DROP TABLE", ignoreCase = true) })
        assertTrue(target.sql.contains("ALTER TABLE pending_post_states ADD COLUMN position_ref TEXT NOT NULL DEFAULT ''"))
        assertTrue(target.sql.any { it.contains("CREATE TABLE IF NOT EXISTS reader_pages") && it.contains("post_id TEXT NOT NULL") })
        assertTrue(target.sql.contains("ALTER TABLE page_positions ADD COLUMN layout_signature TEXT"))
        assertTrue(target.sql.contains("ALTER TABLE page_positions ADD COLUMN text_offset INTEGER"))
        assertTrue(target.sql.contains("ALTER TABLE page_positions ADD COLUMN semantic_anchor TEXT"))
        assertTrue(target.sql.contains("ALTER TABLE page_positions ADD COLUMN semantic_offset INTEGER"))
    }

    @Test
    fun migratesOnlyMissingStepsFromVersionFour() {
        val target = RecordingMigrationTarget()

        ReaderDatabaseMigrations.migrate(target, oldVersion = 4, newVersion = 6)

        assertEquals(
            listOf(
                "ALTER TABLE page_positions ADD COLUMN text_offset INTEGER",
                "ALTER TABLE page_positions ADD COLUMN semantic_anchor TEXT",
                "ALTER TABLE page_positions ADD COLUMN semantic_offset INTEGER",
            ),
            target.sql,
        )
    }

    private class RecordingMigrationTarget : MigrationTarget {
        val sql = mutableListOf<String>()
        override fun execSQL(sql: String) {
            this.sql.add(sql.trimIndent())
        }
    }
}
