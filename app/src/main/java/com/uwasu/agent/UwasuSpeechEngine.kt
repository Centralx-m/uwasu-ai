
// app/src/main/java/com/uwasu/agent/UwasuSpeechEngine.kt
package com.uwasu.agent

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Common interface for Uwasu speech engines.
 *
 * The interface allows the built-in Android voice to remain available
 * while a compatible offline voice-cloning engine is integrated.
 */
interface UwasuSpeechEngine {
    fun initialize(onReady: (Boolean) -> Unit)
    fun speak(text: String)
    fun isReady(): Boolean
    fun shutdown()
}

/**
 * Android's built-in TTS fallback.
 *
 * This engine works independently of external AI APIs.
 */
class AndroidSpeechEngine(
    context: Context
) : UwasuSpeechEngine {

    private val appContext = context.applicationContext

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ready = false

    override fun initialize(onReady: (Boolean) -> Unit) {
        if (tts != null) {
            onReady(ready)
            return
        }

        tts = TextToSpeech(appContext) { status ->
            ready = status == TextToSpeech.SUCCESS

            if (ready) {
                tts?.language = Locale.getDefault()
            }

            onReady(ready)
        }
    }

    override fun speak(text: String) {
        if (text.isBlank() || !ready) return

        tts?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "uwasu-speech-${System.currentTimeMillis()}"
        )
    }

    override fun isReady(): Boolean = ready

    override fun shutdown() {
        ready = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
