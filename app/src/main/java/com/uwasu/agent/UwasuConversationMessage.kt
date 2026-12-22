// app/src/main/java/com/uwasu/agent/UwasuConversationMessage.kt
package com.uwasu.agent

data class UwasuConversationMessage(
    val role: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    init {
        require(role == "user" || role == "assistant" || role == "system") {
            "Unsupported conversation role"
        }
    }
}
