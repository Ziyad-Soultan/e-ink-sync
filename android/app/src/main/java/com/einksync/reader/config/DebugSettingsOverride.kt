package com.einksync.reader.config

object DebugSettingsOverride {
    const val EXTRA_BACKEND_URL = "eink_debug_backend_url"
    const val EXTRA_API_TOKEN = "eink_debug_api_token"

    fun fromExtras(isDebugBuild: Boolean, extras: Map<String, String?>): BackendSettings? {
        if (!isDebugBuild) {
            return null
        }

        val backendUrl = extras[EXTRA_BACKEND_URL]?.trim()?.trimEnd('/').orEmpty()
        val apiToken = extras[EXTRA_API_TOKEN]?.trim().orEmpty()
        if (backendUrl.isBlank() || apiToken.isBlank()) {
            return null
        }

        return BackendSettings(backendUrl = backendUrl, apiToken = apiToken)
    }
}
