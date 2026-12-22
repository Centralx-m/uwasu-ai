
// app/src/main/java/com/uwasu/agent/OfflineBrain.kt

package com.uwasu.agent

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineBrain(context: Context) {

    private val memory = UwasuMemory(context.applicationContext)

    fun respond(prompt: String): String {
        val question = prompt.trim()

        if (question.isEmpty()) {
            return "I'm listening. What would you like me to do?"
        }

        val lower = question.lowercase(Locale.ROOT)

        return when {
            lower in listOf("hi", "hello", "hey", "hello uwasu") ->
                "Hello! I'm Uwasu. How can I help you?"

            lower.contains("what time") ||
            lower == "time" ->
                "The current time is ${
                    SimpleDateFormat("hh:mm a", Locale.getDefault())
                        .format(Date())
                }."

            lower.contains("what date") ||
            lower.contains("today's date") ||
            lower == "date" ->
                "Today's date is ${
                    SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault())
                        .format(Date())
                }."

            lower.startsWith("teach uwasu:") -> {
                val lesson = question.substringAfter(":").trim()

                if (lesson.isBlank()) {
                    "Please provide something you want me to learn."
                } else {
                    memory.teach(lesson)
                    "I've saved that lesson in my local memory."
                }
            }

            lower.startsWith("remember this:") -> {
                val information = question.substringAfter(":").trim()

                if (information.isBlank()) {
                    "Please provide the information you want me to remember."
                } else {
                    memory.remember(
                        question = "User information",
                        answer = information,
                        category = "personal"
                    )
                    "I've saved that information on this device."
                }
            }

            lower.contains("what have you learned") ||
            lower.contains("show what you learned") -> {
                val lessons = memory.getTaughtKnowledge()

                if (lessons.isEmpty()) {
                    "I haven't received any lessons yet. You can teach me by typing: Teach Uwasu: followed by your lesson."
                } else {
                    lessons.takeLast(10).joinToString(
                        separator = "\n\n"
                    ) { item ->
                        "Lesson: ${item.question}\n${item.answer}"
                    }
                }
            }

            else -> findInKnowledge(question)
                ?: "I don't have enough information to answer that offline yet. You can teach me using: Teach Uwasu: followed by the information."
        }
    }

    private fun findInKnowledge(question: String): String? {
        val words = question.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 2 }
            .toSet()

        if (words.isEmpty()) return null

        return memory.getTaughtKnowledge()
            .map { item ->
                val content = "${item.question} ${item.answer}"
                val contentWords = content.lowercase(Locale.ROOT)
                    .split(Regex("[^\\p{L}\\p{N}]+"))
                    .toSet()

                val score = words.intersect(contentWords).size
                item to score
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
            ?.let { "${it.question}\n${it.answer}" }
    }
}
