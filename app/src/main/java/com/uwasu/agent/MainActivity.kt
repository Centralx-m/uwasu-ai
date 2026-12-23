
// app/src/main/java/com/uwasu/agent/MainActivity.kt

package com.uwasu.agent

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private lateinit var output: TextView
    private lateinit var status: TextView
    private lateinit var orb: OrbView
    private lateinit var commandInput: EditText

    private var recognizer: SpeechRecognizer? = null
    private var listeningEnabled = false

    private val handler = Handler(Looper.getMainLooper())

    private val bg = 0xFF070B18.toInt()
    private val panel = 0xFF111A30.toInt()
    private val cyan = 0xFF55E7FF.toInt()
    private val muted = 0xFF9BAAC6.toInt()

    private fun dp(n: Int): Int =
        (n * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        UwasuAgent.initVoice(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(18), dp(18), dp(8))
        }

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        brand.addView(text("U W A S U", 21f, Color.WHITE, true))
        brand.addView(text("PERSONAL AI COMPANION", 9f, muted, true))

        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))

        val gear = text("⚙", 26f, cyan, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(4), dp(4), dp(4))
            setOnClickListener { showSettings() }
        }

        top.addView(gear)
        root.addView(top)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(24))
        }

        // Assistant hero
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }

        hero.addView(
            text("YOUR INTELLIGENT ASSISTANT", 10f, muted, true)
        )

        orb = OrbView(this).apply {
            mode = "idle"
            setOnClickListener { toggleListening() }
        }

        hero.addView(
            orb,
            LinearLayout.LayoutParams(-1, dp(230))
        )

        status = text("Tap the orb to speak", 16f, Color.WHITE, true)
            .apply { gravity = Gravity.CENTER }

        hero.addView(status)

        val modeLabel = text(
            "ON-DEVICE EDGE AI • LOCAL FIRST",
            9f,
            cyan,
            true
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
        }

        hero.addView(modeLabel)
        content.addView(hero)

        // Quick actions
        val quick = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        quick.addView(
            quickButton("VOICE", "Speak", "◉") {
                listenOnce()
            },
            weighted()
        )

        quick.addView(
            quickButton("MEMORY", "Recall", "◈") {
                showMemoryStatus()
            },
            weighted()
        )

        quick.addView(
            quickButton("TOOLS", "Phone", "⌘") {
                showSettings()
            },
            weighted()
        )

        content.addView(quick)

        // Personal voice profile
        val voiceCard = card()

        voiceCard.addView(
            text("PERSONAL VOICE CLONING", 13f, cyan, true)
        )

        voiceCard.addView(
            text(
                "Manage your authorized voice recordings stored locally on this device.",
                12f,
                muted
            ).apply {
                setPadding(0, dp(8), 0, dp(12))
            }
        )

        voiceCard.addView(
            Button(this).apply {
                text = "OPEN VOICE PROFILE"
                setOnClickListener { openVoiceProfile() }
            }
        )

        content.addView(
            voiceCard,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(14)
            }
        )

        // Offline voice model manager
        val modelCard = card()

        modelCard.addView(
            text("OFFLINE VOICE MODEL", 13f, cyan, true)
        )

        modelCard.addView(
            text(
                "Import and manage local speech-model files. No external AI API required.",
                12f,
                muted
            ).apply {
                setPadding(0, dp(8), 0, dp(12))
            }
        )

        modelCard.addView(
            Button(this).apply {
                text = "IMPORT VOICE MODEL"
                setOnClickListener { openVoiceModelImporter() }
            }
        )

        modelCard.addView(
            Button(this).apply {
                text = "CHECK MODEL STATUS"
                setOnClickListener { showVoiceModelStatus() }
            }
        )

        content.addView(
            modelCard,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
        )

        // NEW: Knowledge Center
        val knowledgeCard = card()

        knowledgeCard.addView(
            text("UWASU KNOWLEDGE CENTER", 13f, cyan, true)
        )

        knowledgeCard.addView(
            text(
                "Teach Uwasu with documents from your phone. Imported text is stored locally and can be searched without an internet connection.",
                12f,
                muted
            ).apply {
                setPadding(0, dp(8), 0, dp(12))
            }
        )

        knowledgeCard.addView(
            Button(this).apply {
                text = "IMPORT KNOWLEDGE FILE"
                setOnClickListener {
                    openKnowledgeImporter()
                }
            }
        )

        knowledgeCard.addView(
            Button(this).apply {
                text = "VIEW MY SAVED KNOWLEDGE"
                setOnClickListener {
                    showSavedKnowledge()
                }
            }
        )

        knowledgeCard.addView(
            Button(this).apply {
                text = "CHECK KNOWLEDGE STATUS"
                setOnClickListener {
                    showMemoryStatus()
                }
            }
        )

        content.addView(
            knowledgeCard,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
        )

        // Conversation
        val responseCard = card()

        responseCard.addView(
            text("CONVERSATION", 10f, cyan, true)
        )

        output = text(
            "Hello. I'm Uwasu. You can speak to me or type a command below.\n\nSannu! Zan iya taimaka maka.",
            14f,
            0xFFE5ECFA.toInt()
        ).apply {
            setPadding(0, dp(10), 0, dp(4))
            minHeight = dp(84)
        }

        responseCard.addView(output)

        content.addView(
            responseCard,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(16)
            }
        )

        // Message composer
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(6), dp(6))
            background = rounded(panel, 22)
        }

        commandInput = EditText(this).apply {
            hint = "Message Uwasu..."
            setHintTextColor(0xFF71809D.toInt())
            setTextColor(Color.WHITE)
            textSize = 14f
            background = null
            setSingleLine(false)
            maxLines = 3
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

        composer.addView(
            commandInput,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val send = TextView(this).apply {
            text = "➤"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(bg)
            background = rounded(cyan, 18)
            setPadding(dp(14), dp(9), dp(14), dp(9))

            setOnClickListener {
                val command = commandInput.text.toString().trim()

                if (command.isNotEmpty()) {
                    commandInput.setText("")
                    runCommand(command)
                }
            }
        }

        composer.addView(send)

        content.addView(
            composer,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
        )

        content.addView(
            text(
                "Uwasu local command mode. No external AI API key required.",
                10f,
                muted
            ).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(14), dp(8), 0)
            }
        )

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        setContentView(root)

        handler.post(object : Runnable {
            override fun run() {
                val currentMode =
                    UwasuState.effective(listeningEnabled)

                orb.mode = currentMode

                status.text = when (currentMode) {
                    "listening" -> "Listening..."
                    "thinking" -> "Thinking..."
                    "speaking" -> "Speaking..."
                    else -> if (listeningEnabled) {
                        "Wake word active"
                    } else {
                        "Tap the orb to speak"
                    }
                }

                if (
                    currentMode == "thinking" ||
                    currentMode == "speaking"
                ) {
                    if (UwasuState.text.isNotBlank()) {
                        output.text = UwasuState.text
                    }
                }

                handler.postDelayed(this, 250)
            }
        })
    }

    // Voice profile
    private fun openVoiceProfile() {
        startActivity(
            Intent(this, UwasuVoiceProfileActivity::class.java)
        )
    }

    // Voice model
    private fun openVoiceModelImporter() {
        startActivity(
            Intent(this, UwasuVoiceModelImportActivity::class.java)
        )
    }

    private fun showVoiceModelStatus() {
        val info = UwasuVoiceModelManager(this).inspect()

        android.app.AlertDialog.Builder(this)
            .setTitle("Uwasu Voice Model")
            .setMessage(
                "Status: ${info.status}\n\n" +
                    "${info.message}\n\n" +
                    "Model: ${info.name}\n" +
                    "Version: ${info.version}\n" +
                    "Size: ${info.modelSizeBytes / (1024 * 1024)} MB"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    // NEW: Knowledge importer
    private fun openKnowledgeImporter() {
        startActivity(
            Intent(this, UwasuKnowledgeImportActivity::class.java)
        )
    }

    // NEW: Memory status
    private fun showMemoryStatus() {
        val count = UwasuMemory.count(this)

        android.app.AlertDialog.Builder(this)
            .setTitle("Uwasu Local Knowledge")
            .setMessage(
                "Saved knowledge entries: $count\n\n" +
                    "Your imported knowledge is stored locally on this device."
            )
            .setPositiveButton("OK", null)
            .show()
    }

    // NEW: Display saved knowledge
    private fun showSavedKnowledge() {
        val entries = UwasuMemory.getAll(this)

        if (entries.isEmpty()) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Saved Knowledge")
                .setMessage("Your local knowledge library is empty.")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        val labels = entries.map {
            it.optString("title", "Untitled")
        }.toTypedArray()

        android.app.AlertDialog.Builder(this)
            .setTitle("Your Knowledge Library")
            .setItems(labels) { _, index ->
                val entry = entries[index]

                val title = entry.optString("title")
                val source = entry.optString("source")
                val information = entry.optString("content")

                android.app.AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(
                        "Source: $source\n\n$information"
                    )
                    .setPositiveButton("Close", null)
                    .setNeutralButton("Delete") { _, _ ->
                        val id = entry.optString("id")

                        val deleted = UwasuMemory.delete(this, id)

                        Toast.makeText(
                            this,
                            if (deleted) "Knowledge deleted." else "Could not delete knowledge.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)

            if (bold) {
                typeface = Typeface.create(
                    "sans-serif-medium",
                    Typeface.NORMAL
                )
            }
        }
    }

    private fun rounded(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = rounded(panel, 20)
        }
    }

    private fun weighted(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        }
    }

    private fun quickButton(
        tag: String,
        title: String,
        symbol: String,
        action: () -> Unit
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(14), dp(5), dp(14))
            background = rounded(panel, 16)
            isClickable = true
            isFocusable = true

            setOnClickListener { action() }

            addView(text(symbol, 22f, cyan, true))
            addView(text(title, 12f, Color.WHITE, true))
            addView(text(tag, 8f, muted, true))
        }
    }

    private fun runCommand(command: String) {
        output.text = "You: $command\n\nUwasu is thinking..."

        UwasuAgent.run(this, command) { result ->
            runOnUiThread {
                output.text = "You: $command\n\nUwasu: $result"
            }
        }
    }

    private fun toggleListening() {
        val needed = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS
        )

        if (Build.VERSION.SDK_INT >= 33) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (
            needed.any {
                checkSelfPermission(it) !=
                    PackageManager.PERMISSION_GRANTED
            }
        ) {
            requestPermissions(needed.toTypedArray(), 3)
            return
        }

        listeningEnabled = !listeningEnabled

        val service = Intent(this, ListenService::class.java)

        if (listeningEnabled) {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(service)
            } else {
                startService(service)
            }

            output.text =
                "Wake-word listening enabled. Say Uwasu."
        } else {
            stopService(service)
            output.text = "Wake-word listening paused."
            UwasuState.set("idle", "")
        }
    }

    private fun listenOnce() {
        if (
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                2
            )
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            output.text =
                "Speech recognition is unavailable on this device."
            return
        }

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    UwasuState.set("listening", "")
                }

                override fun onResults(results: Bundle?) {
                    val heard = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()

                    if (!heard.isNullOrBlank()) {
                        runCommand(heard)
                    } else {
                        output.text =
                            "I did not hear anything. Try again."
                    }
                }

                override fun onError(error: Int) {
                    UwasuState.set("idle", "")
                    output.text =
                        "Voice input error. Please try again."
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
        }

        recognizer?.startListening(intent)
    }

    private fun showSettings() {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(16), dp(22), dp(24))
            background = rounded(0xFF10182B.toInt(), 20)
        }

        wrap.addView(
            text("Uwasu settings", 21f, Color.WHITE, true)
        )

        wrap.addView(
            text("AI engine", 12f, muted).apply {
                setPadding(0, dp(16), 0, dp(6))
            }
        )

        val edgeStatus = UwasuLocalModelStore(this).inspect()
        wrap.addView(
            text(
                if (edgeStatus.installed) {
                    "Edge AI model detected ( ${edgeStatus.sizeBytes / (1024 * 1024)} MB ). " +
                        "The model is loaded when an open-ended request is sent."
                } else {
                    "No on-device language model is installed. Uwasu will use its local command and knowledge fallback until you import a compatible .litertlm model."
                },
                14f,
                Color.WHITE
            )
        )

        wrap.addView(
            Button(this).apply {
                text = "Import on-device AI model (.litertlm)"
                setOnClickListener { importEdgeModel() }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Test on-device AI"
                setOnClickListener { testEdgeModel() }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Check Edge AI model status"
                setOnClickListener { showEdgeModelStatus() }
            }
        )

        wrap.addView(
            text("Voice management", 12f, muted).apply {
                setPadding(0, dp(18), 0, dp(6))
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Open voice profile"
                setOnClickListener { openVoiceProfile() }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Import voice model"
                setOnClickListener { openVoiceModelImporter() }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Check voice model status"
                setOnClickListener { showVoiceModelStatus() }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Open Knowledge Center"
                setOnClickListener { openKnowledgeImporter() }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "Enable accessibility tools"
                setOnClickListener {
                    startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    )
                }
            }
        )

        wrap.addView(
            Button(this).apply {
                text = "App permissions"
                setOnClickListener {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                    )

                    intent.data = android.net.Uri.parse(
                        "package:$packageName"
                    )

                    startActivity(intent)
                }
            }
        )

        android.app.AlertDialog.Builder(this)
            .setView(wrap)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun importEdgeModel() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, EDGE_MODEL_REQUEST_CODE)
    }

    private fun testEdgeModel() {
        val info = UwasuLocalModelStore(this).inspect()
        if (!info.installed) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Edge AI test unavailable")
                .setMessage("Import a compatible .litertlm model before testing local inference.")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        Toast.makeText(this, "Loading local AI model and running test...", Toast.LENGTH_LONG).show()
        UwasuAgent.run(
            this,
            "Reply with exactly: Uwasu Edge AI is responding locally."
        ) { response ->
            val failed = response.startsWith("The installed Edge AI model could not be loaded:") ||
                response.startsWith("On-device Edge AI could not complete this request:")
            android.app.AlertDialog.Builder(this)
                .setTitle(if (failed) "Edge AI runtime test failed" else "Edge AI test response")
                .setMessage(response)
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun showEdgeModelStatus() {
        val info = UwasuLocalModelStore(this).inspect()
        android.app.AlertDialog.Builder(this)
            .setTitle("Uwasu Edge AI")
            .setMessage(
                "Installed: ${info.installed}\n" +
                    "Model size: ${info.sizeBytes / (1024 * 1024)} MB\n\n" +
                    info.message +
                    "\n\nA detected file is not proof of runtime compatibility. " +
                    "Uwasu checks compatibility when the model is loaded."
            )
            .setPositiveButton("OK", null)
            .show()
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != EDGE_MODEL_REQUEST_CODE || resultCode != RESULT_OK) return

        val uri = data?.data ?: return
        Toast.makeText(this, "Preparing model storage...", Toast.LENGTH_SHORT).show()

        UwasuAgent.prepareForModelReplacement {
            val result = runCatching {
                UwasuLocalModelStore(this).importModel(uri)
            }

            result.fold(
                onSuccess = {
                    Toast.makeText(
                        this,
                        "Edge AI model imported. Run 'Test on-device AI' to verify runtime compatibility.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                onFailure = { error ->
                    Toast.makeText(
                        this,
                        "Model import failed: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        super.onDestroy()
    }

    companion object {
        private const val EDGE_MODEL_REQUEST_CODE = 41
    }
}
