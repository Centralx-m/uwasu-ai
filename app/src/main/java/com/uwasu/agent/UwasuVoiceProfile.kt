
// app/src/main/java/com/uwasu/agent/UwasuVoiceProfile.kt
package com.uwasu.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class VoiceSample(
    val id: String,
    val fileName: String,
    val durationSeconds: Int,
    val createdAt: Long
)

data class VoiceProfileInfo(
    val sampleCount: Int,
    val totalDurationSeconds: Long,
    val totalSizeBytes: Long,
    val readyForModel: Boolean
)

class UwasuVoiceProfile(context: Context) {

    private val appContext = context.applicationContext

    private val profileDirectory = File(
        appContext.filesDir,
        "uwasu/voice_profile"
    )

    private val samplesDirectory = File(
        profileDirectory,
        "samples"
    )

    private val metadataFile = File(
        profileDirectory,
        "voice_samples.json"
    )

    init {
        profileDirectory.mkdirs()
        samplesDirectory.mkdirs()

        if (!metadataFile.exists()) {
            writeMetadata(JSONArray())
        }
    }

    @Synchronized
    fun addSample(
        sourceFile: File,
        durationSeconds: Int
    ): VoiceSample? {

        if (!sourceFile.exists() ||
            !sourceFile.isFile ||
            sourceFile.length() <= 0L ||
            durationSeconds <= 0
        ) {
            return null
        }

        if (durationSeconds > 300) return null

        val id = "voice_${UUID.randomUUID()}"
        val fileName = "$id.m4a"
        val destination = File(samplesDirectory, fileName)

        return try {
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }

            if (!destination.exists() || destination.length() <= 0L) {
                destination.delete()
                return null
            }

            val sample = VoiceSample(
                id = id,
                fileName = fileName,
                durationSeconds = durationSeconds,
                createdAt = System.currentTimeMillis()
            )

            val samples = readMetadata()
            samples.put(sample.toJson())
            writeMetadata(samples)

            sample
        } catch (exception: Exception) {
            destination.delete()
            null
        }
    }

    @Synchronized
    fun getSamples(): List<VoiceSample> {
        val samples = readMetadata()
        val result = mutableListOf<VoiceSample>()

        for (index in 0 until samples.length()) {
            val item = samples.optJSONObject(index) ?: continue
            val sample = item.toVoiceSample() ?: continue

            if (isSafeFileName(sample.fileName)) {
                val file = File(samplesDirectory, sample.fileName)

                if (file.isFile && file.length() > 0L) {
                    result.add(sample)
                }
            }
        }

        return result
    }

    @Synchronized
    fun getSampleFile(id: String): File? {
        val sample = getSamples().firstOrNull {
            it.id == id
        } ?: return null

        return File(samplesDirectory, sample.fileName)
            .takeIf { it.isFile && it.length() > 0L }
    }

    @Synchronized
    fun deleteSample(id: String): Boolean {
        val samples = readMetadata()
        val updated = JSONArray()
        var deleted = false

        for (index in 0 until samples.length()) {
            val item = samples.optJSONObject(index) ?: continue

            if (item.optString("id") == id) {
                val fileName = item.optString("fileName")

                if (isSafeFileName(fileName)) {
                    File(samplesDirectory, fileName).delete()
                }

                deleted = true
            } else {
                updated.put(item)
            }
        }

        writeMetadata(updated)
        return deleted
    }

    @Synchronized
    fun clearProfile() {
        samplesDirectory.listFiles()?.forEach { file ->
            if (file.isFile) file.delete()
        }

        writeMetadata(JSONArray())
    }

    @Synchronized
    fun sampleCount(): Int = getSamples().size

    @Synchronized
    fun getProfileInfo(): VoiceProfileInfo {
        val samples = getSamples()

        val totalDuration = samples.sumOf {
            it.durationSeconds.toLong()
        }

        val totalSize = samples.sumOf { sample ->
            getSampleFile(sample.id)?.length() ?: 0L
        }

        // This indicates sufficient recorded material for further
        // model evaluation, not that cloning is already implemented.
        val ready = samples.size >= 5 && totalDuration >= 60

        return VoiceProfileInfo(
            sampleCount = samples.size,
            totalDurationSeconds = totalDuration,
            totalSizeBytes = totalSize,
            readyForModel = ready
        )
    }

    fun getSamplesDirectory(): File = samplesDirectory

    private fun isSafeFileName(fileName: String): Boolean {
        return fileName.matches(
            Regex("""voice_[a-fA-F0-9-]+\.m4a""")
        )
    }

    private fun readMetadata(): JSONArray {
        return try {
            if (!metadataFile.exists()) {
                JSONArray()
            } else {
                JSONArray(metadataFile.readText())
            }
        } catch (exception: Exception) {
            JSONArray()
        }
    }

    private fun writeMetadata(data: JSONArray) {
        val temporaryFile = File(
            profileDirectory,
            "voice_samples.tmp"
        )

        try {
            temporaryFile.writeText(data.toString())

            if (!temporaryFile.renameTo(metadataFile)) {
                metadataFile.writeText(data.toString())
                temporaryFile.delete()
            }
        } catch (exception: Exception) {
            temporaryFile.delete()
        }
    }

    private fun VoiceSample.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("fileName", fileName)
            put("durationSeconds", durationSeconds)
            put("createdAt", createdAt)
        }
    }

    private fun JSONObject.toVoiceSample(): VoiceSample? {
        return try {
            VoiceSample(
                id = getString("id"),
                fileName = getString("fileName"),
                durationSeconds = getInt("durationSeconds"),
                createdAt = getLong("createdAt")
            )
        } catch (exception: Exception) {
            null
        }
    }
}
