// app/src/main/java/com/uwasu/agent/UwasuNotificationAccess.kt
package com.uwasu.agent

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService

object UwasuNotificationAccess {
    fun isEnabled(context: Context): Boolean {
        val expected = ComponentName(context, UwasuNotificationListenerService::class.java)
        val enabled = NotificationListenerService.getEnabledListenerPackages(context)
        return enabled.contains(expected.packageName) &&
            Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            )?.contains(expected.flattenToString()) == true
    }

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
