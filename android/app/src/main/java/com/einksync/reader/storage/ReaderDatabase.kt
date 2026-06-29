package com.einksync.reader.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.einksync.reader.debug.ReaderDebugStatus
import com.einksync.reader.library.ArticleListItem
import com.einksync.reader.reader.ReaderPage
import com.einksync.reader.reader.SemanticPageBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import kotlin.math.roundToInt

data class PendingPostState(
    val postId: String,
    val isRead: Boolean,
    val isArchived: Boolean,
    val isFavorite: Boolean,
    val progressPercent: Int,
    val positionRef: String,
)

private data class LocalPostFlags(
    val isRead: Boolean,
    val isArchived: Boolean,
    val isFavorite: Boolean,
)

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
                layout_signature TEXT,
                text_offset INTEGER,
                semantic_anchor TEXT,
                semantic_offset INTEGER,
                updated_at TEXT NOT NULL,
                FOREIGN KEY(post_id) REFERENCES posts(post_id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE reader_pages (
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
        db.execSQL(
            """
            CREATE TABLE pending_post_states (
                post_id TEXT PRIMARY KEY,
                is_read INTEGER NOT NULL,
                is_archived INTEGER NOT NULL,
                is_favorite INTEGER NOT NULL,
                progress REAL NOT NULL,
                position_ref TEXT NOT NULL,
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
        db.execSQL("CREATE INDEX idx_reader_pages_post_id ON reader_pages(post_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ReaderDatabaseMigrations.migrate(SQLiteMigrationTarget(db), oldVersion, newVersion)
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

    fun loadFirstReadablePages(status: String? = null): List<ReaderPage> {
        return loadArticlePages(postId = null, status = status)
    }

    fun loadArticlePages(postId: String?, status: String? = null): List<ReaderPage> {
        val selection = if (postId.isNullOrBlank()) "posts.is_archived = 0" else "posts.post_id = ? AND posts.is_archived = 0"
        val args = if (postId.isNullOrBlank()) null else arrayOf(postId)
        readableDatabase.rawQuery(
            """
            SELECT
                posts.post_id,
                posts.title,
                post_content.semantic_json,
                post_content.plain_text,
                post_content.updated_at AS content_updated_at,
                feeds.feed_type,
                COALESCE(page_positions.page_index, 0) AS page_index,
                page_positions.layout_signature AS layout_signature,
                page_positions.text_offset AS text_offset,
                page_positions.semantic_anchor AS semantic_anchor,
                page_positions.semantic_offset AS semantic_offset
            FROM posts
            JOIN feeds ON feeds.feed_id = posts.feed_id
            JOIN post_content ON post_content.post_id = posts.post_id
            LEFT JOIN page_positions ON page_positions.post_id = posts.post_id
            WHERE $selection
            ORDER BY
                CASE WHEN feeds.feed_type = 'local' THEN 1 ELSE 0 END,
                posts.updated_at DESC
            LIMIT 1
            """.trimIndent(),
            args,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val postId = cursor.getString(0)
                val title = cursor.getString(1)
                val semanticJson = cursor.getString(2)
                val plainText = cursor.getString(3)
                val contentUpdatedAt = cursor.getString(4)
                val savedPageIndex = cursor.getInt(6)
                val savedLayoutSignature = if (cursor.isNull(7)) null else cursor.getString(7)
                val savedTextOffset = if (cursor.isNull(8)) null else cursor.getInt(8)
                val savedSemanticAnchor = if (cursor.isNull(9)) null else cursor.getString(9)
                val savedSemanticOffset = if (cursor.isNull(10)) null else cursor.getInt(10)
                val cachedPages = loadCachedReaderPages(
                    postId = postId,
                    title = title,
                    contentUpdatedAt = contentUpdatedAt,
                    resumePageIndex = savedPageIndex,
                    resumeLayoutSignature = savedLayoutSignature,
                    resumeTextOffset = savedTextOffset,
                    resumeSemanticAnchor = savedSemanticAnchor,
                    resumeSemanticOffset = savedSemanticOffset,
                )
                val pages = cachedPages.ifEmpty {
                    val generatedPages = SemanticPageBuilder.buildPages(
                        postId = postId,
                        title = title,
                        semanticJson = semanticJson,
                        fallbackPlainText = plainText,
                        resumePageIndex = savedPageIndex,
                        resumeSemanticAnchor = savedSemanticAnchor,
                        resumeSemanticOffset = savedSemanticOffset,
                    ).map { page ->
                        page.copy(
                            resumePageIndex = savedPageIndex,
                            layoutSignature = savedLayoutSignature,
                            resumeTextOffset = savedTextOffset,
                            resumeSemanticAnchor = savedSemanticAnchor,
                            resumeSemanticOffset = savedSemanticOffset,
                        )
                    }
                    cacheReaderPages(
                        postId = postId,
                        contentUpdatedAt = contentUpdatedAt,
                        pages = generatedPages,
                    )
                    generatedPages
                }
                return if (status.isNullOrBlank()) {
                    pages
                } else {
                    pages + ReaderPage(postId = "", title = "Sync Status", body = status)
                }
            }
        }

        return listOf(
            ReaderPage(
                postId = "",
                title = "No Cached Articles",
                body = "The offline cache is empty. Sync will populate this once the backend client is wired in.",
            ),
        )
    }


    fun listArticles(): List<ArticleListItem> {
        val articles = mutableListOf<ArticleListItem>()
        readableDatabase.rawQuery(
            """
            SELECT
                posts.post_id,
                posts.title,
                feeds.title AS feed_title,
                posts.author,
                posts.progress,
                posts.is_read,
                posts.is_favorite,
                CASE WHEN post_content.post_id IS NULL THEN 0 ELSE 1 END AS has_content,
                posts.updated_at,
                feeds.feed_type,
                COALESCE(post_content.reading_time_minutes, 0) AS reading_time_minutes
            FROM posts
            JOIN feeds ON feeds.feed_id = posts.feed_id
            LEFT JOIN post_content ON post_content.post_id = posts.post_id
            WHERE posts.is_archived = 0
            ORDER BY
                CASE WHEN feeds.feed_type = 'local' THEN 1 ELSE 0 END,
                posts.updated_at DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                articles.add(
                    ArticleListItem(
                        postId = cursor.getString(0),
                        title = cursor.getString(1),
                        feedTitle = cursor.getString(2),
                        author = if (cursor.isNull(3)) null else cursor.getString(3),
                        progressPercent = cursor.getDouble(4).roundToInt().coerceIn(0, 100),
                        isRead = cursor.getInt(5) == 1,
                        isFavorite = cursor.getInt(6) == 1,
                        hasContent = cursor.getInt(7) == 1,
                        updatedAt = cursor.getString(8),
                        isLocalSeed = cursor.getString(9) == "local",
                        readingTimeMinutes = cursor.getInt(10),
                    )
                )
            }
        }
        return articles
    }

    fun resetLocalCache() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("pending_post_states", null, null)
            db.delete("reader_pages", null, null)
            db.delete("page_positions", null, null)
            db.delete("post_content", null, null)
            db.delete("posts", null, null)
            db.delete("feeds", null, null)
            db.delete("sync_meta", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getSyncCursor(): String? {
        readableDatabase.rawQuery("SELECT value FROM sync_meta WHERE key = ?", arrayOf(SYNC_CURSOR_KEY)).use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0)
            }
        }
        return null
    }

    fun saveSyncCursor(cursor: String) {
        val now = Instant.now().toString()
        writableDatabase.insertWithOnConflict(
            "sync_meta",
            null,
            ContentValues().apply {
                put("key", SYNC_CURSOR_KEY)
                put("value", cursor)
                put("updated_at", now)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun upsertFeeds(feeds: JSONArray?): Int {
        if (feeds == null) {
            return 0
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (index in 0 until feeds.length()) {
                val feed = feeds.optJSONObject(index) ?: continue
                db.upsertByKey(
                    "feeds",
                    ContentValues().apply {
                        put("feed_id", feed.optString("id"))
                        put("title", feed.optString("title", "Untitled Feed"))
                        put("feed_url", feed.optString("url", ""))
                        put("site_url", feed.optNullableString("site_url"))
                        put("feed_type", feed.optString("feed_type", "rss"))
                        put("updated_at", feed.optStringOrDefault("updated_at", Instant.now().toString()))
                    },
                    "feed_id",
                    feed.optString("id"),
                )
            }
            db.setTransactionSuccessful()
            return feeds.length()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertPostSummaries(posts: JSONArray?): Int {
        if (posts == null) {
            return 0
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (index in 0 until posts.length()) {
                val post = posts.optJSONObject(index) ?: continue
                val state = post.optJSONObject("state")
                db.upsertByKey(
                    "posts",
                    ContentValues().apply {
                        put("post_id", post.optString("id"))
                        put("feed_id", post.optString("feed_id"))
                        put("title", post.optString("title", "Untitled"))
                        put("author", post.optNullableString("author"))
                        put("canonical_url", post.optNullableString("canonical_url"))
                        put("published_at", post.optNullableString("published_at"))
                        put("source_updated_at", post.optNullableString("updated_at"))
                        put("updated_at", post.optStringOrDefault("updated_at", Instant.now().toString()))
                        put("is_read", state.optBooleanAsInt("is_read"))
                        put("is_archived", state.optBooleanAsInt("is_archived"))
                        put("is_favorite", state.optBooleanAsInt("is_favorite"))
                        put("progress", state?.optDouble("progress_percent", 0.0) ?: 0.0)
                    },
                    "post_id",
                    post.optString("id"),
                )
            }
            db.setTransactionSuccessful()
            return posts.length()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertPostContent(post: JSONObject, plainText: String) {
        val now = Instant.now().toString()
        val postId = post.optString("id")
        val db = writableDatabase
        db.delete("reader_pages", "post_id = ?", arrayOf(postId))
        db.insertWithOnConflict(
            "post_content",
            null,
            ContentValues().apply {
                put("post_id", postId)
                put("schema_version", post.optInt("schema_version", 1))
                put("word_count", post.optInt("word_count", 0))
                put("reading_time_minutes", post.optInt("reading_time_minutes", 0))
                put("semantic_json", post.toString())
                put("plain_text", plainText)
                put("updated_at", post.optStringOrDefault("updated_at", now))
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun loadCachedReaderPages(
        postId: String,
        title: String,
        contentUpdatedAt: String,
        resumePageIndex: Int,
        resumeLayoutSignature: String?,
        resumeTextOffset: Int?,
        resumeSemanticAnchor: String?,
        resumeSemanticOffset: Int?,
    ): List<ReaderPage> {
        val pages = mutableListOf<ReaderPage>()
        readableDatabase.rawQuery(
            """
            SELECT page_index, page_count, body
            FROM reader_pages
            WHERE post_id = ? AND content_updated_at = ?
            ORDER BY page_index ASC
            """.trimIndent(),
            arrayOf(postId, contentUpdatedAt),
        ).use { cursor ->
            var runningTextOffset = 0
            while (cursor.moveToNext()) {
                val pageIndex = cursor.getInt(0)
                val pageCount = cursor.getInt(1)
                if (pageCount <= 0) {
                    continue
                }
                val body = cursor.getString(2)
                val textStartOffset = runningTextOffset
                val textEndOffset = textStartOffset + body.length
                val isTextResume = resumeTextOffset != null && resumeTextOffset in textStartOffset until textEndOffset
                pages.add(
                    ReaderPage(
                        postId = postId,
                        title = title,
                        body = body,
                        pageIndex = pageIndex,
                        pageCount = pageCount,
                        isResumePage = if (resumeTextOffset != null) {
                            isTextResume
                        } else if (resumeLayoutSignature.isNullOrBlank()) {
                            pageIndex == resumePageIndex.coerceIn(0, pageCount - 1)
                        } else {
                            pageIndex == 0
                        },
                        resumePageIndex = resumePageIndex,
                        layoutSignature = resumeLayoutSignature,
                        textStartOffset = textStartOffset,
                        textEndOffset = textEndOffset,
                        resumeTextOffset = resumeTextOffset,
                        resumeSemanticAnchor = resumeSemanticAnchor,
                        resumeSemanticOffset = resumeSemanticOffset,
                    )
                )
                runningTextOffset = textEndOffset
            }
        }
        return pages
    }

    private fun cacheReaderPages(postId: String, contentUpdatedAt: String, pages: List<ReaderPage>) {
        if (pages.isEmpty()) {
            return
        }

        val now = Instant.now().toString()
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("reader_pages", "post_id = ?", arrayOf(postId))
            for (page in pages) {
                db.insertWithOnConflict(
                    "reader_pages",
                    null,
                    ContentValues().apply {
                        put("post_id", postId)
                        put("content_updated_at", contentUpdatedAt)
                        put("page_index", page.pageIndex)
                        put("page_count", page.pageCount)
                        put("body", page.body)
                        put("updated_at", now)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun applyPostStates(states: JSONArray?): Int {
        if (states == null) {
            return 0
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (index in 0 until states.length()) {
                val state = states.optJSONObject(index) ?: continue
                val postId = state.optString("post_id")
                db.execSQL(
                    """
                    UPDATE posts
                    SET
                        is_read = ?,
                        is_archived = ?,
                        is_favorite = ?,
                        progress = ?,
                        updated_at = ?
                    WHERE post_id = ?
                    """.trimIndent(),
                    arrayOf(
                        state.optBooleanAsInt("is_read"),
                        state.optBooleanAsInt("is_archived"),
                        state.optBooleanAsInt("is_favorite"),
                        state.optDouble("progress_percent", 0.0),
                        state.optStringOrDefault("updated_at", Instant.now().toString()),
                        postId,
                    ),
                )
            }
            db.setTransactionSuccessful()
            return states.length()
        } finally {
            db.endTransaction()
        }
    }

    fun applyTombstones(deleted: JSONArray?): Int {
        if (deleted == null) {
            return 0
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (index in 0 until deleted.length()) {
                val tombstone = deleted.optJSONObject(index) ?: continue
                when (tombstone.optString("entity_type")) {
                    "feed" -> db.delete("feeds", "feed_id = ?", arrayOf(tombstone.optString("entity_id")))
                    "post" -> db.delete("posts", "post_id = ?", arrayOf(tombstone.optString("entity_id")))
                }
            }
            db.setTransactionSuccessful()
            return deleted.length()
        } finally {
            db.endTransaction()
        }
    }

    fun saveReadingProgress(
        postId: String,
        pageIndex: Int,
        pageCount: Int,
        layoutSignature: String?,
        textOffset: Int?,
        semanticAnchor: String?,
        semanticOffset: Int?,
    ) {
        if (postId.isBlank() || postId == SEED_POST_ID || pageCount <= 0) {
            return
        }

        val safePageIndex = pageIndex.coerceIn(0, pageCount - 1)
        val progressPercent = (((safePageIndex + 1).toDouble() / pageCount) * 100)
            .roundToInt()
            .coerceIn(0, 100)
        val db = writableDatabase
        val flags = loadPostFlags(db, postId)
        val isRead = flags.isRead || progressPercent >= 100
        val now = Instant.now().toString()
        val safeTextOffset = textOffset?.coerceAtLeast(0)
        val safeSemanticAnchor = semanticAnchor?.takeIf { it.isNotBlank() }
        val safeSemanticOffset = semanticOffset?.coerceAtLeast(0)
        val positionRef = when {
            safeSemanticAnchor != null && safeSemanticOffset != null && safeTextOffset != null && !layoutSignature.isNullOrBlank() ->
                "semantic:$safeSemanticAnchor:offset:$safeSemanticOffset:text:$safeTextOffset:layout:$layoutSignature:page:$safePageIndex"
            safeTextOffset != null && !layoutSignature.isNullOrBlank() -> "text:$safeTextOffset:layout:$layoutSignature:page:$safePageIndex"
            safeTextOffset != null -> "text:$safeTextOffset:page:$safePageIndex"
            layoutSignature.isNullOrBlank() -> "page:$safePageIndex"
            else -> "layout:$layoutSignature:page:$safePageIndex"
        }

        db.beginTransaction()
        try {
            db.insertWithOnConflict(
                "page_positions",
                null,
                ContentValues().apply {
                    put("post_id", postId)
                    put("page_index", safePageIndex)
                    put("page_count", pageCount)
                    put("layout_signature", layoutSignature)
                    put("text_offset", safeTextOffset)
                    put("semantic_anchor", safeSemanticAnchor)
                    put("semantic_offset", safeSemanticOffset)
                    put("updated_at", now)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.upsertByKey(
                "pending_post_states",
                ContentValues().apply {
                    put("post_id", postId)
                    put("is_read", if (isRead) 1 else 0)
                    put("is_archived", if (flags.isArchived) 1 else 0)
                    put("is_favorite", if (flags.isFavorite) 1 else 0)
                    put("progress", progressPercent)
                    put("position_ref", positionRef)
                    put("updated_at", now)
                },
                "post_id",
                postId,
            )
            db.execSQL(
                """
                UPDATE posts
                SET
                    is_read = CASE WHEN ? = 1 THEN 1 ELSE is_read END,
                    progress = ?,
                    updated_at = ?
                WHERE post_id = ?
                """.trimIndent(),
                arrayOf(if (isRead) 1 else 0, progressPercent, now, postId),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadPendingPostStates(): List<PendingPostState> {
        val states = mutableListOf<PendingPostState>()
        readableDatabase.rawQuery(
            """
            SELECT
                post_id,
                is_read,
                is_archived,
                is_favorite,
                progress,
                position_ref
            FROM pending_post_states
            ORDER BY updated_at ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                states.add(
                    PendingPostState(
                        postId = cursor.getString(0),
                        isRead = cursor.getInt(1) == 1,
                        isArchived = cursor.getInt(2) == 1,
                        isFavorite = cursor.getInt(3) == 1,
                        progressPercent = cursor.getDouble(4).roundToInt().coerceIn(0, 100),
                        positionRef = cursor.getString(5),
                    )
                )
            }
        }
        return states
    }

    fun clearPendingPostState(postId: String) {
        writableDatabase.delete("pending_post_states", "post_id = ?", arrayOf(postId))
    }

    private fun loadPostFlags(db: SQLiteDatabase, postId: String): LocalPostFlags {
        db.rawQuery(
            """
            SELECT is_read, is_archived, is_favorite
            FROM posts
            WHERE post_id = ?
            """.trimIndent(),
            arrayOf(postId),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                return LocalPostFlags(
                    isRead = cursor.getInt(0) == 1,
                    isArchived = cursor.getInt(1) == 1,
                    isFavorite = cursor.getInt(2) == 1,
                )
            }
        }

        return LocalPostFlags(isRead = false, isArchived = false, isFavorite = false)
    }


    fun loadDebugStatus(syncStatus: String? = null): ReaderDebugStatus {
        val db = readableDatabase
        val current = db.rawQuery(
            """
            SELECT posts.title, posts.progress, pending_post_states.position_ref
            FROM posts
            JOIN feeds ON feeds.feed_id = posts.feed_id
            LEFT JOIN pending_post_states ON pending_post_states.post_id = posts.post_id
            WHERE posts.is_archived = 0
            ORDER BY
                CASE WHEN feeds.feed_type = 'local' THEN 1 ELSE 0 END,
                posts.updated_at DESC
            LIMIT 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                Triple(
                    cursor.getString(0),
                    cursor.getDouble(1),
                    if (cursor.isNull(2)) null else cursor.getString(2),
                )
            } else {
                Triple(null, null, null)
            }
        }
        return ReaderDebugStatus(
            databaseVersion = DATABASE_VERSION,
            feedCount = countRows(db, "feeds"),
            postCount = countRows(db, "posts"),
            contentCount = countRows(db, "post_content"),
            readerPageCount = countRows(db, "reader_pages"),
            pagePositionCount = countRows(db, "page_positions"),
            pendingStateCount = countRows(db, "pending_post_states"),
            hasSyncCursor = !getSyncCursor().isNullOrBlank(),
            currentTitle = current.first,
            currentProgressPercent = current.second,
            currentPositionRef = current.third,
            syncStatus = syncStatus,
        )
    }

    private fun countRows(db: SQLiteDatabase, table: String): Int {
        db.rawQuery("SELECT COUNT(1) FROM $table", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    private fun hasAnyPosts(): Boolean {
        readableDatabase.rawQuery("SELECT COUNT(1) FROM posts", null).use { cursor ->
            cursor.moveToFirst()
            return cursor.getInt(0) > 0
        }
    }

    private companion object {
        const val DATABASE_NAME = "eink_sync_reader.db"
        const val DATABASE_VERSION = ReaderDatabaseMigrations.CURRENT_VERSION
        const val SEED_FEED_ID = "local_seed"
        const val SEED_POST_ID = "local_seed_reader"
        const val PAGE_BREAK = "\n---page---\n"
        const val SYNC_CURSOR_KEY = "sync_cursor"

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

private fun SQLiteDatabase.upsertByKey(
    table: String,
    values: ContentValues,
    keyColumn: String,
    keyValue: String,
) {
    insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_IGNORE)
    update(table, values, "$keyColumn = ?", arrayOf(keyValue))
}

private fun JSONObject?.optBooleanAsInt(key: String): Int {
    return if (this?.optBoolean(key, false) == true) 1 else 0
}

private fun JSONObject.optNullableString(key: String): String? {
    return if (isNull(key)) null else optString(key)
}

private fun JSONObject.optStringOrDefault(key: String, defaultValue: String): String {
    if (isNull(key)) {
        return defaultValue
    }
    return optString(key, defaultValue).ifBlank { defaultValue }
}
