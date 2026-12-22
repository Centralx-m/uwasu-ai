
// app/src/main/java/com/uwasu/agent/GeminiOnlineClient.kt

package com.uwasu.agent

/**
 * Gemini integration disabled.
 *
 * Uwasu is being upgraded to use local Android processing.
 * No Gemini API key or external AI request is required.
 *
 * This compatibility class remains temporarily so existing
 * references do not fail because the class is missing.
 */
class GeminiOnlineClient {

    fun isAvailable(): Boolean = false

    fun isConfigured(): Boolean = false

    fun generate(
        prompt: String,
        callback: (String?) -> Unit
    ) {
        callback(null)
    }

    fun generateResponse(
        prompt: String,
        callback: (String?) -> Unit
    ) {
        callback(null)
    }

    fun shutdown() {
        // No external connection exists.
    }
}
