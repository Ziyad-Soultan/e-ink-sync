package com.einksync.reader.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.einksync.reader.reader.ReaderPage
import java.time.Instant

class ReaderDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE feeds (
                feed_id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                feed_url TEXT,
                site_url TEXT,
                feed_type TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE posts (
                post_id TEXT PRIMARY KEY,
                feed_id TEXT NOT NULL,
                title TEXT NOT NULL,
                author TEXT,
                canonical_url TEXT,
                published_at TEXT,
                source_updated_at TEXT,
                updated_at TEXT NOT NULL,
                is_read INTEGER NOT NULL DEFAULT 0,
                is_archived INTEGER NOT NULL DEFAULT 0,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                progress REAL NOT NULL DEFAULT 0,
                FOREIGN KEY(feed_id) REFERENCES feeds(feed_id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE post_content (
                post_id TEXT PRIMARY KEY,
                schema_version INTEGER NOT NULL,
                word_count INTEGER NOT NULL,
                reading_time_minutes INTEGER NOT NULL,
                semantic_json TEXT NOT NULL,
                plain_text TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                FOREIGN KEY(post_id) REFERENCES posts(post_id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE page_positions (
                post_id TEXT PRIMARY KEY,
                page_index INTEGER NOT NULL,
                page_count INTEGER NOT NULL,
                updated_at TEXT NOT NULL,
                FOREIGN KEY(post_id) REFERENCES posts(post_id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE pending_post_states (
                post_id TEXT PRIMARY KEY,
                is_read INTEGER NOT NULL,
                is_archived INTEGER NOT NULL,
                is_favorite INTEGER NOT NULL,
                progress REAL NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE sync_meta (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_posts_feed_id ON posts(feed_id)")
        db.execSQL("CREATE INDEX idx_posts_updated_at ON posts(updated_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS sync_meta")
        db.execSQL("DROP TABLE IF EXISTS pending_post_states")
        db.execSQL("DROP TABLE IF EXISTS page_positions")
        db.execSQL("DROP TABLE IF EXISTS post_content")
        db.execSQL("DROP TABLE IF EXISTS posts")
        db.execSQL("DROP TABLE IF EXISTS feeds")
        onCreate(db)
    }

    fun ensureSeedArticle() {
        if (hasAnyPosts()) {
            return
        }

        val now = Instant.now().toString()
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict(
                "feeds",
                null,
                ContentValues().apply {
                    put("feed_id", SEED_FEED_ID)
                    put("title", "E-Ink Sync Local")
                    put("feed_url", "")
                    put("site_url", "")
                    put("feed_type", "local")
                    put("updated_at", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.insertWithOnConflict(
                "posts",
                null,
                ContentValues().apply {
                    put("post_id", SEED_POST_ID)
                    put("feed_id", SEED_FEED_ID)
                    put("title", "Local Cache Ready")
                    put("author", "E-Ink Sync")
                    put("canonical_url", "")
                    put("published_at", now)
                    put("source_updated_at", now)
                    put("updated_at", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.insertWithOnConflict(
                "post_content",
                null,
                ContentValues().apply {
                    put("post_id", SEED_POST_ID)
                    put("schema_version", 1)
                    put("word_count", 89)
                    put("reading_time_minutes", 1)
                    put("semantic_json", SEED_SEMANTIC_JSON)
                    put("plain_text", SEED_PLAIN_TEXT)
                    put("updated_at", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadFirstReadablePages(): List<ReaderPage> {
        readableDatabase.rawQuery(
            """
            SELECT posts.title, post_content.plain_text
            FROM posts
            JOIN post_content ON post_content.post_id = posts.post_id
            WHERE posts.is_archived = 0
            ORDER BY posts.updated_at DESC
            LIMIT 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val title = cursor.getString(0)
                val text = cursor.getString(1)
                return text.split(PAGE_BREAK).map { body ->
                    ReaderPage(title = title, body = body.trim())
                }
            }
        }

        return listOf(
            ReaderPage(
                title = "No Cached Articles",
                body = "The offline cache is empty. Sync will populate this once the backend client is wired in.",
            ),
        )
    }

    private fun hasAnyPosts(): Boolean {
        readableDatabase.rawQuery("SELECT COUNT(1) FROM posts", null).use { cursor ->
            cursor.moveToFirst()
            return cursor.getInt(0) > 0
        }
    }

    private companion object {
        const val DATABASE_NAME = "eink_sync_reader.db"
        const val DATABASE_VERSION = 1
        const val SEED_FEED_ID = "local_seed"
        const val SEED_POST_ID = "local_seed_reader"
        const val PAGE_BREAK = "\n---page---\n"

        val SEED_SEMANTIC_JSON = """
            {"schema_version":1,"blocks":[["h1","Local Cache Ready"],["p","The Android app now has a local SQLite cache shape for feeds, posts, semantic article content, reading positions, pending state changes, and sync metadata."],["p","The next job is to replace this seed article with data pulled from the backend sync API."]]}
        """.trimIndent()

        val SEED_PLAIN_TEXT = """
            Local SQLite cache is initialized.

            The app has tables for feeds, posts, semantic article JSON, derived plain text, page positions, pending post states, and sync metadata. This gives offline reading somewhere durable to live before the sync client exists.
            ${PAGE_BREAK}
            Reader rules are still intact.

            No WebView. No smooth scrolling. No page animation. Page turns are discrete left and right tap zones, and refresh behavior stays behind a controller abstraction.
        """.trimIndent()
    }
}
