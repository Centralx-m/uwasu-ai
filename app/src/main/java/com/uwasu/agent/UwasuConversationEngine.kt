// app/src/main/java/com/uwasu/agent/UwasuConversationEngine.kt
package com.uwasu.agent

import android.content.Context

/**
 * Conversation coordinator. Supply a local model backend when one is available.
 * The engine stores user/assistant turns locally and optionally retrieves UwasuMemory notes.
 */
class UwasuConversationEngine(
    context: Context,
    private var backend: UwasuConversationBackend = UwasuBasicOfflineBackend()
) {
    private val appContext = context.applicationContext
    private val history = UwasuConversationHistory(appContext)

    fun setBackend(localBackend: UwasuConversationBackend) {
        backend = localBackend
    }

    fun modelReady(): Boolean = backend.isReady()

    @Synchronized
    fun respond(userText: String): String {
        val clean = userText.trim().take(6000)
        if (clean.isBlank()) return "Please say or type something."
        history.add(UwasuConversationMessage("user", clean))

        val knowledge = runCatching {
            UwasuMemory.search(appContext, clean, 5)
                .joinToString("\n") { item ->
                    "${item.title}: ${item.content}"
                }.take(5000)
        }.getOrDefault("")

        val answer = runCatching {
            backend.generate(clean, history.recent(20), knowledge)
        }.getOrElse {
            "I couldn't complete that response in offline mode. Please try again."
        }.ifBlank { "I don't have an answer yet." }.take(6000)

        history.add(UwasuConversationMessage("assistant", answer))
        return answer
    }

    fun recentHistory(limit: Int = 20): List<UwasuConversationMessage> =
        history.recent(limit)

    fun clearHistory() = history.clear()
}
