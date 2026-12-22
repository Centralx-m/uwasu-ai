// app/src/main/java/com/uwasu/agent/UwasuKnowledgeFolderAccess.kt
package com.uwasu.agent

import android.app.Activity
import android.content.Intent
import android.net.Uri

/**
 * Launch this picker from an Activity. The user chooses a folder Uwasu is allowed to index.
 */
object UwasuKnowledgeFolderAccess {
    const val REQUEST_KNOWLEDGE_FOLDER = 7401

    fun createFolderPicker(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )

    fun persistReadPermission(activity: Activity, uri: Uri, returnedFlags: Int) {
        val readFlag = returnedFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION
        if (readFlag != 0) {
            activity.contentResolver.takePersistableUriPermission(uri, readFlag)
        }
    }
}
