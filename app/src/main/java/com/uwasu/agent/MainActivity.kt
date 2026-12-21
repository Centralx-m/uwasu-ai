package com.uwasu.agent

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import java.io.File
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(32, 32, 32, 32)
        }
        fun button(title: String, action: () -> Unit) =
            root.addView(Button(this).apply { text = title; setOnClickListener { action() } })

        button("1. Import model") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
            startActivityForResult(pick.addCategory(Intent.CATEGORY_OPENABLE), 1)
        }
        button("2. Enable accessibility") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        output = TextView(this)
        button("3. Talk") { listen() }
        root.addView(output)
        setContentView(ScrollView(this).apply { addView(root) })
        UwasuAgent.initVoice(this)
    }

    private var recognizer: SpeechRecognizer? = null

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2)
            return
        }
        recognizer?.destroy()
        val offline = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        recognizer = if (offline) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            else SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                output.text = "You: $heard\nThinking..."
                UwasuAgent.run(this@MainActivity, heard) { r -> runOnUiThread { output.text = "You: $heard\n$r" } }
            }
            override fun onError(error: Int) { output.text = "Didn't catch that (error $error)" }
            override fun onReadyForSpeech(params: Bundle?) { output.text = "Listening..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true))
    }

    override fun onDestroy() {
        recognizer?.destroy()
        super.onDestroy()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        output.text = "Copying model..."
        thread {
            val message = try {
                val temp = File(filesDir, "model.tmp")
                contentResolver.openInputStream(uri)!!.use { i -> temp.outputStream().use { i.copyTo(it) } }
                check(temp.renameTo(UwasuAgent.modelFile(this)))
                "Model ready"
            } catch (e: Exception) { "Import failed: ${e.message}" }
            runOnUiThread { output.text = message }
        }
    }
}
