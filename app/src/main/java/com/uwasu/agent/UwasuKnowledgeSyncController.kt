// app/src/main/java/com/uwasu/agent/UwasuKnowledgeSyncController.kt
package com.uwasu.agent

import android.app.Activity
import android.content.Intent
import android.net.Uri

/**
 * Small Activity-facing helper. Call onActivityResult/onActivityResult equivalent from
 * your Activity and pass the returned data and flags to acceptFolder().
 */
object UwasuKnowledgeSyncController {
    fun acceptFolder(activity: Activity, data: Intent?): UwasuKnowledgeAutoSync.SyncReport? {
        val uri: Uri = data?.data ?: return null
        val flags = data.flags
        return try {
            UwasuKnowledgeFolderAccess.persistReadPermission(activity, uri, flags)
            UwasuKnowledgeAutoSync.rememberFolder(activity, uri)
            UwasuKnowledgeAutoSync.syncFolder(activity, uri)
        } catch (_: SecurityException) {
            UwasuKnowledgeAutoSync.SyncReport(
                0, 0, 0, 0, 1, "Folder permission was not granted. Please select the folder again."
            )
        }
    }
}
