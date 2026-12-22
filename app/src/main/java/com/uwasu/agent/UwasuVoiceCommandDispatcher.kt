// app/src/main/java/com/uwasu/agent/UwasuVoiceCommandDispatcher.kt

package com.uwasu.agent

import android.content.Context

/**
 * Routes recognized speech through the existing UwasuAgent command system.
 * Wake phrase is optional: callers may dispatch a direct dictation command.
 */
class UwasuVoiceCommandDispatcher(
    context: Context,
    private val onResponse: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val wakeMatcher = UwasuWakeWordMatcher()

    fun handleRecognizedSpeech(
        recognizedText: String,
        requireWakeWord: Boolean = true
    ) {
        val text = recognizedText.trim()
        if (text.isBlank()) return

        val command = if (requireWakeWord) {
            val match = wakeMatcher.match(text)

            if (!match.activated) {
                onResponse("Wake phrase not detected.")
                return
            }

            match.remainingCommand
        } else {
            text
        }

        if (command.isBlank()) {
            onResponse("Yes, I'm listening. What would you like me to do?")
            return
        }

        UwasuAgent.run(
            context = appContext,
            command = command,
            onResult = onResponse
        )
    }
}
