// app/src/main/java/com/uwasu/agent/UwasuKnowledgeFileObserver.kt

package com.uwasu.agent

import android.os.FileObserver
import java.io.File

/**
 * Watches Uwasu's private imported-document directory for file changes.
 *
 * Android may stop observers when the process is killed. This is a convenience
 * signal, not a durable background service. The index reads current files on
 * each search, so no separate index rebuild is required.
 */
@Suppress("DEPRECATION")
class UwasuKnowledgeFileObserver(
    directory: File,
    private val onChanged: (path: String?, event: Int) -> Unit
) : FileObserver(
    directory,
    CREATE or CLOSE_WRITE or MOVED_TO or DELETE or MOVED_FROM
) {
    override fun onEvent(event: Int, path: String?) {
        onChanged(path, event)
    }
}
