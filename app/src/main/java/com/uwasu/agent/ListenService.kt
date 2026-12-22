
// app/src/main/java/com/uwasu/agent/ListenService.kt

package com.uwasu.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.Manifest
import android.content.Context
import android.util.Log
import java.util.Locale

class ListenService : Service(), RecognitionListener {

    companion object {
        const val CHANNEL_ID = "uwasu_voice_channel"
        const val NOTIFICATION_ID = 7101

        const val ACTION_START = "com.uwasu.agent.START_LISTENING"
        const val ACTION_STOP = "com.uwasu.agent.STOP_LISTENING"

        private const val TAG = "UwasuListenService"
        private const val WAKE_WORD = "uwasu"
    }

    private val handler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var listening = false
    private var waitingForCommand = false
    private var destroyed = false

    private val restartRunnable = Runnable {
        if (listening && !destroyed) {
            startRecognition()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {
            ACTION_STOP -> {
                stopListening()
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                if (!hasMicrophonePermission()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForeground(
                    NOTIFICATION_ID,
                    createNotification()
                )

                startListening()
            }
        }

        return START_STICKY
    }

    private fun hasMicrophonePermission(): Boolean {
        return checkSelfPermission(
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun startListening() {
        if (listening || destroyed) return

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.e(TAG, "Speech recognition is unavailable")
            stopSelf()
            return
        }

        listening = true
        waitingForCommand = false

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(this)

        startRecognition()
    }

    private fun startRecognition() {
        if (!listening || destroyed) return

        try {
            val recognizerIntent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    Locale.getDefault().toLanguageTag()
                )
                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )
                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    3
                )
            }

            speechRecognizer?.startListening(recognizerIntent)

        } catch (error: Exception) {
            Log.e(TAG, "Could not start recognition", error)
            scheduleRestart()
        }
    }

    override fun onResults(results: Bundle?) {
        if (!listening || destroyed) return

        val matches = results?.getStringArrayList(
            SpeechRecognizer.RESULTS_RECOGNITION
        )

        val spokenText = matches
            ?.firstOrNull()
            ?.trim()
            .orEmpty()

        if (spokenText.isNotEmpty()) {
            processSpeech(spokenText)
        } else {
            scheduleRestart()
        }
    }

    private fun processSpeech(text: String) {
        val normalized = text.lowercase(Locale.ROOT)

        if (waitingForCommand) {
            waitingForCommand = false
            executeCommand(text)
            scheduleRestart()
            return
        }

        val wakeIndex = normalized.indexOf(WAKE_WORD)

        if (wakeIndex >= 0) {
            val command = text.substring(
                wakeIndex + WAKE_WORD.length
            ).trim()

            if (command.isNotEmpty()) {
                executeCommand(command)
            } else {
                waitingForCommand = true
                UwasuAgent.speak("I'm listening.")
            }
        }

        scheduleRestart()
    }

    private fun executeCommand(command: String) {
        if (command.isBlank()) return

        handler.post {
            try {
                UwasuAgent.run(
                    applicationContext,
                    command
                ) { result ->
                    Log.d(TAG, "Command completed: $result")
                }
            } catch (error: Exception) {
                Log.e(TAG, "Command execution failed", error)
            }
        }
    }

    private fun scheduleRestart() {
        if (!listening || destroyed) return

        handler.removeCallbacks(restartRunnable)
        handler.postDelayed(restartRunnable, 700)
    }

    override fun onError(error: Int) {
        if (!listening || destroyed) return

        Log.w(TAG, "Recognition error: $error")
        scheduleRestart()
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}

    private fun stopListening() {
        listening = false
        waitingForCommand = false

        handler.removeCallbacksAndMessages(null)

        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (error: Exception) {
            Log.w(TAG, "Recognizer cleanup failed", error)
        }

        speechRecognizer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Uwasu Voice Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background voice listening"
            }

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val openApp = Intent(this, MainActivity::class.java)

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_IMMUTABLE
                } else {
                    0
                }
        )

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Uwasu is listening")
                .setContentText("Say Uwasu to activate your assistant.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("Uwasu is listening")
                .setContentText("Say Uwasu to activate your assistant.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build()
        }
    }

    override fun onDestroy() {
        destroyed = true
        stopListening()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
