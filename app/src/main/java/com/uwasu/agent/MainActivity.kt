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
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

/** Futuristic Uwasu home. Existing voice, wake-word, memory, tools and provider settings remain available. */
class MainActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var status: TextView
    private lateinit var orb: OrbView
    private lateinit var modeLabel: TextView
    private var recognizer: SpeechRecognizer? = null
    private var listeningEnabled = false
    private val handler = Handler(Looper.getMainLooper())
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private val bg = 0xFF070B18.toInt()
    private val panel = 0xFF111A30.toInt()
    private val cyan = 0xFF55E7FF.toInt()
    private val muted = 0xFF9BAAC6.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg; window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        UwasuAgent.initVoice(this)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(22), dp(18), dp(18), dp(8)) }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("U W A S U", 21f, Color.WHITE, true))
        brand.addView(text("PERSONAL AI COMPANION", 9f, muted, true))
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val gear = text("⚙", 26f, cyan, true).apply { gravity = Gravity.CENTER; setPadding(dp(12), dp(4), dp(4), dp(4)); setOnClickListener { showSettings() } }
        top.addView(gear)
        root.addView(top)

        val scroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(24)) }
        val hero = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) }
        hero.addView(text("YOUR INTELLIGENT ASSISTANT", 10f, muted, true))
        orb = OrbView(this).apply { mode = "idle"; setOnClickListener { toggleListening() } }
        hero.addView(orb, LinearLayout.LayoutParams(-1, dp(230)))
        status = text("Tap the orb to speak", 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        hero.addView(status)
        modeLabel = text(when (LlmRouter.mode(this)) { "online" -> "ONLINE AI MODE"; "offline" -> "OFFLINE AI MODE"; else -> "HYBRID INTELLIGENCE  •  ONLINE + OFFLINE" }, 9f, cyan, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(12)) }
        hero.addView(modeLabel)
        content.addView(hero)

        val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; weightSum = 3f }
        quick.addView(quickButton("VOICE", "Speak", "voice") { listenOnce() }, weighted())
        quick.addView(quickButton("MEMORY", "Recall", "memory") { runCommand("recall") }, weighted())
        quick.addView(quickButton("TOOLS", "Phone", "tools") { showSettings() }, weighted())
        content.addView(quick)

        val responseCard = card()
        responseCard.addView(text("CONVERSATION", 10f, cyan, true))
        output = text("Hello. I’m Uwasu. You can speak to me or type a command below.\n\nSannu! Zan iya taimaka maka.", 14f, 0xFFE5ECFA.toInt())
        output.setPadding(0, dp(10), 0, dp(4)); output.minHeight = dp(84)
        responseCard.addView(output)
        content.addView(responseCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })

        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(6), dp(6), dp(6)); background = rounded(panel, 22) }
        val input = EditText(this).apply { hint = "Message Uwasu…"; setHintTextColor(0xFF71809D.toInt()); setTextColor(Color.WHITE); textSize = 14f; background = null; setSingleLine(false); maxLines = 3; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        val send = TextView(this).apply { text = "➤"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(bg); background = rounded(cyan, 18); setPadding(dp(14), dp(9), dp(14), dp(9)); setOnClickListener { val q = input.text.toString().trim(); if (q.isNotEmpty()) { input.setText(""); runCommand(q) } } }
        composer.addView(send)
        content.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val footer = text("Your data and saved notes stay on this device unless a configured online AI provider is used.", 10f, muted).apply { gravity = Gravity.CENTER; setPadding(dp(8), dp(14), dp(8), 0) }
        content.addView(footer)
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        handler.post(object : Runnable {
            override fun run() {
                val m = UwasuState.effective(listeningEnabled)
                orb.mode = m
                status.text = when (m) { "listening" -> "Listening… say “Uwasu”"; "thinking" -> "Thinking…"; "speaking" -> "Speaking…"; else -> if (listeningEnabled) "Wake word active • say Uwasu" else "Tap the orb to speak" }
                if (m == "thinking" || m == "speaking") output.text = UwasuState.text
                handler.postDelayed(this, 250)
            }
        })
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(16)); background = rounded(panel, 20) }
    private fun weighted() = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4); marginEnd = dp(4) }
    private fun quickButton(tag: String, title: String, icon: String, action: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(5), dp(14), dp(5), dp(14)); background = rounded(panel, 16); isClickable = true; isFocusable = true; setOnClickListener { action() }
        addView(text(when(icon) { "voice" -> "◉"; "memory" -> "◈"; else -> "⌘" }, 22f, cyan, true))
        addView(text(title, 12f, Color.WHITE, true)); addView(text(tag, 8f, muted, true))
    }

    private fun runCommand(command: String) {
        output.text = "You: $command\n\nUwasu is thinking…"
        UwasuAgent.run(this, command) { result -> runOnUiThread { output.text = "You: $command\n\nUwasu: $result" } }
    }
    private fun toggleListening() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= 33) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        if (needed.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) { requestPermissions(needed.toTypedArray(), 3); return }
        listeningEnabled = !listeningEnabled
        val service = Intent(this, ListenService::class.java)
        if (listeningEnabled) { if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service); output.text = "Wake-word listening enabled. Say Uwasu." }
        else { stopService(service); output.text = "Wake-word listening paused."; UwasuState.set("idle", "") }
    }
    private fun listenOnce() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { output.text = "Speech recognition is unavailable on this device."; return }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { r ->
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) { val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return; runCommand(heard) }
                override fun onError(error: Int) { UwasuState.set("idle", ""); output.text = "I didn’t catch that. Please try again." }
                override fun onReadyForSpeech(params: Bundle?) { UwasuState.set("listening", "") }
                override fun onBeginningOfSpeech() {}; override fun onRmsChanged(rmsdB: Float) {}; override fun onBufferReceived(buffer: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onPartialResults(partialResults: Bundle?) {}; override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            r.startListening(UwasuAgent.recogIntent(this))
        }
    }
    private fun showSettings() {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(16), dp(22), dp(24)); background = rounded(0xFF10182B.toInt(), 20) }
        wrap.addView(text("Uwasu settings", 21f, Color.WHITE, true))
        wrap.addView(text("AI connection", 12f, muted).apply { setPadding(0, dp(16), 0, dp(6)) })
        val modes = listOf("Hybrid • online + offline", "Online only", "Offline only")
        val modeBox = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, modes); setSelection(when(LlmRouter.mode(this@MainActivity)) { "online" -> 1; "offline" -> 2; else -> 0 }) }
        wrap.addView(modeBox)
        wrap.addView(text("Speech language", 12f, muted).apply { setPadding(0, dp(14), 0, dp(6)) })
        val langBox = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Device default", "Hausa", "English")); setSelection(UwasuAgent.lang(this@MainActivity)); onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = UwasuAgent.saveLang(this@MainActivity, pos); override fun onNothingSelected(p: AdapterView<*>?) {} } }
        wrap.addView(langBox)
        wrap.addView(text("Online AI provider", 12f, muted).apply { setPadding(0, dp(14), 0, dp(6)) })
        val providerBox = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, LlmRouter.PROVIDERS.map { it.name }) }
        wrap.addView(providerBox)
        val keyBox = EditText(this).apply { hint = "Paste provider API key"; setTextColor(Color.WHITE); setHintTextColor(muted); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        wrap.addView(keyBox)
        wrap.addView(Button(this).apply { text = "Save settings"; setOnClickListener { LlmRouter.setMode(this@MainActivity, when(modeBox.selectedItemPosition) { 1 -> "online"; 2 -> "offline"; else -> "hybrid" }); if (keyBox.text.isNotBlank()) LlmRouter.saveKey(this@MainActivity, providerBox.selectedItem.toString(), keyBox.text.toString()); keyBox.setText(""); modeLabel.text = modes[modeBox.selectedItemPosition].uppercase(); Toast.makeText(this@MainActivity, "Settings saved", Toast.LENGTH_SHORT).show() } })
        wrap.addView(Button(this).apply { text = "Enable accessibility tools"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        val dialog = android.app.AlertDialog.Builder(this).setView(wrap).setPositiveButton("Close", null).create(); dialog.show()
    }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); recognizer?.destroy(); super.onDestroy() }
}
