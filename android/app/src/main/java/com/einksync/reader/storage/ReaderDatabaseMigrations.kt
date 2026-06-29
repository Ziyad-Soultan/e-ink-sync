package com.einksync.reader.storage

interface MigrationTarget {
    fun execSQL(sql: String)
}

object ReaderDatabaseMigrations {
    const val CURRENT_VERSION = 6

    fun migrate(target: MigrationTarget, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2 && newVersion >= 2) {
            migrate1To2(target)
        }
        if (oldVersion < 3 && newVersion >= 3) {
            migrate2To3(target)
        }
        if (oldVersion < 4 && newVersion >= 4) {
            migrate3To4(target)
        }
        if (oldVersion < 5 && newVersion >= 5) {
            migrate4To5(target)
        }
        if (oldVersion < 6 && newVersion >= 6) {
            migrate5To6(target)
        }
    }

    private fun migrate1To2(target: MigrationTarget) {
        target.execSQL("ALTER TABLE pending_post_states ADD COLUMN position_ref TEXT NOT NULL DEFAULT ''")
    }

    private fun migrate2To3(target: MigrationTarget) {
        target.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reader_pages (
                post_id TEXT NOT NULL,
                content_updated_at TEXT NOT NULL,
                page_index INTEGER NOT NULL,
                page_count INTEGER NOT NULL,
                body TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                PRIMARY KEY(post_id, page_index),
                FOREIGN KEY(post_id) REFERENCES posts(post_id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        target.execSQL("CREATE INDEX IF NOT EXISTS idx_reader_pages_post_id ON reader_pages(post_id)")
    }

    private fun migrate3To4(target: MigrationTarget) {
        target.execSQL("ALTER TABLE page_positions ADD COLUMN layout_signature TEXT")
    }

    private fun migrate4To5(target: MigrationTarget) {
        target.execSQL("ALTER TABLE page_positions ADD COLUMN text_offset INTEGER")
    }

    private fun migrate5To6(target: MigrationTarget) {
        target.execSQL("ALTER TABLE page_positions ADD COLUMN semantic_anchor TEXT")
        target.execSQL("ALTER TABLE page_positions ADD COLUMN semantic_offset INTEGER")
    }
}

class SQLiteMigrationTarget(private val db: android.database.sqlite.SQLiteDatabase) : MigrationTarget {
    override fun execSQL(sql: String) {
        db.execSQL(sql)
    }
}
