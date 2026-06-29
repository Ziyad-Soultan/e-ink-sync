package com.einksync.reader.sync

import com.einksync.reader.config.BackendSettings
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class BackendClient(
    private val settings: BackendSettings,
) {
    fun triggerSync(): JSONObject {
        return requestJson(method = "POST", path = "/sync", body = "{}")
    }

    fun getSyncChanges(cursor: String?, limit: Int = 100): JSONObject {
        val query = buildString {
            append("?limit=")
            append(limit)
            if (!cursor.isNullOrBlank()) {
                append("&since=")
                append(URLEncoder.encode(cursor, StandardCharsets.UTF_8.name()))
            }
        }
        return requestJson(method = "GET", path = "/sync/changes$query")
    }

    fun getPost(postId: String): JSONObject {
        val encodedPostId = URLEncoder.encode(postId, StandardCharsets.UTF_8.name())
        return requestJson(method = "GET", path = "/posts/$encodedPostId")
    }

    fun requestSavePage(body: JSONObject): JSONObject {
        return requestJson(method = "POST", path = "/saved-pages", body = body.toString())
    }

    fun updatePostState(postId: String, state: JSONObject): JSONObject {
        val encodedPostId = URLEncoder.encode(postId, StandardCharsets.UTF_8.name())
        return requestJson(
            method = "POST",
            path = "/posts/$encodedPostId/state",
            body = state.toString(),
        )
    }

    private fun requestJson(method: String, path: String, body: String? = null): JSONObject {
        val connection = (URL("${settings.backendUrl}$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${settings.apiToken}")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }

        try {
            if (body != null) {
                connection.outputStream.use { output ->
                    output.write(body.toByteArray(StandardCharsets.UTF_8))
                }
            }

            val statusCode = connection.responseCode
            val responseText = if (statusCode in 200..299) {
                connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            }

            if (statusCode !in 200..299) {
                throw IOException("Backend returned HTTP $statusCode: $responseText")
            }

            return JSONObject(responseText)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 5_000
        const val READ_TIMEOUT_MS = 20_000
    }
}
