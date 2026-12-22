// app/src/main/java/com/uwasu/agent/UwasuScheduledTask.kt
package com.uwasu.agent

data class UwasuScheduledTask(
    val id: Int,
    val title: String,
    val message: String,
    val triggerAtMillis: Long,
    val repeatDaily: Boolean,
    val enabled: Boolean = true
)
