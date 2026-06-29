package com.einksync.reader.sync

import android.content.Context
import com.einksync.reader.config.SettingsStore
import com.einksync.reader.storage.ReaderDatabase
import org.json.JSONObject

class SaveUrlTask(
    context: Context,
) {
    private val settings = SettingsStore(context).load()
    private val database = ReaderDatabase(context.applicationContext)

    fun saveUrl(url: String, title: String? = null): SaveUrlResult {
        if (!settings.isConfigured) {
            return SaveUrlResult.Failure("Backend not configured. Open Settings first.")
        }
        return try {
            val client = BackendClient(settings)
            val body = JSONObject().apply {
                put("url", url)
                if (!title.isNullOrBlank()) put("title", title)
            }
            val response = client.requestSavePage(body)
            val saved = response.optJSONObject("saved_page")
            val savedTitle = saved?.optString("title", url) ?: url
            SaveUrlResult.Success(savedTitle)
        } catch (exc: Exception) {
            SaveUrlResult.Failure(exc.message ?: "Save failed")
        }
    }

    fun close() {
        database.close()
    }
}

sealed class SaveUrlResult {
    data class Success(val title: String) : SaveUrlResult()
    data class Failure(val message: String) : SaveUrlResult()
}
