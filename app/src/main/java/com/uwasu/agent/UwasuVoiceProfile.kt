
// app/src/main/java/com/uwasu/agent/UwasuVoiceProfile.kt

package com.uwasu.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class VoiceSample(
    val id: String,
    val fileName: String,
    val durationSeconds: Int,
    val createdAt: Long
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
            metadataFile.writeText("[]")
        }
    }

    @Synchronized
    fun addSample(
        sourceFile: File,
        durationSeconds: Int
    ): VoiceSample? {

        if (!sourceFile.exists() || !sourceFile.isFile) {
            return null
        }

        if (sourceFile.length() <= 0L || durationSeconds <= 0) {
            return null
        }

        val id = "voice_${System.currentTimeMillis()}"
        val fileName = "$id.m4a"
        val destination = File(samplesDirectory, fileName)

        return try {
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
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

            if (File(samplesDirectory, sample.fileName).exists()) {
                result.add(sample)
            }
        }

        return result
    }

    @Synchronized
    fun getSampleFile(id: String): File? {
        val sample = getSamples().firstOrNull { it.id == id }
            ?: return null

        return File(samplesDirectory, sample.fileName)
            .takeIf { it.exists() }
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
                File(samplesDirectory, fileName).delete()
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
            file.delete()
        }

        writeMetadata(JSONArray())
    }

    fun sampleCount(): Int = getSamples().size

    private fun readMetadata(): JSONArray {
        return try {
            if (!metadataFile.exists()) JSONArray()
            else JSONArray(metadataFile.readText())
        } catch (exception: Exception) {
            JSONArray()
        }
    }

    private fun writeMetadata(data: JSONArray) {
        val temporaryFile = File(
            profileDirectory,
            "voice_samples.tmp"
        )

        temporaryFile.writeText(data.toString())

        if (!temporaryFile.renameTo(metadataFile)) {
            metadataFile.writeText(data.toString())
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
