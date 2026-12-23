// app/src/main/java/com/uwasu/agent/UwasuLocalModelStore.kt

package com.uwasu.agent

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Keeps the selected .litertlm model in app-private storage.
 *
 * The user must obtain a compatible LiteRT-LM model separately and import it
 * with Android's document picker. This class does not download models.
 */
class UwasuLocalModelStore(context: Context) {

    private val appContext = context.applicationContext
    private val modelDirectory = File(appContext.filesDir, "uwasu/models")

    data class ModelStatus(
        val installed: Boolean,
        val path: String?,
        val sizeBytes: Long,
        val message: String
    )

    fun inspect(): ModelStatus {
        val model = File(modelDirectory, MODEL_FILE_NAME)
        return if (model.isFile && model.length() > 0L) {
            ModelStatus(
                installed = true,
                path = model.absolutePath,
                sizeBytes = model.length(),
                message = "A local model file is installed. Runtime compatibility still needs checking."
            )
        } else {
            ModelStatus(
                installed = false,
                path = null,
                sizeBytes = 0L,
                message = "No LiteRT-LM model is installed."
            )
        }
    }

    @Throws(IOException::class)
    fun importModel(uri: Uri): ModelStatus {
        val mimeOrName = appContext.contentResolver.getType(uri).orEmpty()
        val displayName = queryDisplayName(uri).orEmpty()

        if (
            !displayName.endsWith(".litertlm", ignoreCase = true) &&
            !mimeOrName.contains("octet-stream", ignoreCase = true)
        ) {
            throw IOException("Choose a LiteRT-LM .litertlm model file.")
        }

        if (!modelDirectory.exists() && !modelDirectory.mkdirs()) {
            throw IOException("Could not create the model storage directory.")
        }

        val temporary = File(modelDirectory, "$MODEL_FILE_NAME.tmp")
        val destination = File(modelDirectory, MODEL_FILE_NAME)
        val backup = File(modelDirectory, "$MODEL_FILE_NAME.backup")

        try {
            temporary.delete()
            backup.delete()

            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Android could not open the selected file.")

            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    source.copyTo(output)
                    output.fd.sync()
                }
            }

            if (!temporary.isFile || temporary.length() == 0L) {
                throw IOException("The selected model file is empty.")
            }

            // Keep the previous model until the new file is safely in place.
            if (destination.exists() && !destination.renameTo(backup)) {
                throw IOException("Could not safely preserve the previous model.")
            }

            try {
                if (!temporary.renameTo(destination)) {
                    temporary.copyTo(destination, overwrite = false)
                    temporary.delete()
                }
            } catch (replaceError: Exception) {
                destination.delete()
                if (backup.exists()) backup.renameTo(destination)
                throw replaceError
            }

            backup.delete()
            return inspect()
        } catch (error: Exception) {
            temporary.delete()
            if (backup.exists() && !destination.exists()) {
                backup.renameTo(destination)
            }
            if (error is IOException) throw error
            throw IOException("Model import failed: ${error.message}", error)
        }
    }

    fun deleteModel(): Boolean {
        val model = File(modelDirectory, MODEL_FILE_NAME)
        return !model.exists() || model.delete()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return appContext.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(
                    android.provider.OpenableColumns.DISPLAY_NAME
                )
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }

    companion object {
        const val MODEL_FILE_NAME = "uwasu-model.litertlm"
    }
}
