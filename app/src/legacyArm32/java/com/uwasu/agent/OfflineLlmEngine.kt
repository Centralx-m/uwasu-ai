// ARM32-compatible fallback implementation.
package com.uwasu.agent

import android.content.Context

/**
 * LiteRT-LM is not packaged in the ARM32 variant.
 * The app continues to provide its built-in offline assistant features.
 */
class OfflineLlmEngine(context: Context) {

    data class EngineStatus(
        val ready: Boolean,
        val busy: Boolean,
        val message: String
    )

    fun status() = EngineStatus(
        false,
        false,
        "Generative Edge AI requires the 64-bit Uwasu build."
    )

    fun initialize(onComplete: (Result<Unit>) -> Unit) {
        onComplete(
            Result.failure(
                UnsupportedOperationException(
                    "This ARM32 build does not include the 64-bit LiteRT-LM runtime."
                )
            )
        )
    }

    fun ask(
        prompt: String,
        knowledgeContext: String = "",
        onComplete: (Result<String>) -> Unit
    ) {
        onComplete(
            Result.failure(
                UnsupportedOperationException(
                    "Generative Edge AI is unavailable in the ARM32 build."
                )
            )
        )
    }

    fun close(onComplete: (() -> Unit)? = null) {
        onComplete?.invoke()
    }

    fun shutdownExecutor() = Unit
}
