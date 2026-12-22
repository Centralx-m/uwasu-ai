// app/src/main/java/com/uwasu/agent/UwasuConversationBackend.kt
package com.uwasu.agent

/**
 * Connect a real local language model by implementing this interface.
 * Implementations must run locally and must not require a paid/external AI API.
 */
interface UwasuConversationBackend {
    fun isReady(): Boolean
    fun generate(
        userText: String,
        history: List<UwasuConversationMessage>,
        knowledgeContext: String
    ): String
}

/**
 * Safe fallback for when no local LLM model has been installed.
 * This is a basic response router, not a generative AI model.
 */
class UwasuBasicOfflineBackend : UwasuConversationBackend {
    override fun isReady() = true

    override fun generate(
        userText: String,
        history: List<UwasuConversationMessage>,
        knowledgeContext: String
    ): String {
        val q = userText.trim().lowercase()
        if (q.isBlank()) return "I didn't hear a question. Please try again."
        if (q in setOf("hi", "hello", "hey", "good morning", "good afternoon")) {
            return "Hello. I'm Uwasu. How can I help you?"
        }
        if (q.contains("your name") || q.contains("who are you")) {
            return "I'm Uwasu, your personal assistant. My basic offline conversation mode is active."
        }
        if (q.contains("what time") || q.contains("current time")) {
            return "The current device time is ${java.text.DateFormat.getTimeInstance().format(java.util.Date())}."
        }
        if (knowledgeContext.isNotBlank()) {
            return "I found related information in your local knowledge:\n$knowledgeContext"
        }
        return "I'm in basic offline mode. I can respond to simple built-in prompts, but a compatible local language model must be installed for open-ended AI conversation."
    }
}
