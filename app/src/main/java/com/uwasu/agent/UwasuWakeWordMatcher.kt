// app/src/main/java/com/uwasu/agent/UwasuWakeWordMatcher.kt

package com.uwasu.agent

import java.util.Locale

/**
 * Matches a wake phrase in recognized speech text.
 *
 * This is text matching after speech recognition. It is NOT an always-on
 * acoustic wake-word detector. A dedicated local keyword-spotting model
 * must be integrated for that capability.
 */
class UwasuWakeWordMatcher(
    wakeWords: Set<String> = setOf("uwasu")
) {

    private val phrases = wakeWords
        .map { normalize(it) }
        .filter { it.isNotBlank() }
        .toSet()

    data class Match(
        val activated: Boolean,
        val remainingCommand: String
    )

    fun match(recognizedText: String): Match {
        val original = recognizedText.trim()
        if (original.isBlank()) return Match(false, "")

        val normalized = normalize(original)

        for (phrase in phrases.sortedByDescending { it.length }) {
            if (normalized == phrase) {
                return Match(true, "")
            }

            if (normalized.startsWith("$phrase ")) {
                val remaining = original.substringAfterFirstPhrase(phrase)
                return Match(true, remaining)
            }

            val index = normalized.indexOf(" $phrase ")
            if (index >= 0) {
                val end = index + phrase.length + 2
                val remaining = original.drop(end).trim()
                return Match(true, remaining)
            }
        }

        return Match(false, "")
    }

    private fun normalize(value: String): String {
        return value.lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun String.substringAfterFirstPhrase(phrase: String): String {
        val words = trim().split(Regex("""\s+"""))
        val phraseWords = phrase.split(" ")
        return words.drop(phraseWords.size).joinToString(" ").trim()
    }
}
