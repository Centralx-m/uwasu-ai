// app/src/main/java/com/uwasu/agent/UwasuConversationHistory.kt
package com.uwasu.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Bounded conversation history stored locally in app-private preferences. */
class UwasuConversationHistory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "uwasu_conversation_history", Context.MODE_PRIVATE
    )
    private val key = "messages"
    private val maxMessages = 60

    @Synchronized
    fun add(message: UwasuConversationMessage) {
        val old = readArray()
        val next = JSONArray()
        val start = maxOf(0, old.length() - maxMessages + 1)
        for (i in start until old.length()) {
            old.optJSONObject(i)?.let(next::put)
        }
        next.put(JSONObject().apply {
            put("role", message.role)
            put("text", message.text.take(6000))
            put("createdAt", message.createdAt)
        })
        prefs.edit().putString(key, next.toString()).apply()
    }

    @Synchronized
    fun recent(limit: Int = 20): List<UwasuConversationMessage> {
        val array = readArray()
        val start = maxOf(0, array.length() - limit.coerceIn(1, maxMessages))
        return (start until array.length()).mapNotNull { i ->
            array.optJSONObject(i)?.let {
                runCatching {
                    UwasuConversationMessage(
                        it.optString("role"),
                        it.optString("text"),
                        it.optLong("createdAt")
                    )
                }.getOrNull()
            }
        }
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove(key).apply()
    }

    private fun readArray(): JSONArray =
        runCatching { JSONArray(prefs.getString(key, "[]") ?: "[]") }
            .getOrElse { JSONArray() }
}
