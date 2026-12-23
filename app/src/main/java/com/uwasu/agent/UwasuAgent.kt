// app/src/main/java/com/uwasu/agent/UwasuAgent.kt

package com.uwasu.agent

import android.content.Context
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONObject

/**
 * Routes explicit phone and memory commands first, then uses the on-device
 * LiteRT-LM engine for open-ended requests when a compatible model is installed.
 * All model initialization and inference are delegated to OfflineLlmEngine's
 * background executor.
 */
object UwasuAgent {

    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val edgeEngineLock = Any()

    @Volatile
    private var edgeEngine: OfflineLlmEngine? = null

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

            tts = TextToSpeech(context.applicationContext) { status ->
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

    /**
     * Releases the currently loaded model before its file is replaced.
     * The callback runs on the main thread after native resources are closed.
     */
    fun prepareForModelReplacement(onReady: () -> Unit) {
        val current = synchronized(edgeEngineLock) { edgeEngine }
        if (current == null) {
            mainHandler.post(onReady)
            return
        }

        current.close {
            synchronized(edgeEngineLock) {
                if (edgeEngine === current) {
                    edgeEngine = null
                }
            }
            onReady()
        }
    }

    fun shutdown() {
        ttsReady = false
        initialized = false

        synchronized(this) {
            tts?.stop()
            tts?.shutdown()
            tts = null
        }

        synchronized(edgeEngineLock) {
            edgeEngine?.shutdownExecutor()
            edgeEngine = null
        }
    }

    fun run(
        context: Context,
        command: String,
        onResult: (String) -> Unit
    ) {
        val appContext = context.applicationContext

        worker.execute {
            val immediate = try {
                processCommand(appContext, command.trim())
            } catch (error: Exception) {
                "I encountered an error: ${error.message ?: "Unknown error"}"
            }

            if (immediate != null) {
                deliver(immediate, onResult)
                return@execute
            }

            // Do not initialize the native model runtime unless a model exists.
            val modelStatus = UwasuLocalModelStore(appContext).inspect()
            if (!modelStatus.installed) {
                deliver(OfflineBrain(appContext).respond(command), onResult)
                return@execute
            }

            val engine = synchronized(edgeEngineLock) {
                edgeEngine ?: OfflineLlmEngine(appContext).also {
                    edgeEngine = it
                }
            }

            engine.initialize { initialization ->
                initialization.fold(
                    onSuccess = {
                        val knowledge = UwasuMemory.search(appContext, command, 5)
                        engine.ask(command, knowledge) { inference ->
                            val response = inference.fold(
                                onSuccess = { answer -> answer },
                                onFailure = { error ->
                                    "On-device Edge AI could not complete this request: " +
                                        "${error.message ?: "unknown inference error"}. " +
                                        "Local command fallback: " +
                                        OfflineBrain(appContext).respond(command)
                                }
                            )
                            deliver(response, onResult)
                        }
                    },
                    onFailure = { error ->
                        val fallback = OfflineBrain(appContext).respond(command)
                        deliver(
                            "The installed Edge AI model could not be loaded: " +
                                "${error.message ?: "unknown model error"}\n\n" +
                                "Local fallback: $fallback",
                            onResult
                        )
                    }
                )
            }
        }
    }

    private fun deliver(
        response: String,
        onResult: (String) -> Unit
    ) {
        mainHandler.post {
            speak(response)
            onResult(response)
        }
    }

    /**
     * Returns null only when the request is not a built-in command and should
     * be passed to the local generative model (or the non-generative fallback).
     */
    private fun processCommand(
        context: Context,
        command: String
    ): String? {

        if (command.isBlank()) {
            return "I didn't hear a command."
        }

        val input = command.lowercase(Locale.ROOT)

        if (
            input.startsWith("remember ") ||
            input.startsWith("save to memory ")
        ) {
            val content = command.substringAfter(" ", "").trim()
            val separator = content.indexOf(":")

            if (separator <= 0 || separator == content.lastIndex) {
                return "Please use this format: Remember title: information to save."
            }

            return UwasuMemory.remember(
                context,
                content.substring(0, separator).trim(),
                content.substring(separator + 1).trim(),
                "voice_or_command"
            )
        }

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
                return UwasuMemory.search(
                    context,
                    command.substring(prefix.length).trim()
                )
            }
        }

        val questionPrefixes = listOf(
            "what do you know about ",
            "what have i taught you about ",
            "tell me what you know about ",
            "find information about "
        )

        for (prefix in questionPrefixes) {
            if (input.startsWith(prefix)) {
                return UwasuMemory.search(
                    context,
                    command.substring(prefix.length).trim()
                )
            }
        }

        if (
            input == "recall" ||
            input == "my memory" ||
            input == "check my memory" ||
            input == "what do you remember"
        ) {
            return UwasuMemory.recall(context)
        }

        if (input in listOf("hello", "hi", "hi uw asu", "sannu")) {
            return "Hello. I am Uwasu, your personal assistant."
        }

        if (input.contains("your name") || input.contains("who are you")) {
            return "My name is Uwasu. I am your personal AI assistant."
        }

        if (input.contains("what time") || input == "time") {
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

        if (input.contains("daily sales") || input.contains("today's sales")) {
            return registry.call("get_daily_sales", JSONObject())
        }

        if (input.startsWith("record sale") || input.startsWith("record a sale")) {
            val amount = Regex(
                """(?:₦|naira\s*)?([\d,]+(?:\.\d{1,2})?)""",
                RegexOption.IGNORE_CASE
            ).find(input)?.groupValues?.get(1)
                ?: return "Please tell me the sale amount."

            val numericAmount = amount.replace(",", "").toDoubleOrNull()
                ?: return "That sale amount is invalid."

            return registry.call(
                "record_sale",
                JSONObject().put("amount", numericAmount)
            )
        }

        if (input == "read screen" || input.contains("read my screen")) {
            return registry.call("read_screen", JSONObject())
        }

        if (input == "go back" || input.contains("go to previous screen")) {
            return registry.call("go_back", JSONObject())
        }

        if (input.startsWith("click ") || input.startsWith("tap ")) {
            return registry.call(
                "click_text",
                JSONObject().put("text", command.substringAfter(" ").trim())
            )
        }

        if (input.startsWith("type ")) {
            return registry.call(
                "type_text",
                JSONObject().put("text", command.substringAfter(" ").trim())
            )
        }

        if (
            input.startsWith("open ") ||
            input.startsWith("launch ") ||
            input.startsWith("start ")
        ) {
            return registry.call(
                "open_app",
                JSONObject().put("app", command.substringAfter(" ").trim())
            )
        }

        if (input.contains("accessibility settings")) {
            return registry.call("open_accessibility_settings", JSONObject())
        }

        if (input.contains("help", ignoreCase = true)) {
            return """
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
                - Answering open-ended questions with an installed compatible
                  on-device LiteRT-LM model
            """.trimIndent()
        }

        return null
    }
}
