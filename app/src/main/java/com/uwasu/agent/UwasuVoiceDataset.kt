// app/src/main/java/com/uwasu/agent/UwasuVoiceDataset.kt

package com.uwasu.agent

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds a local dataset from voice samples the user owns or is authorized to use.
 *
 * This stores and validates source samples. It does NOT train or clone a voice.
 */
class UwasuVoiceDataset(context: Context) {

    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, "uwasu/voice_cloning")
    private val samplesDir = File(root, "samples")
    private val manifestFile = File(root, "dataset.json")

    data class Sample(
        val id: String,
        val fileName: String,
        val durationSeconds: Int,
        val createdAt: Long,
        val language: String,
        val consentConfirmed: Boolean
    )

    data class DatasetStatus(
        val sampleCount: Int,
        val totalDurationSeconds: Int,
        val totalBytes: Long,
        val consentConfirmed: Boolean,
        val message: String
    )

    init {
        ensureDirectories()
    }

    @Synchronized
    fun addAuthorizedSample(
        source: File,
        durationSeconds: Int,
        language: String,
        userConfirmsOwnershipOrPermission: Boolean
    ): Sample {
        require(userConfirmsOwnershipOrPermission) {
            "Confirm that you own this voice or have permission to use it."
        }
        require(source.isFile && source.length() > 0L) {
            "The selected voice sample is missing or empty."
        }
        require(durationSeconds in 2..300) {
            "Voice samples must be between 2 and 300 seconds."
        }
        require(language.isNotBlank()) {
            "Enter the sample language, for example English or Hausa."
        }

        ensureDirectories()

        val id = UUID.randomUUID().toString()
        val fileName = "sample_$id${source.extension.takeIf { it.isNotBlank() }?.let { ".$it" } ?: ".audio"}"
        val destination = File(samplesDir, fileName)

        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }

        val sample = Sample(
            id = id,
            fileName = fileName,
            durationSeconds = durationSeconds,
            createdAt = System.currentTimeMillis(),
            language = language.trim(),
            consentConfirmed = true
        )

        val all = readSamples().toMutableList()
        all.add(sample)
        writeSamples(all)

        return sample
    }

    @Synchronized
    fun samples(): List<Sample> = readSamples()

    @Synchronized
    fun sampleFile(sample: Sample): File? {
        if (!isSafeName(sample.fileName)) return null
        return File(samplesDir, sample.fileName).takeIf { it.isFile }
    }

    @Synchronized
    fun removeSample(id: String): Boolean {
        val all = readSamples().toMutableList()
        val target = all.firstOrNull { it.id == id } ?: return false
        if (!isSafeName(target.fileName)) return false

        File(samplesDir, target.fileName).delete()
        all.removeAll { it.id == id }
        writeSamples(all)
        return true
    }

    @Synchronized
    fun clear(): Boolean {
        val removed = samplesDir.listFiles()?.all { it.delete() } ?: true
        writeSamples(emptyList())
        return removed
    }

    @Synchronized
    fun status(): DatasetStatus {
        val all = readSamples()
        val duration = all.sumOf { it.durationSeconds }
        val bytes = all.sumOf { sample ->
            sampleFile(sample)?.length() ?: 0L
        }
        val consent = all.all { it.consentConfirmed }

        val message = when {
            all.isEmpty() -> "No authorized voice samples have been added."
            !consent -> "Some samples do not have confirmed permission."
            all.size < 5 || duration < 60 ->
                "More varied recordings are recommended before model preparation."
            else ->
                "Voice dataset prepared. A compatible cloning model and runtime are still required."
        }

        return DatasetStatus(
            sampleCount = all.size,
            totalDurationSeconds = duration,
            totalBytes = bytes,
            consentConfirmed = consent,
            message = message
        )
    }

    private fun ensureDirectories() {
        if (!samplesDir.exists() && !samplesDir.mkdirs()) {
            throw IOException("Could not create voice dataset directory.")
        }
    }

    private fun readSamples(): List<Sample> {
        if (!manifestFile.isFile) return emptyList()

        return try {
            val array = JSONArray(manifestFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("fileName")
                    if (!isSafeName(name)) continue

                    add(
                        Sample(
                            id = item.optString("id"),
                            fileName = name,
                            durationSeconds = item.optInt("durationSeconds"),
                            createdAt = item.optLong("createdAt"),
                            language = item.optString("language", "und"),
                            consentConfirmed = item.optBoolean("consentConfirmed")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeSamples(samples: List<Sample>) {
        ensureDirectories()

        val array = JSONArray()
        samples.forEach { sample ->
            array.put(
                JSONObject()
                    .put("id", sample.id)
                    .put("fileName", sample.fileName)
                    .put("durationSeconds", sample.durationSeconds)
                    .put("createdAt", sample.createdAt)
                    .put("language", sample.language)
                    .put("consentConfirmed", sample.consentConfirmed)
            )
        }

        val temp = File(root, "dataset.json.tmp")
        temp.writeText(array.toString(2))

        if (manifestFile.exists() && !manifestFile.delete()) {
            throw IOException("Could not update voice dataset manifest.")
        }
        if (!temp.renameTo(manifestFile)) {
            temp.copyTo(manifestFile, overwrite = true)
            temp.delete()
        }
    }

    private fun isSafeName(name: String): Boolean {
        return name.matches(Regex("""sample_[a-fA-F0-9-]+\.[A-Za-z0-9]{1,8}"""))
    }
}
