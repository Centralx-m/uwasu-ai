// app/src/main/java/com/uwasu/agent/UwasuVoiceCloningManager.kt

package com.uwasu.agent

import android.content.Context
import java.io.File

/**
 * Coordinates the authorized voice dataset and a pluggable local cloning engine.
 */
class UwasuVoiceCloningManager(
    context: Context,
    private val engine: UwasuVoiceCloningEngine =
        UnavailableUwasuVoiceCloningEngine()
) {

    private val appContext = context.applicationContext
    val dataset = UwasuVoiceDataset(appContext)

    private val modelDirectory = File(
        appContext.filesDir,
        "uwasu/voice_cloning/model"
    )

    data class Status(
        val dataset: UwasuVoiceDataset.DatasetStatus,
        val engine: UwasuVoiceCloningEngine.EngineInfo
    )

    fun inspect(): Status {
        val engineInfo = engine.load(appContext, modelDirectory)
            .getOrElse { error ->
                UwasuVoiceCloningEngine.EngineInfo(
                    name = "Voice cloning runtime error",
                    version = "unknown",
                    ready = false,
                    message = error.message ?: "Could not load voice cloning runtime."
                )
            }

        return Status(
            dataset = dataset.status(),
            engine = engineInfo
        )
    }

    fun synthesize(
        text: String,
        referenceSample: UwasuVoiceDataset.Sample,
        outputAudio: File,
        language: String
    ): Result<File> {
        if (text.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Enter text to speak.")
            )
        }

        if (!referenceSample.consentConfirmed) {
            return Result.failure(
                SecurityException("This voice sample has no confirmed permission.")
            )
        }

        val referenceFile = dataset.sampleFile(referenceSample)
            ?: return Result.failure(
                IllegalStateException("The selected reference voice sample is missing.")
            )

        return engine.synthesize(
            text = text,
            referenceAudio = referenceFile,
            outputAudio = outputAudio,
            language = language
        )
    }

    fun close() {
        engine.close()
    }
}
