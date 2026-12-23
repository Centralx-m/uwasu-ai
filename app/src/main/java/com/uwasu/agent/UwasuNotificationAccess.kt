// app/src/main/java/com/uwasu/agent/UwasuNotificationAccess.kt
package com.uwasu.agent

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

object UwasuNotificationAccess {
    fun isEnabled(context: Context): Boolean {
        val expected = ComponentName(
            context,
            UwasuNotificationListenerService::class.java
        ).flattenToString()

        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()

        return enabledListeners.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
