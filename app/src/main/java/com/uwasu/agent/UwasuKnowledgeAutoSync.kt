// app/src/main/java/com/uwasu/agent/UwasuKnowledgeAutoSync.kt
package com.uwasu.agent

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.security.MessageDigest

/**
 * User-authorized folder synchronizer.
 *
 * This is event-triggered sync, not a background daemon: call syncFolder() after the user
 * selects a folder, when Uwasu opens, or from a user-visible "Sync knowledge" action.
 */
object UwasuKnowledgeAutoSync {
    private const val TAG = "UwasuKnowledgeSync"
    private const val PREFS = "uwasu_knowledge_sync"
    private const val MAX_FILE_BYTES = 1_500_000L
    private const val MAX_FILES_PER_RUN = 300
    private const val MAX_DEPTH = 8
    private val allowedExtensions = setOf("txt", "md", "csv", "json", "xml", "html", "htm")

    data class SyncReport(
        val scanned: Int,
        val imported: Int,
        val unchanged: Int,
        val skipped: Int,
        val errors: Int,
        val message: String
    )

    fun rememberFolder(context: Context, treeUri: Uri) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("tree_uri", treeUri.toString()).apply()
    }

    fun savedFolder(context: Context): Uri? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("tree_uri", null)?.let(Uri::parse)

    fun syncSavedFolder(context: Context): SyncReport {
        val uri = savedFolder(context)
            ?: return SyncReport(0, 0, 0, 0, 0, "No knowledge folder selected.")
        return syncFolder(context, uri)
    }

    fun syncFolder(context: Context, treeUri: Uri): SyncReport {
        var scanned = 0
        var imported = 0
        var unchanged = 0
        var skipped = 0
        var errors = 0
        val resolver = context.contentResolver
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val visited = HashSet<String>()

        fun walk(parentDocumentId: String, depth: Int) {
            if (depth > MAX_DEPTH || scanned >= MAX_FILES_PER_RUN) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri, parentDocumentId
            )
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val cursor = try {
                resolver.query(childrenUri, projection, null, null, null)
            } catch (e: Exception) {
                errors++
                Log.w(TAG, "Unable to list folder", e)
                null
            } ?: return

            cursor.use {
                val idCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (it.moveToNext() && scanned < MAX_FILES_PER_RUN) {
                    val id = it.getString(idCol) ?: continue
                    if (!visited.add(id)) continue
                    val name = it.getString(nameCol) ?: "document"
                    val mime = it.getString(mimeCol).orEmpty()
                    val size = if (sizeCol >= 0 && !it.isNull(sizeCol)) it.getLong(sizeCol) else -1L
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(id, depth + 1)
                        continue
                    }
                    scanned++
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext !in allowedExtensions || size > MAX_FILE_BYTES) {
                        skipped++
                        continue
                    }
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    try {
                        val text = resolver.openInputStream(docUri)?.use { input ->
                            if (size > MAX_FILE_BYTES) null
                            else BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                                val out = StringBuilder()
                                val buffer = CharArray(8192)
                                var total = 0
                                while (true) {
                                    val n = reader.read(buffer)
                                    if (n <= 0) break
                                    total += n
                                    if (total > MAX_FILE_BYTES) return@use null
                                    out.append(buffer, 0, n)
                                }
                                out.toString()
                            }
                        }
                        if (text.isNullOrBlank()) {
                            skipped++
                            continue
                        }
                        val digest = sha256(text)
                        val key = "hash_${sha256(id)}"
                        if (prefs.getString(key, null) == digest) {
                            unchanged++
                            continue
                        }
                        UwasuMemory.remember(
                            context,
                            title = name,
                            content = text,
                            source = "folder-sync:$treeUri"
                        )
                        prefs.edit().putString(key, digest).apply()
                        imported++
                    } catch (e: Exception) {
                        errors++
                        Log.w(TAG, "Could not import $name", e)
                    }
                }
            }
        }

        try {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            walk(rootId, 0)
        } catch (e: Exception) {
            errors++
            Log.w(TAG, "Folder sync failed", e)
        }

        val message = "Scanned $scanned · imported $imported · unchanged $unchanged · skipped $skipped · errors $errors"
        return SyncReport(scanned, imported, unchanged, skipped, errors, message)
    }

    fun clearSyncIndex(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
