
// app/src/main/java/com/uwasu/agent/UwasuVoiceModelImportActivity.kt
package com.uwasu.agent

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream

class UwasuVoiceModelImportActivity : Activity() {

    private lateinit var manager: UwasuVoiceModelManager
    private lateinit var statusText: TextView
    private lateinit var modelText: TextView
    private lateinit var configText: TextView

    private var modelImported = false
    private var configImported = false

    companion object {
        private const val REQUEST_MODEL = 7101
        private const val REQUEST_CONFIG = 7102

        private const val MODEL_FILE = "uwasu_voice_model.bin"
        private const val CONFIG_FILE = "uwasu_voice_config.json"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        manager = UwasuVoiceModelManager(this)

        buildInterface()
        refreshStatus()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
        }

        val title = TextView(this).apply {
            text = "UWASU VOICE MODEL"
            textSize = 23f
            gravity = Gravity.CENTER
        }

        val description = TextView(this).apply {
            text = "Import compatible offline speech-model files from your phone."
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 24)
        }

        statusText = TextView(this).apply {
            textSize = 15f
            setPadding(0, 12, 0, 20)
        }

        modelText = TextView(this).apply {
            text = "Model file: Not selected"
            textSize = 14f
        }

        configText = TextView(this).apply {
            text = "Configuration file: Not selected"
            textSize = 14f
            setPadding(0, 12, 0, 20)
        }

        val modelButton = Button(this).apply {
            text = "SELECT MODEL FILE"
            setOnClickListener {
                selectFile(REQUEST_MODEL)
            }
        }

        val configButton = Button(this).apply {
            text = "SELECT CONFIGURATION FILE"
            setOnClickListener {
                selectFile(REQUEST_CONFIG)
            }
        }

        val registerButton = Button(this).apply {
            text = "REGISTER LOCAL MODEL"
            setOnClickListener {
                registerModel()
            }
        }

        val refreshButton = Button(this).apply {
            text = "REFRESH MODEL STATUS"
            setOnClickListener {
                refreshStatus()
            }
        }

        val closeButton = Button(this).apply {
            text = "CLOSE"
            setOnClickListener {
                finish()
            }
        }

        listOf(
            title,
            description,
            statusText,
            modelText,
            configText,
            modelButton,
            configButton,
            registerButton,
            refreshButton,
            closeButton
        ).forEach { view ->
            root.addView(
                view,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 10
                }
            )
        }

        setContentView(root)
    }

    private fun selectFile(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            startActivityForResult(intent, requestCode)
        } catch (exception: Exception) {
            statusText.text = "Unable to open the file picker."
        }
    }

    @Deprecated("Uses Android's compatible document-picker callback.")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK) return

        val uri = data?.data ?: return

        when (requestCode) {
            REQUEST_MODEL -> {
                importFile(uri, MODEL_FILE) {
                    modelImported = true
                    modelText.text = "Model file: Imported"
                }
            }

            REQUEST_CONFIG -> {
                importFile(uri, CONFIG_FILE) {
                    configImported = true
                    configText.text = "Configuration file: Imported"
                }
            }
        }
    }

    private fun importFile(
        uri: Uri,
        destinationName: String,
        onSuccess: () -> Unit
    ) {
        val destination = File(
            manager.getModelDirectory(),
            destinationName
        )

        val temporary = File(
            manager.getModelDirectory(),
            "$destinationName.tmp"
        )

        try {
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Cannot read selected file.")

            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    source.copyTo(output)
                    output.fd.sync()
                }
            }

            if (!temporary.isFile || temporary.length() <= 0L) {
                throw IllegalStateException("Selected file is empty.")
            }

            if (destination.exists() && !destination.delete()) {
                throw IllegalStateException("Cannot replace existing file.")
            }

            if (!temporary.renameTo(destination)) {
                throw IllegalStateException("Cannot save imported file.")
            }

            onSuccess()
            statusText.text = "File imported successfully."
        } catch (exception: Exception) {
            temporary.delete()
            statusText.text =
                "Import failed: ${exception.message ?: "Unknown error"}"
        }
    }

    private fun registerModel() {
        if (!modelImported || !configImported) {
            statusText.text =
                "Please import both the model and configuration files."
            return
        }

        val registered = manager.registerModel(
            name = "Uwasu Local Voice Model",
            version = "1.0",
            modelFileName = MODEL_FILE,
            configFileName = CONFIG_FILE
        )

        statusText.text = if (registered) {
            "Model files registered. A compatible speech engine is still required."
        } else {
            "Registration failed. Check that both files are valid and available."
        }

        refreshStatus()
    }

    private fun refreshStatus() {
        val info = manager.inspect()

        statusText.text = buildString {
            append("Model status: ${info.status}\n")
            append(info.message)

            if (info.modelSizeBytes > 0L) {
                append("\nModel size: ${info.modelSizeBytes / (1024 * 1024)} MB")
            }
        }

        if (info.status == VoiceModelStatus.READY) {
            modelImported = true
            configImported = true
            modelText.text = "Model file: Imported"
            configText.text = "Configuration file: Imported"
        }
    }
}
