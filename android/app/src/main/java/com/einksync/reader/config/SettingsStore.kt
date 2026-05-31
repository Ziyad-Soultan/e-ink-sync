package com.einksync.reader.config

import android.content.Context

class SettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): BackendSettings {
        return BackendSettings(
            backendUrl = preferences.getString(KEY_BACKEND_URL, "").orEmpty(),
            apiToken = preferences.getString(KEY_API_TOKEN, "").orEmpty(),
        )
    }

    fun save(settings: BackendSettings) {
        preferences.edit()
            .putString(KEY_BACKEND_URL, normalizeBackendUrl(settings.backendUrl))
            .putString(KEY_API_TOKEN, settings.apiToken.trim())
            .apply()
    }

    fun clear() {
        preferences.edit().clear().apply()
    }

    private fun normalizeBackendUrl(value: String): String {
        return value.trim().trimEnd('/')
    }

    private companion object {
        const val PREFERENCES_NAME = "eink_sync_settings"
        const val KEY_BACKEND_URL = "backend_url"
        const val KEY_API_TOKEN = "api_token"
    }
}
