// app/src/main/java/com/uwasu/agent/UwasuReminderReceiver.kt
package com.uwasu.agent

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class UwasuReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("task_id", -1)
        if (id <= 0) return
        val task = UwasuTaskScheduler.get(context, id) ?: return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "uwasu_reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId, "Uwasu reminders", NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Reminders scheduled by Uwasu" }
            )
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(task.title)
            .setContentText(task.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(task.message))
            .setAutoCancel(true)
            .build()
        manager.notify(task.id, notification)

        if (task.repeatDaily) {
            UwasuTaskScheduler.rescheduleDaily(context, task)
        } else {
            UwasuTaskScheduler.remove(context, id)
        }
    }
}
