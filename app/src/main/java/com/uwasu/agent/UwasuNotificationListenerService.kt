// app/src/main/java/com/uwasu/agent/UwasuNotificationListenerService.kt
package com.uwasu.agent

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.content.pm.PackageManager
import android.os.Build

/**
 * Runs only after the user explicitly enables notification access in Android Settings.
 * Stores a short local history. It does not reply, click, dismiss, or forward notifications.
 */
class UwasuNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        val extras = notification.extras
        val title = extras?.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras?.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appName = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName)

        val entry = UwasuNotificationEntry(
            id = "${sbn.packageName}:${sbn.key}",
            packageName = sbn.packageName,
            appName = appName,
            title = title.take(300),
            text = text.take(1500),
            postedAt = sbn.postTime,
            ongoing = notification.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0
        )
        UwasuNotificationStore.add(applicationContext, entry)
    }
}
