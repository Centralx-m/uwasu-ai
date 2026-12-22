// app/src/main/java/com/uwasu/agent/UwasuSpeechRecognitionController.kt

package com.uwasu.agent

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/**
 * Android speech recognition controller.
 *
 * On Android 12+ it can request the platform on-device recognizer.
 * On older Android versions it requests offline preference, but the installed
 * recognition provider may ignore that preference or require network access.
 *
 * This is not a guaranteed offline speech engine.
 */
class UwasuSpeechRecognitionController(
    context: Context,
    private val listener: Listener
) {

    interface Listener {
        fun onReady()
        fun onListening()
        fun onPartialResult(text: String)
        fun onFinalResult(text: String)
        fun onError(message: String)
        fun onStopped()
    }

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var listening = false

    fun isRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(appContext)
    }

    /**
     * Creates the best platform recognizer available.
     * Must be called on the main thread and after RECORD_AUDIO permission.
     */
    fun start(languageTag: String = Locale.getDefault().toLanguageTag()) {
        checkMainThread()

        if (listening) return

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            listener.onError("No Android speech recognition service is installed.")
            return
        }

        try {
            recognizer?.destroy()

            recognizer = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            } else {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }

            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    listener.onReady()
                }

                override fun onBeginningOfSpeech() {
                    listener.onListening()
                }

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    listening = false
                }

                override fun onError(error: Int) {
                    listening = false
                    listener.onError(errorMessage(error))
                }

                override fun onResults(results: Bundle?) {
                    listening = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()

                    if (text.isBlank()) {
                        listener.onError("Speech was not recognized. Please try again.")
                    } else {
                        listener.onFinalResult(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()

                    if (text.isNotBlank()) listener.onPartialResult(text)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }

            listening = true
            recognizer?.startListening(intent)
        } catch (error: Exception) {
            listening = false
            listener.onError(error.message ?: "Could not start speech recognition.")
        }
    }

    fun stop() {
        checkMainThread()
        if (!listening) {
            listener.onStopped()
            return
        }

        listening = false
        runCatching { recognizer?.stopListening() }
        listener.onStopped()
    }

    fun cancel() {
        checkMainThread()
        listening = false
        runCatching { recognizer?.cancel() }
        listener.onStopped()
    }

    fun release() {
        checkMainThread()
        listening = false
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    fun isListening(): Boolean = listening

    private fun errorMessage(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
            SpeechRecognizer.ERROR_CLIENT -> "Speech recognition client error."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is missing."
            SpeechRecognizer.ERROR_NETWORK -> "The speech service reported a network error."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network timeout."
            SpeechRecognizer.ERROR_NO_MATCH -> "I could not understand that speech."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognition is busy."
            SpeechRecognizer.ERROR_SERVER -> "Speech recognition service error."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech was detected."
            else -> "Speech recognition failed (code $error)."
        }
    }

    private fun checkMainThread() {
        check(android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            "SpeechRecognizer operations must run on the main thread."
        }
    }
}
