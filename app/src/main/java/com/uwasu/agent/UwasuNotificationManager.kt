// app/src/main/java/com/uwasu/agent/UwasuNotificationManager.kt
package com.uwasu.agent

import android.content.Context
import java.text.DateFormat
import java.util.Date

object UwasuNotificationManager {
    fun accessEnabled(context: Context): Boolean =
        UwasuNotificationAccess.isEnabled(context)

    fun openAccessSettings(context: Context) =
        UwasuNotificationAccess.openSettings(context)

    fun getRecent(context: Context, limit: Int = 20): List<UwasuNotificationEntry> {
        if (!accessEnabled(context)) return emptyList()
        return UwasuNotificationStore.recent(context, limit)
    }

    fun formatRecent(context: Context, limit: Int = 10): String {
        if (!accessEnabled(context)) {
            return "Notification access is not enabled. Ask the user to enable Uwasu in Android Notification Access settings."
        }
        val entries = getRecent(context, limit)
        if (entries.isEmpty()) return "No recent notification content is stored."
        return entries.joinToString("\n\n") { entry ->
            val time = DateFormat.getDateTimeInstance().format(Date(entry.postedAt))
            "${entry.appName} · $time\n${entry.title}\n${entry.text}".trim()
        }
    }

    fun clearHistory(context: Context) = UwasuNotificationStore.clear(context)
}
