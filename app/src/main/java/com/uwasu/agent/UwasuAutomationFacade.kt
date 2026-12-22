// app/src/main/java/com/uwasu/agent/UwasuAutomationFacade.kt
package com.uwasu.agent

import android.content.Context
import java.text.DateFormat
import java.util.Date

object UwasuAutomationFacade {
    fun createReminder(
        context: Context,
        id: Int,
        title: String,
        message: String,
        atMillis: Long,
        repeatDaily: Boolean = false
    ): String {
        val ok = UwasuTaskScheduler.schedule(
            context, id, title, message, atMillis, repeatDaily
        )
        return if (ok) {
            "Reminder scheduled: $title"
        } else {
            "Could not schedule reminder. Check the time, notification settings, and alarm permissions."
        }
    }

    fun cancelReminder(context: Context, id: Int): String {
        UwasuTaskScheduler.cancel(context, id)
        return "Reminder $id cancelled."
    }

    fun listReminders(context: Context): String {
        val tasks = UwasuTaskScheduler.list(context)
        if (tasks.isEmpty()) return "There are no scheduled reminders."
        return tasks.joinToString("\n\n") {
            val whenText = DateFormat.getDateTimeInstance().format(Date(it.triggerAtMillis))
            "${it.id}. ${it.title}\n${it.message}\n$whenText" +
                if (it.repeatDaily) "\nRepeats daily" else ""
        }
    }
}
