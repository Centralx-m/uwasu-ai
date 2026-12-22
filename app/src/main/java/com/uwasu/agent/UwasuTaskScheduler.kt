// app/src/main/java/com/uwasu/agent/UwasuTaskScheduler.kt
package com.uwasu.agent

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local reminder scheduler. It schedules user-visible reminders only.
 * It does not execute arbitrary commands or silently send messages/calls.
 */
object UwasuTaskScheduler {
    private const val PREFS = "uwasu_scheduled_tasks"
    private const val KEY_TASKS = "tasks"

    fun schedule(
        context: Context,
        id: Int,
        title: String,
        message: String,
        triggerAtMillis: Long,
        repeatDaily: Boolean = false
    ): Boolean {
        if (id <= 0 || title.isBlank() || triggerAtMillis <= System.currentTimeMillis()) {
            return false
        }
        val task = UwasuScheduledTask(
            id, title.take(120), message.take(1000), triggerAtMillis, repeatDaily, true
        )
        save(context, task)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = pendingIntent(context, task)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent
                )
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            return true
        } catch (_: SecurityException) {
            return false
        }
    }

    fun cancel(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, UwasuReminderReceiver::class.java).putExtra("task_id", id)
        val pi = PendingIntent.getBroadcast(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag()
        )
        alarmManager.cancel(pi)
        pi.cancel()
        remove(context, id)
    }

    fun list(context: Context): List<UwasuScheduledTask> {
        val array = readArray(context)
        return (0 until array.length()).mapNotNull { i ->
            array.optJSONObject(i)?.let(::fromJson)
        }.filter { it.enabled }.sortedBy { it.triggerAtMillis }
    }

    internal fun get(context: Context, id: Int): UwasuScheduledTask? =
        list(context).firstOrNull { it.id == id }

    internal fun rescheduleDaily(context: Context, task: UwasuScheduledTask) {
        val next = task.copy(triggerAtMillis = System.currentTimeMillis() + 24L * 60 * 60 * 1000)
        schedule(context, next.id, next.title, next.message, next.triggerAtMillis, true)
    }

    internal fun remove(context: Context, id: Int) {
        val old = readArray(context)
        val next = JSONArray()
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optInt("id") != id) next.put(item)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TASKS, next.toString()).apply()
    }

    private fun save(context: Context, task: UwasuScheduledTask) {
        val old = readArray(context)
        val next = JSONArray()
        var replaced = false
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optInt("id") == task.id) {
                next.put(toJson(task)); replaced = true
            } else next.put(item)
        }
        if (!replaced) next.put(toJson(task))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TASKS, next.toString()).apply()
    }

    private fun readArray(context: Context): JSONArray =
        runCatching {
            JSONArray(
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_TASKS, "[]") ?: "[]"
            )
        }.getOrElse { JSONArray() }

    private fun toJson(t: UwasuScheduledTask) = JSONObject().apply {
        put("id", t.id); put("title", t.title); put("message", t.message)
        put("triggerAtMillis", t.triggerAtMillis); put("repeatDaily", t.repeatDaily)
        put("enabled", t.enabled)
    }

    private fun fromJson(o: JSONObject) = UwasuScheduledTask(
        o.optInt("id"), o.optString("title"), o.optString("message"),
        o.optLong("triggerAtMillis"), o.optBoolean("repeatDaily"),
        o.optBoolean("enabled", true)
    )

    private fun pendingIntent(context: Context, task: UwasuScheduledTask): PendingIntent {
        val intent = Intent(context, UwasuReminderReceiver::class.java)
            .putExtra("task_id", task.id)
        return PendingIntent.getBroadcast(
            context, task.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag()
        )
    }

    private fun immutableFlag(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
}
