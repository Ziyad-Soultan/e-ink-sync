package com.einksync.reader.config

data class BackendSettings(
    val backendUrl: String,
    val apiToken: String,
) {
    val isConfigured: Boolean
        get() = backendUrl.isNotBlank() && apiToken.isNotBlank()
}
