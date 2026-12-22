// app/src/main/java/com/uwasu/agent/UwasuNotificationStore.kt
package com.uwasu.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small local, bounded notification history.
 * Notification contents can be sensitive; callers should only expose them after
 * a clear user request and should not upload them to remote services by default.
 */
object UwasuNotificationStore {
    private const val PREFS = "uwasu_notification_store"
    private const val KEY_ITEMS = "items"
    private const val MAX_ITEMS = 100

    @Synchronized
    fun add(context: Context, entry: UwasuNotificationEntry) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = runCatching { JSONArray(prefs.getString(KEY_ITEMS, "[]") ?: "[]") }
            .getOrElse { JSONArray() }
        val next = JSONArray()
        next.put(toJson(entry))
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("id") != entry.id && next.length() < MAX_ITEMS) next.put(item)
        }
        prefs.edit().putString(KEY_ITEMS, next.toString()).apply()
    }

    @Synchronized
    fun recent(context: Context, limit: Int = 20): List<UwasuNotificationEntry> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val array = runCatching { JSONArray(prefs.getString(KEY_ITEMS, "[]") ?: "[]") }
            .getOrElse { JSONArray() }
        return (0 until minOf(array.length(), limit.coerceIn(1, MAX_ITEMS))).mapNotNull { i ->
            array.optJSONObject(i)?.let(::fromJson)
        }
    }

    @Synchronized
    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_ITEMS).apply()
    }

    private fun toJson(e: UwasuNotificationEntry) = JSONObject().apply {
        put("id", e.id); put("packageName", e.packageName); put("appName", e.appName)
        put("title", e.title); put("text", e.text); put("postedAt", e.postedAt)
        put("ongoing", e.ongoing)
    }

    private fun fromJson(o: JSONObject) = UwasuNotificationEntry(
        id = o.optString("id"),
        packageName = o.optString("packageName"),
        appName = o.optString("appName"),
        title = o.optString("title"),
        text = o.optString("text"),
        postedAt = o.optLong("postedAt"),
        ongoing = o.optBoolean("ongoing")
    )
}
