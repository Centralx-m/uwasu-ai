// app/src/main/java/com/uwasu/agent/OfflineBrainBridge.kt

package com.uwasu.agent

import android.content.Context

/**
 * Connects Uwasu's local knowledge store to the generative offline model.
 *
 * This bridge does not replace UwasuAgent or execute phone tools.
 * Phone actions must continue through the app's permission-controlled tool layer.
 */
class OfflineBrainBridge(context: Context) {

    private val appContext = context.applicationContext
    val modelStore = UwasuLocalModelStore(appContext)
    val llm = OfflineLlmEngine(appContext)

    fun initialize(onComplete: (Result<Unit>) -> Unit) {
        llm.initialize(onComplete)
    }

    fun ask(
        question: String,
        onComplete: (Result<String>) -> Unit
    ) {
        val savedKnowledge = runCatching {
            UwasuMemory.search(
                appContext,
                question,
                5
            )
        }.getOrDefault("")

        val usefulContext = if (
            savedKnowledge.isBlank() ||
            savedKnowledge.contains("could not find", ignoreCase = true) ||
            savedKnowledge.contains("no matching", ignoreCase = true)
        ) {
            ""
        } else {
            savedKnowledge
        }

        llm.ask(
            prompt = question,
            knowledgeContext = usefulContext,
            onComplete = onComplete
        )
    }

    fun status(): OfflineLlmEngine.EngineStatus = llm.status()

    fun close() {
        llm.shutdownExecutor()
    }
}
