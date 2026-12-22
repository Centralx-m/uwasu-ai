
// app/src/main/java/com/uwasu/agent/OfflineBrain.kt

package com.uwasu.agent

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineBrain(context: Context) {

    private val appContext = context.applicationContext

    fun respond(prompt: String): String {
        val question = prompt.trim()

        if (question.isEmpty()) {
            return "I'm listening. What would you like me to do?"
        }

        val lower = question.lowercase(Locale.ROOT)

        // Greetings
        if (lower in listOf("hi", "hello", "hey", "hello uwasu", "sannu")) {
            return "Hello! I'm Uwasu. How can I help you?"
        }

        // Identity
        if (lower.contains("who are you") || lower.contains("your name")) {
            return "I'm Uwasu, your personal offline-first AI assistant."
        }

        // Date and time
        if (lower.contains("what time") || lower == "time") {
            return "The current time is ${
                SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            }."
        }

        if (
            lower.contains("what date") ||
            lower.contains("today's date") ||
            lower == "date"
        ) {
            return "Today's date is ${
                SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault())
                    .format(Date())
            }."
        }

        // Save a lesson
        if (lower.startsWith("teach uwasu:")) {
            val lesson = question.substringAfter(":").trim()

            if (lesson.isBlank()) {
                return "Please provide the lesson you want me to learn."
            }

            return UwasuMemory.remember(
                context = appContext,
                title = "User lesson",
                content = lesson,
                source = "user_lesson"
            )
        }

        // Save personal information
        if (lower.startsWith("remember this:")) {
            val information = question.substringAfter(":").trim()

            if (information.isBlank()) {
                return "Please provide the information you want me to remember."
            }

            return UwasuMemory.remember(
                context = appContext,
                title = "Personal information",
                content = information,
                source = "personal_memory"
            )
        }

        // Save a titled note
        if (lower.startsWith("remember ")) {
            val content = question.substringAfter("remember ", "").trim()
            val separator = content.indexOf(":")

            if (separator > 0 && separator < content.lastIndex) {
                return UwasuMemory.remember(
                    context = appContext,
                    title = content.substring(0, separator).trim(),
                    content = content.substring(separator + 1).trim(),
                    source = "user_command"
                )
            }
        }

        // Show saved knowledge
        if (
            lower.contains("what have you learned") ||
            lower.contains("show what you learned") ||
            lower.contains("show my knowledge")
        ) {
            val entries = UwasuMemory.getAll(appContext)

            if (entries.isEmpty()) {
                return "I haven't received any lessons yet. Import a file or teach me something."
            }

            return entries.takeLast(10).joinToString("\n\n") { entry ->
                "TITLE: ${entry.optString("title")}\n" +
                    "INFORMATION: ${entry.optString("content")}"
            }
        }

        // Memory count
        if (
            lower == "recall" ||
            lower == "my memory" ||
            lower == "check my memory"
        ) {
            return UwasuMemory.recall(appContext)
        }

        // Search imported files and saved knowledge
        val searchPrefixes = listOf(
            "search my knowledge for ",
            "search knowledge for ",
            "search memory for ",
            "find in my knowledge ",
            "find in memory ",
            "look up "
        )

        for (prefix in searchPrefixes) {
            if (lower.startsWith(prefix)) {
                val searchTerm = question.substring(prefix.length).trim()

                return UwasuMemory.search(
                    appContext,
                    searchTerm
                )
            }
        }

        // Search using natural-language questions
        val questionPrefixes = listOf(
            "what do you know about ",
            "what have i taught you about ",
            "tell me what you know about ",
            "find information about "
        )

        for (prefix in questionPrefixes) {
            if (lower.startsWith(prefix)) {
                val searchTerm = question.substring(prefix.length).trim()

                return UwasuMemory.search(
                    appContext,
                    searchTerm
                )
            }
        }

        // Search knowledge for other questions.
        val result = UwasuMemory.search(
            appContext,
            question,
            5
        )

        if (
            !result.startsWith(
                "I could not find matching information",
                ignoreCase = true
            ) &&
            !result.startsWith(
                "Tell me what knowledge",
                ignoreCase = true
            )
        ) {
            return "I found this information in your local knowledge:\n\n$result"
        }

        return "I don't have enough information in my saved knowledge to answer that yet. You can teach me by typing: Teach Uwasu: followed by the information."
    }
}
