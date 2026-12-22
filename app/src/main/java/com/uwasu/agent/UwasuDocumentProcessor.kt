// app/src/main/java/com/uwasu/agent/UwasuDocumentProcessor.kt

package com.uwasu.agent

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Imports supported text-based documents into Uwasu's private knowledge folder.
 *
 * Supported: TXT, MD, CSV, JSON, XML, HTML.
 * PDF, DOCX, images and scanned documents need separate parsers/OCR and are
 * deliberately not treated as plain text.
 */
class UwasuDocumentProcessor(context: Context) {

    private val appContext = context.applicationContext
    private val knowledgeDirectory =
        File(appContext.filesDir, "uwasu/knowledge/documents")

    data class ImportedDocument(
        val id: String,
        val title: String,
        val fileName: String,
        val characterCount: Int,
        val importedAt: Long
    )

    fun import(uri: Uri, maxBytes: Long = DEFAULT_MAX_BYTES): ImportedDocument {
        require(maxBytes in 1..MAX_ALLOWED_BYTES) {
            "Maximum import size must be between 1 byte and 10 MB."
        }

        val name = displayName(uri) ?: "knowledge-${System.currentTimeMillis()}.txt"
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

        require(extension in SUPPORTED_EXTENSIONS) {
            "Unsupported file type .$extension. Supported: ${SUPPORTED_EXTENSIONS.joinToString()}."
        }

        if (!knowledgeDirectory.exists() && !knowledgeDirectory.mkdirs()) {
            throw IOException("Could not create the knowledge folder.")
        }

        val id = "doc_${System.currentTimeMillis()}_${name.hashCode().toUInt()}"
        val safeName = name.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .take(90).ifBlank { "document.txt" }
        val target = File(knowledgeDirectory, "${id}_$safeName")
        val temp = File(knowledgeDirectory, "${target.name}.tmp")

        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected document.")

            input.use { source ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > maxBytes) {
                            throw IOException("Document exceeds the ${maxBytes / (1024 * 1024)} MB import limit.")
                        }
                        output.write(buffer, 0, count)
                    }
                }
            }

            val raw = temp.readText(Charsets.UTF_8)
            val cleaned = cleanContent(raw, extension)
            if (cleaned.isBlank()) {
                throw IOException("The document contains no readable text.")
            }

            // Store normalized UTF-8 text, not arbitrary binary input.
            target.writeText(cleaned, Charsets.UTF_8)
            temp.delete()

            return ImportedDocument(
                id = id,
                title = name,
                fileName = target.name,
                characterCount = cleaned.length,
                importedAt = System.currentTimeMillis()
            )
        } catch (error: Exception) {
            temp.delete()
            target.delete()
            if (error is IOException) throw error
            throw IOException("Document import failed: ${error.message}", error)
        }
    }

    fun read(document: ImportedDocument): String {
        val file = safeDocumentFile(document.fileName)
            ?: throw IOException("Invalid document filename.")
        if (!file.isFile) throw IOException("Document not found.")
        return file.readText(Charsets.UTF_8)
    }

    fun list(): List<ImportedDocument> {
        val files = knowledgeDirectory.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".tmp") }
            .orEmpty()

        return files.map { file ->
            val text = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
            ImportedDocument(
                id = file.name.substringBefore('_', file.name),
                title = file.name.substringAfter('_').substringAfter('_'),
                fileName = file.name,
                characterCount = text.length,
                importedAt = file.lastModified()
            )
        }.sortedByDescending { it.importedAt }
    }

    fun delete(fileName: String): Boolean {
        val file = safeDocumentFile(fileName) ?: return false
        return !file.exists() || file.delete()
    }

    fun knowledgeDirectory(): File = knowledgeDirectory

    private fun safeDocumentFile(fileName: String): File? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\')) {
            return null
        }
        val file = File(knowledgeDirectory, fileName).canonicalFile
        return file.takeIf { it.parentFile == knowledgeDirectory.canonicalFile }
    }

    private fun displayName(uri: Uri): String? {
        return appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index) else null
        }
    }

    private fun cleanContent(raw: String, extension: String): String {
        val text = if (extension == "html" || extension == "htm") {
            raw.replace(Regex("(?is)<script\\b.*?</script>"), " ")
                .replace(Regex("(?is)<style\\b.*?</style>"), " ")
                .replace(Regex("(?s)<[^>]+>"), " ")
                .replace("&nbsp;", " ", ignoreCase = true)
                .replace("&amp;", "&", ignoreCase = true)
                .replace("&lt;", "<", ignoreCase = true)
                .replace("&gt;", ">", ignoreCase = true)
                .replace("&quot;", "\"", ignoreCase = true)
        } else {
            raw
        }

        return text.replace('\u0000', ' ')
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    companion object {
        private const val DEFAULT_MAX_BYTES = 2L * 1024L * 1024L
        private const val MAX_ALLOWED_BYTES = 10L * 1024L * 1024L
        private val SUPPORTED_EXTENSIONS =
            setOf("txt", "md", "csv", "json", "xml", "html", "htm")
    }
}
