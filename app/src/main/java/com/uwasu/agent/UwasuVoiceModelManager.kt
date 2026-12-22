
// app/src/main/java/com/uwasu/agent/UwasuVoiceModelManager.kt
package com.uwasu.agent

import android.content.Context
import org.json.JSONObject
import java.io.File

enum class VoiceModelStatus {
    NOT_INSTALLED,
    INCOMPLETE,
    READY,
    ERROR
}

data class VoiceModelInfo(
    val name: String,
    val version: String,
    val modelFile: String,
    val configFile: String,
    val status: VoiceModelStatus,
    val modelSizeBytes: Long,
    val message: String
)

/**
 * Manages locally installed Uwasu speech models.
 *
 * This class does not download models or pretend to execute them.
 * A compatible inference engine must be integrated separately.
 */
class UwasuVoiceModelManager(context: Context) {

    private val appContext = context.applicationContext

    private val modelDirectory = File(
        appContext.filesDir,
        "uwasu/voice_models"
    )

    private val manifestFile = File(
        modelDirectory,
        "model_manifest.json"
    )

    init {
        modelDirectory.mkdirs()
    }

    @Synchronized
    fun getModelDirectory(): File {
        modelDirectory.mkdirs()
        return modelDirectory
    }

    @Synchronized
    fun getManifestFile(): File = manifestFile

    @Synchronized
    fun inspect(): VoiceModelInfo {
        if (!modelDirectory.exists()) {
            return result(
                VoiceModelStatus.NOT_INSTALLED,
                "No local voice model is installed."
            )
        }

        if (!manifestFile.isFile) {
            return result(
                VoiceModelStatus.NOT_INSTALLED,
                "Import a compatible local speech model to continue."
            )
        }

        return try {
            val manifest = JSONObject(manifestFile.readText())

            val name = manifest.optString("name", "")
            val version = manifest.optString("version", "")
            val modelFileName = manifest.optString("modelFile", "")
            val configFileName = manifest.optString("configFile", "")

            if (
                name.isBlank() ||
                version.isBlank() ||
                !isSafeFileName(modelFileName) ||
                !isSafeFileName(configFileName)
            ) {
                return result(
                    VoiceModelStatus.ERROR,
                    "The model manifest is invalid."
                )
            }

            val modelFile = File(modelDirectory, modelFileName)
            val configFile = File(modelDirectory, configFileName)

            if (!modelFile.isFile || !configFile.isFile) {
                return VoiceModelInfo(
                    name,
                    version,
                    modelFileName,
                    configFileName,
                    VoiceModelStatus.INCOMPLETE,
                    modelFile.length(),
                    "Model files are missing or incomplete."
                )
            }

            if (modelFile.length() <= 0L || configFile.length() <= 0L) {
                return VoiceModelInfo(
                    name,
                    version,
                    modelFileName,
                    configFileName,
                    VoiceModelStatus.INCOMPLETE,
                    modelFile.length(),
                    "One or more model files are empty."
                )
            }

            VoiceModelInfo(
                name,
                version,
                modelFileName,
                configFileName,
                VoiceModelStatus.READY,
                modelFile.length(),
                "Model files are present. An inference engine is still required."
            )
        } catch (exception: Exception) {
            result(
                VoiceModelStatus.ERROR,
                "Could not read the model manifest."
            )
        }
    }

    /**
     * Registers files already copied into the private model directory.
     * It does not install or execute an incompatible model.
     */
    @Synchronized
    fun registerModel(
        name: String,
        version: String,
        modelFileName: String,
        configFileName: String
    ): Boolean {
        if (
            name.isBlank() ||
            version.isBlank() ||
            !isSafeFileName(modelFileName) ||
            !isSafeFileName(configFileName)
        ) {
            return false
        }

        val modelFile = File(modelDirectory, modelFileName)
        val configFile = File(modelDirectory, configFileName)

        if (
            !modelFile.isFile ||
            !configFile.isFile ||
            modelFile.length() <= 0L ||
            configFile.length() <= 0L
        ) {
            return false
        }

        return try {
            val manifest = JSONObject().apply {
                put("name", name)
                put("version", version)
                put("modelFile", modelFileName)
                put("configFile", configFileName)
                put("registeredAt", System.currentTimeMillis())
            }

            val temporary = File(
                modelDirectory,
                "model_manifest.tmp"
            )

            temporary.writeText(manifest.toString())

            if (!temporary.renameTo(manifestFile)) {
                manifestFile.writeText(manifest.toString())
                temporary.delete()
            }

            true
        } catch (exception: Exception) {
            false
        }
    }

    @Synchronized
    fun getModelFile(): File? {
        val info = inspect()

        if (info.status != VoiceModelStatus.READY) {
            return null
        }

        return File(modelDirectory, info.modelFile)
    }

    @Synchronized
    fun getConfigFile(): File? {
        val info = inspect()

        if (info.status != VoiceModelStatus.READY) {
            return null
        }

        return File(modelDirectory, info.configFile)
    }

    @Synchronized
    fun removeModel(): Boolean {
        return try {
            manifestFile.delete()

            modelDirectory.listFiles()?.forEach { file ->
                if (file.isFile && file.name != "model_manifest.json") {
                    file.delete()
                }
            }

            true
        } catch (exception: Exception) {
            false
        }
    }

    private fun isSafeFileName(value: String): Boolean {
        return value.isNotBlank() &&
            value.matches(Regex("""[a-zA-Z0-9_.-]{1,120}""")) &&
            value != "." &&
            value != ".."
    }

    private fun result(
        status: VoiceModelStatus,
        message: String
    ): VoiceModelInfo {
        return VoiceModelInfo(
            name = "",
            version = "",
            modelFile = "",
            configFile = "",
            status = status,
            modelSizeBytes = 0L,
            message = message
        )
    }
}
