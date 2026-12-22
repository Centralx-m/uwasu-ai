// app/src/main/java/com/uwasu/agent/UwasuNotificationEntry.kt
package com.uwasu.agent

data class UwasuNotificationEntry(
    val id: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val ongoing: Boolean
)
