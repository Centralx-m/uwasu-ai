package com.uwasu.agent

/**
 * Small process-wide UI state shared by the activity and voice input flow.
 * This state is intentionally in-memory; it is not a user preference.
 */
object UwasuState {
    @Volatile
    var mode: String = "idle"
        private set

    @Volatile
    var text: String = ""
        private set

    @Synchronized
    fun set(nextMode: String, nextText: String) {
        mode = when (nextMode.lowercase()) {
            "listening", "thinking", "speaking" -> nextMode.lowercase()
            else -> "idle"
        }
        text = nextText
    }

    fun effective(listeningEnabled: Boolean): String {
        return when (mode) {
            "listening", "thinking", "speaking" -> mode
            else -> "idle"
        }
    }
}
