// app/src/main/java/com/uwasu/agent/UwasuAndroidVoiceOutput.kt
package com.uwasu.agent

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Android TTS output. Actual offline availability depends on the speech engine and
 * installed voice data on the device. This is not voice cloning.
 */
class UwasuAndroidVoiceOutput(
    context: Context,
    private val onReady: (Boolean) -> Unit = {}
) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    @Volatile private var ready = false

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            val result = tts?.setLanguage(Locale.getDefault())
            ready = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
        onReady(ready)
    }

    fun speak(text: String): Boolean {
        if (!ready || text.isBlank()) return false
        return tts?.speak(
            text.take(6000),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "uwasu-${System.currentTimeMillis()}"
        ) == TextToSpeech.SUCCESS
    }

    fun stop() {
        tts?.stop()
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }

    fun isReady(): Boolean = ready
}
