
// app/src/main/java/com/uwasu/agent/UwasuAgent.kt

package com.uwasu.agent

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONObject

object UwasuAgent {

    private val worker = Executors.newSingleThreadExecutor()

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    @Volatile
    private var initialized = false

    fun initVoice(context: Context) {
        if (initialized) return

        synchronized(this) {
            if (initialized) return
            initialized = true

            tts = TextToSpeech(
                context.applicationContext
            ) { status ->
                ttsReady = status == TextToSpeech.SUCCESS

                if (ttsReady) {
                    tts?.language = Locale.getDefault()
                    tts?.setSpeechRate(1.0f)
                    tts?.setPitch(1.0f)
                }
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank() || !ttsReady) return

        tts?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "uwasu_${System.currentTimeMillis()}"
        )
    }

    fun shutdown() {
        ttsReady = false
        initialized = false

        synchronized(this) {
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }

    fun run(
        context: Context,
        command: String,
        onResult: (String) -> Unit
    ) {
        worker.execute {
            val result = try {
                processCommand(
                    context.applicationContext,
                    command.trim()
                )
            } catch (error: Exception) {
                "I encountered an error: ${error.message}"
            }

            speak(result)

            android.os.Handler(
                android.os.Looper.getMainLooper()
            ).post {
                onResult(result)
            }
        }
    }

    private fun processCommand(
        context: Context,
        command: String
    ): String {

        if (command.isBlank()) {
            return "I didn't hear a command."
        }

        val input = command.lowercase(Locale.ROOT)

        // PERSONAL KNOWLEDGE: SAVE
        if (
            input.startsWith("remember ") ||
            input.startsWith("save to memory ")
        ) {
            val content = command.substringAfter(" ", "").trim()

            val separator = content.indexOf(":")

            if (separator <= 0 || separator == content.lastIndex) {
                return "Please use this format: Remember title: information to save."
            }

            val title = content.substring(0, separator).trim()
            val information = content.substring(separator + 1).trim()

            return UwasuMemory.remember(
                context,
                title,
                information,
                "voice_or_command"
            )
        }

        // PERSONAL KNOWLEDGE: SEARCH
        val searchPrefixes = listOf(
            "search my knowledge for ",
            "search knowledge for ",
            "search memory for ",
            "search my memory for ",
            "find in my knowledge ",
            "find in memory ",
            "look up in my knowledge ",
            "look up "
        )

        for (prefix in searchPrefixes) {
            if (input.startsWith(prefix)) {
                val query = command.substring(prefix.length).trim()

                return UwasuMemory.search(
                    context,
                    query
                )
            }
        }

        // Natural-language knowledge questions
        val questionPrefixes = listOf(
            "what do you know about ",
            "what have i taught you about ",
            "tell me what you know about ",
            "find information about "
        )

        for (prefix in questionPrefixes) {
            if (input.startsWith(prefix)) {
                val query = command.substring(prefix.length).trim()

                return UwasuMemory.search(
                    context,
                    query
                )
            }
        }

        // PERSONAL KNOWLEDGE: RECALL
        if (
            input == "recall" ||
            input == "my memory" ||
            input == "check my memory" ||
            input == "what do you remember"
        ) {
            return UwasuMemory.recall(context)
        }

        if (
            input in listOf("hello", "hi", "hi uw asu", "sannu")
        ) {
            return "Hello. I am Uwasu, your personal assistant."
        }

        if (
            input.contains("your name") ||
            input.contains("who are you")
        ) {
            return "My name is Uwasu. I am your personal AI assistant."
        }

        if (
            input.contains("what time") ||
            input == "time"
        ) {
            return "The current time is ${
                java.time.LocalTime.now().format(
                    java.time.format.DateTimeFormatter.ofPattern("h:mm a")
                )
            }."
        }

        if (
            input.contains("what date") ||
            input.contains("today's date") ||
            input == "date"
        ) {
            return "Today is ${
                java.time.LocalDate.now().format(
                    java.time.format.DateTimeFormatter.ofPattern(
                        "EEEE, dd MMMM yyyy"
                    )
                )
            }."
        }

        val registry = UwasuToolRegistry(context)

        if (
            input.contains("daily sales") ||
            input.contains("today's sales")
        ) {
            return registry.call(
                "get_daily_sales",
                JSONObject()
            )
        }

        if (
            input.startsWith("record sale") ||
            input.startsWith("record a sale")
        ) {
            val amount = Regex(
                """(?:₦|naira\s*)?([\d,]+(?:\.\d{1,2})?)""",
                RegexOption.IGNORE_CASE
            ).find(input)?.groupValues?.get(1)

            if (amount == null) {
                return "Please tell me the sale amount."
            }

            val numericAmount = amount
                .replace(",", "")
                .toDoubleOrNull()
                ?: return "That sale amount is invalid."

            return registry.call(
                "record_sale",
                JSONObject().put("amount", numericAmount)
            )
        }

        if (
            input == "read screen" ||
            input.contains("read my screen")
        ) {
            return registry.call(
                "read_screen",
                JSONObject()
            )
        }

        if (
            input == "go back" ||
            input.contains("go to previous screen")
        ) {
            return registry.call(
                "go_back",
                JSONObject()
            )
        }

        if (
            input.startsWith("click ") ||
            input.startsWith("tap ")
        ) {
            val target = command.substringAfter(" ").trim()

            return registry.call(
                "click_text",
                JSONObject().put("text", target)
            )
        }

        if (input.startsWith("type ")) {
            val value = command.substringAfter(" ").trim()

            return registry.call(
                "type_text",
                JSONObject().put("text", value)
            )
        }

        if (
            input.startsWith("open ") ||
            input.startsWith("launch ") ||
            input.startsWith("start ")
        ) {
            val appName = command.substringAfter(" ").trim()

            return registry.call(
                "open_app",
                JSONObject().put("app", appName)
            )
        }

        if (input.contains("accessibility settings")) {
            return registry.call(
                "open_accessibility_settings",
                JSONObject()
            )
        }

        return offlineResponse(command)
    }

    private fun offlineResponse(command: String): String {
        return when {
            command.contains("help", ignoreCase = true) ->
                """
                I can currently help with:
                - Opening installed applications
                - Reading accessible screen text
                - Clicking accessible screen elements
                - Entering text into focused fields
                - Going back
                - Checking and recording daily sales
                - Telling the time and date
                - Saving information to local memory
                - Searching imported knowledge
                - Recalling saved memories

                My full offline AI reasoning engine still needs integration.
                """.trimIndent()

            else ->
                "I heard you say: $command. I can search your saved knowledge, but my full offline AI reasoning engine still needs to be connected."
        }
    }
}
