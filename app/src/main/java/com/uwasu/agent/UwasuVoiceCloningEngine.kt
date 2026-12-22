// app/src/main/java/com/uwasu/agent/UwasuVoiceCloningEngine.kt

package com.uwasu.agent

import android.content.Context
import java.io.File

/**
 * Stable contract for a future on-device voice-cloning runtime.
 *
 * No cloning runtime is bundled in this package. An implementation must be
 * added for a specific compatible model and Android inference backend.
 */
interface UwasuVoiceCloningEngine {

    data class EngineInfo(
        val name: String,
        val version: String,
        val ready: Boolean,
        val message: String
    )

    fun load(
        context: Context,
        modelDirectory: File
    ): Result<EngineInfo>

    fun synthesize(
        text: String,
        referenceAudio: File,
        outputAudio: File,
        language: String
    ): Result<File>

    fun close()
}

/**
 * Safe default when no compatible local cloning runtime has been installed.
 * This prevents the app from falsely claiming that voice cloning is available.
 */
class UnavailableUwasuVoiceCloningEngine : UwasuVoiceCloningEngine {

    override fun load(
        context: Context,
        modelDirectory: File
    ): Result<UwasuVoiceCloningEngine.EngineInfo> {
        return Result.success(
            UwasuVoiceCloningEngine.EngineInfo(
                name = "No cloning runtime installed",
                version = "0",
                ready = false,
                message = "Voice samples can be stored, but a compatible on-device cloning model and runtime are not installed."
            )
        )
    }

    override fun synthesize(
        text: String,
        referenceAudio: File,
        outputAudio: File,
        language: String
    ): Result<File> {
        return Result.failure(
            IllegalStateException(
                "Voice cloning is not available until a compatible local model runtime is integrated."
            )
        )
    }

    override fun close() = Unit
}
