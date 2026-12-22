
// app/src/main/java/com/uwasu/agent/UwasuKnowledgeImportActivity.kt

package com.uwasu.agent

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.ByteArrayOutputStream
import java.util.Locale

class UwasuKnowledgeImportActivity : Activity() {

    companion object {
        private const val REQUEST_DOCUMENT = 8101
        private const val MAX_FILE_SIZE = 2 * 1024 * 1024
    }

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createInterface()
    }

    private fun createInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(0xFF071225.toInt())
        }

        val heading = TextView(this).apply {
            text = "UWASU KNOWLEDGE CENTER"
            textSize = 22f
            setTextColor(0xFF00D9FF.toInt())
            gravity = Gravity.CENTER
        }

        val description = TextView(this).apply {
            text = """
                Teach Uwasu using documents stored on your phone.

                Supported formats:
                TXT, MD, JSON, CSV, XML and HTML.

                Imported text is stored locally on your device.
                Maximum file size: 2 MB.
            """.trimIndent()
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 24, 0, 24)
        }

        val importButton = Button(this).apply {
            text = "SELECT KNOWLEDGE FILE"
            setOnClickListener {
                openDocumentPicker()
            }
        }

        val memoryButton = Button(this).apply {
            text = "VIEW MEMORY STATUS"
            setOnClickListener {
                statusText.text =
                    "Saved knowledge entries: ${UwasuMemory.count(this@UwasuKnowledgeImportActivity)}"
            }
        }

        statusText = TextView(this).apply {
            text = "Uwasu is ready to receive knowledge."
            textSize = 14f
            setTextColor(0xFF80E8FF.toInt())
            setPadding(0, 24, 0, 24)
        }

        val backButton = Button(this).apply {
            text = "BACK"
            setOnClickListener {
                finish()
            }
        }

        root.addView(heading)
        root.addView(description)
        root.addView(importButton)
        root.addView(memoryButton)
        root.addView(statusText)
        root.addView(backButton)

        val scroll = ScrollView(this).apply {
            addView(
                root,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        setContentView(scroll)
    }

    private fun openDocumentPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }

        try {
            startActivityForResult(intent, REQUEST_DOCUMENT)
        } catch (error: Exception) {
            statusText.text =
                "Unable to open file picker: ${error.message}"
        }
    }

    @Deprecated("Uses the compatible Android document picker result API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (
            requestCode != REQUEST_DOCUMENT ||
            resultCode != RESULT_OK
        ) return

        val uri = data?.data ?: return

        importDocument(uri)
    }

    private fun importDocument(uri: Uri) {
        try {
            val fileName = getFileName(uri)
                ?: "phone_document.txt"

            val extension = fileName
                .substringAfterLast(".", "")
                .lowercase(Locale.ROOT)

            val supported = setOf(
                "txt",
                "md",
                "json",
                "csv",
                "xml",
                "html"
            )

            if (extension !in supported) {
                statusText.text =
                    "Unsupported file format: .$extension"
                return
            }

            val input = contentResolver.openInputStream(uri)
                ?: throw Exception("Cannot open selected document.")

            val bytes = input.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0

                while (true) {
                    val count = stream.read(buffer)
                    if (count == -1) break

                    total += count

                    if (total > MAX_FILE_SIZE) {
                        throw Exception("File exceeds the 2 MB limit.")
                    }

                    output.write(buffer, 0, count)
                }

                output.toByteArray()
            }

            val content = bytes.toString(Charsets.UTF_8)
                .removePrefix("\uFEFF")
                .trim()

            if (content.isBlank()) {
                statusText.text = "The selected document is empty."
                return
            }

            val title = fileName.substringBeforeLast(
                ".",
                fileName
            )

            val result = UwasuMemory.remember(
                applicationContext,
                title,
                content,
                "phone_file:$fileName"
            )

            statusText.text = result

        } catch (error: Exception) {
            statusText.text =
                "Import failed: ${error.message ?: "Unknown error"}"
        }
    }

    private fun getFileName(uri: Uri): String? {
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )

                if (index >= 0) {
                    return cursor.getString(index)
                }
            }
        }

        return uri.lastPathSegment
            ?.substringAfterLast("/")
    }
}
