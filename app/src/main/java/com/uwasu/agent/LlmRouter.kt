
// app/src/main/java/com/uwasu/agent/LlmRouter.kt

package com.uwasu.agent

import android.content.Context
import java.util.concurrent.Executors

/**
 * Uwasu local-first AI router.
 *
 * No external AI API is required.
 * Local command processing is the default.
 */
class LlmRouter(
    private val context: Context
) {

    enum class Mode {
        OFFLINE_ONLY,
        LOCAL_FIRST
    }

    enum class Engine {
        LOCAL_COMMAND,
        ON_DEVICE_MODEL
    }

    data class Result(
        val response: String,
        val engine: Engine,
        val success: Boolean
    )

    @Volatile
    private var currentMode = Mode.OFFLINE_ONLY

    private val executor = Executors.newSingleThreadExecutor()

    private val offlineBrain by lazy {
        OfflineBrain(context.applicationContext)
    }

    fun setMode(mode: Mode) {
        currentMode = mode
    }

    fun getMode(): Mode = currentMode

    fun isOfflineOnly(): Boolean =
        currentMode == Mode.OFFLINE_ONLY

    /**
     * Process a user request without contacting an external AI service.
     */
    fun process(
        prompt: String,
        callback: (Result) -> Unit
    ) {
        executor.execute {
            val result = try {
                if (prompt.isBlank()) {
                    Result(
                        response = "Please enter a message.",
                        engine = Engine.LOCAL_COMMAND,
                        success = false
                    )
                } else {
                    val response = offlineBrain.respond(prompt)

                    Result(
                        response = response,
                        engine = Engine.LOCAL_COMMAND,
                        success = true
                    )
                }
            } catch (error: Exception) {
                Result(
                    response = "Local processing error: ${
                        error.message ?: "Unknown error"
                    }",
                    engine = Engine.LOCAL_COMMAND,
                    success = false
                )
            }

            callback(result)
        }
    }

    /**
     * Synchronous local processing for internal Android components.
     */
    fun processNow(prompt: String): Result {
        return try {
            if (prompt.isBlank()) {
                Result(
                    "Please enter a message.",
                    Engine.LOCAL_COMMAND,
                    false
                )
            } else {
                Result(
                    offlineBrain.respond(prompt),
                    Engine.LOCAL_COMMAND,
                    true
                )
            }
        } catch (error: Exception) {
            Result(
                "Local processing error: ${
                    error.message ?: "Unknown error"
                }",
                Engine.LOCAL_COMMAND,
                false
            )
        }
    }

    fun shutdown() {
        executor.shutdown()
    }
}
