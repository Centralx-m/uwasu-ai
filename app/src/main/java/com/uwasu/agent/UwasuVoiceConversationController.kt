// app/src/main/java/com/uwasu/agent/UwasuVoiceConversationController.kt
package com.uwasu.agent

import android.content.Context

/**
 * Bridge for an existing speech-recognition component:
 * pass its recognized transcript to onTranscript().
 */
class UwasuVoiceConversationController(
    context: Context,
    private val engine: UwasuConversationEngine,
    private val voiceOutput: UwasuAndroidVoiceOutput
) {
    fun onTranscript(transcript: String): String {
        val answer = engine.respond(transcript)
        voiceOutput.speak(answer)
        return answer
    }

    fun stopSpeaking() = voiceOutput.stop()
}
