package com.einksync.reader.sync

import com.einksync.reader.config.BackendSettings
import com.einksync.reader.storage.PendingPostState
import com.einksync.reader.storage.ReaderDatabase
import org.json.JSONObject

class SyncRepository(
    settings: BackendSettings,
    private val database: ReaderDatabase,
) {
    private val client = BackendClient(settings)

    fun syncOnce(): SyncResult {
        return try {
            val pushedStates = pushPendingStates()
            client.triggerSync()
            var cursor = database.getSyncCursor()
            var hasMore: Boolean
            var feedsChanged = 0
            var postsChanged = 0
            var statesChanged = 0
            var deletedChanged = 0
            var fetchedBodies = 0

            do {
                val changes = client.getSyncChanges(cursor = cursor)
                feedsChanged += database.upsertFeeds(changes.optJSONArray("feeds"))
                postsChanged += database.upsertPostSummaries(changes.optJSONArray("posts"))
                statesChanged += database.applyPostStates(changes.optJSONArray("states"))
                deletedChanged += database.applyTombstones(changes.optJSONArray("deleted"))

                val posts = changes.optJSONArray("posts")
                if (posts != null) {
                    for (index in 0 until posts.length()) {
                        val postId = posts.optJSONObject(index)?.optString("id").orEmpty()
                        if (postId.isNotBlank()) {
                            val post = client.getPost(postId).getJSONObject("post")
                            database.upsertPostContent(post, SemanticTextExtractor.plainText(post))
                            fetchedBodies += 1
                        }
                    }
                }

                cursor = changes.optString("cursor", cursor.orEmpty())
                if (cursor.isNotBlank()) {
                    database.saveSyncCursor(cursor)
                }
                hasMore = changes.optBoolean("has_more", false)
            } while (hasMore)

            SyncResult.Success(
                feedsChanged = feedsChanged,
                postsChanged = postsChanged,
                statesChanged = statesChanged,
                deletedChanged = deletedChanged,
                fetchedBodies = fetchedBodies,
                pushedStates = pushedStates,
            )
        } catch (exc: Exception) {
            SyncResult.Failure(message = exc.message ?: exc.javaClass.simpleName)
        }
    }

    private fun pushPendingStates(): Int {
        var pushed = 0
        for (state in database.loadPendingPostStates()) {
            client.updatePostState(state.postId, state.toRequestJson())
            database.clearPendingPostState(state.postId)
            pushed += 1
        }
        return pushed
    }

    private fun PendingPostState.toRequestJson(): JSONObject {
        return JSONObject()
            .put("is_read", isRead)
            .put("is_archived", isArchived)
            .put("is_favorite", isFavorite)
            .put("progress_percent", progressPercent)
            .put("position_ref", positionRef)
    }
}

sealed class SyncResult {
    data class Success(
        val feedsChanged: Int,
        val postsChanged: Int,
        val statesChanged: Int,
        val deletedChanged: Int,
        val fetchedBodies: Int,
        val pushedStates: Int,
    ) : SyncResult()

    data class Failure(
        val message: String,
    ) : SyncResult()

    fun toReaderStatus(): String {
        return when (this) {
            is Success -> "Sync complete: $postsChanged posts, $fetchedBodies bodies, $pushedStates state pushes."
            is Failure -> "Offline or sync failed: $message"
        }
    }
}
