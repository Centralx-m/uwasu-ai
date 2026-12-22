
// app/src/main/java/com/uwasu/agent/UwasuAgent.kt
package com.uwasu.agent

import android.content.Context
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

object UwasuAgent {

    private val worker = Executors.newSingleThreadExecutor()

    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    fun initVoice(context: Context) {
        if (tts != null) return

        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }

    fun speak(text: String) {
        if (ttsReady) {
            tts?.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "uwasu-response"
            )
        }
    }

    // Kept temporarily for compatibility with the old MainActivity.
    // Uwasu no longer needs or uses a Gemini API key.
    @Deprecated("External AI API keys are no longer used.")
    fun saveKey(context: Context, key: String) {
        // Intentionally does not save an API key.
    }

    fun run(
        context: Context,
        command: String,
        onResult: (String) -> Unit
    ) {
        val appContext = context.applicationContext

        worker.execute {
            val response = try {
                processCommand(appContext, command.trim())
            } catch (error: Exception) {
                "I encountered an error: ${error.message ?: "Unknown error"}"
            }

            speak(response)
            onResult(response)
        }
    }

    private fun processCommand(
        context: Context,
        command: String
    ): String {

        if (command.isBlank()) {
            return "Please tell me what you want me to do."
        }

        val text = command.lowercase(Locale.ROOT)
        val tools = UwasuToolRegistry(context)

        // Greetings
        if (containsAny(text, "hello", "hi uw asu", "hello uw asu", "sannu")) {
            return "Hello. I am Uwasu. I am ready to help you."
        }

        // Date and time
        if (containsAny(text, "what time", "current time", "tell me the time")) {
            val time = LocalTime.now().format(
                DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
            )
            return "The time is $time."
        }

        if (containsAny(text, "what date", "today's date", "today date", "what day")) {
            return "Today's date is ${LocalDate.now()}."
        }

        // Daily sales
        if (containsAny(
                text,
                "daily sales",
                "today's sales",
                "today sales",
                "sales total"
            )
        ) {
            return tools.call(
                "get_daily_sales",
                JSONObject()
            )
        }

        // Record a sale
        if (
            text.startsWith("record sale") ||
            text.startsWith("add sale") ||
            text.startsWith("save sale")
        ) {
            val amount = Regex("""\d+(?:[,.]\d{1,2})?""")
                .find(command)
                ?.value
                ?.replace(",", "")
                ?.toDoubleOrNull()

            if (amount == null || amount <= 0) {
                return "Please provide a valid sale amount. For example: record sale 5000."
            }

            return tools.call(
                "record_sale",
                JSONObject().put("amount", amount)
            )
        }

        // Read screen
        if (containsAny(
                text,
                "read screen",
                "read my screen",
                "what is on my screen",
                "describe my screen"
            )
        ) {
            return tools.call("read_screen", JSONObject())
        }

        // Go back
        if (containsAny(
                text,
                "go back",
                "press back",
                "return to previous screen"
            )) {
            return tools.call("go_back", JSONObject())
        }

        // Open an Android app
        if (
            text.startsWith("open ") ||
            text.startsWith("launch ") ||
            text.startsWith("start ")
        ) {
            val appName = command.substringAfter(" ")
                .trim()
                .removeSuffix(" please")
                .trim()

            if (appName.isBlank()) {
                return "Tell me which application to open."
            }

            return tools.call(
                "open_app",
                JSONObject().put("name", appName)
            )
        }

        // Tap visible text through Accessibility
        if (text.startsWith("tap ") || text.startsWith("click ")) {
            val label = command.substringAfter(" ").trim()

            if (label.isBlank()) {
                return "Tell me what you want me to tap."
            }

            return tools.call(
                "click_text",
                JSONObject().put("label", label)
            )
        }

        // Type text through Accessibility
        if (text.startsWith("type ")) {
            val value = command.substringAfter(" ").trim()

            if (value.isBlank()) {
                return "Tell me what text to enter."
            }

            return tools.call(
                "type_text",
                JSONObject().put("text", value)
            )
        }

        return "I am running in offline command mode. " +
                "I do not understand that command yet. " +
                "Try opening an app, reading the screen, going back, " +
                "checking daily sales, or recording a sale."
    }

    private fun containsAny(
        text: String,
        vararg phrases: String
    ): Boolean {
        return phrases.any { text.contains(it) }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
