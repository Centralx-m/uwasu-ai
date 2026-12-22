
// app/src/main/java/com/uwasu/agent/UwasuMemory.kt

package com.uwasu.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

object UwasuMemory {

    private const val DIRECTORY = "uwasu/memory"
    private const val MEMORY_FILE = "knowledge.json"

    private fun memoryFile(context: Context): File {
        val directory = File(context.filesDir, DIRECTORY)

        if (!directory.exists()) {
            directory.mkdirs()
        }

        return File(directory, MEMORY_FILE)
    }

    @Synchronized
    private fun load(context: Context): JSONArray {
        return try {
            val file = memoryFile(context)

            if (!file.exists()) {
                JSONArray()
            } else {
                JSONArray(file.readText())
            }
        } catch (_: Exception) {
            JSONArray()
        }
    }

    @Synchronized
    private fun save(
        context: Context,
        entries: JSONArray
    ): Boolean {
        return try {
            val file = memoryFile(context)
            val temporary = File(file.parentFile, "$MEMORY_FILE.tmp")

            temporary.writeText(entries.toString(2))

            if (file.exists() && !file.delete()) {
                temporary.delete()
                return false
            }

            if (!temporary.renameTo(file)) {
                temporary.copyTo(file, overwrite = true)
                temporary.delete()
            }

            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun remember(
        context: Context,
        title: String,
        content: String,
        source: String = "user"
    ): String {
        if (title.isBlank() || content.isBlank()) {
            return "Memory title and content cannot be empty."
        }

        val entries = load(context)

        val entry = JSONObject().apply {
            put("id", UUID.randomUUID().toString())
            put("title", title.trim())
            put("content", content.trim())
            put("source", source)
            put("created_at", System.currentTimeMillis())
        }

        entries.put(entry)

        return if (save(context, entries)) {
            "I have saved '$title' in my local memory."
        } else {
            "I could not save this memory."
        }
    }

    @Synchronized
    fun search(
        context: Context,
        query: String,
        limit: Int = 10
    ): String {
        if (query.isBlank()) {
            return "Tell me what knowledge you want me to find."
        }

        val terms = query.lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .filter { it.length > 1 }
            .distinct()

        if (terms.isEmpty()) {
            return "Please provide a more specific search."
        }

        val entries = load(context)
        val matches = mutableListOf<Pair<Int, JSONObject>>()

        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index) ?: continue

            val title = entry.optString("title")
            val content = entry.optString("content")

            val searchable = "$title $content"
                .lowercase(Locale.ROOT)

            val score = terms.count { term ->
                searchable.contains(term)
            }

            if (score > 0) {
                matches.add(Pair(score, entry))
            }
        }

        val results = matches
            .sortedByDescending { it.first }
            .take(limit.coerceIn(1, 50))

        if (results.isEmpty()) {
            return "I could not find matching information in my local memory."
        }

        return results.joinToString("\n\n") { (_, entry) ->
            "TITLE: ${entry.optString("title")}\n" +
                "SOURCE: ${entry.optString("source")}\n" +
                "INFORMATION: ${entry.optString("content")}"
        }
    }

    @Synchronized
    fun recall(context: Context): String {
        val entries = load(context)

        if (entries.length() == 0) {
            return "My local memory is currently empty."
        }

        val latest = entries.optJSONObject(entries.length() - 1)
            ?: return "No readable memories found."

        return "I currently have ${entries.length()} saved memories. " +
            "The latest is '${latest.optString("title")}'."
    }

    @Synchronized
    fun getAll(context: Context): List<JSONObject> {
        val entries = load(context)
        val result = mutableListOf<JSONObject>()

        for (index in 0 until entries.length()) {
            entries.optJSONObject(index)?.let {
                result.add(JSONObject(it.toString()))
            }
        }

        return result
    }

    @Synchronized
    fun delete(
        context: Context,
        id: String
    ): Boolean {
        val entries = load(context)
        val updated = JSONArray()
        var found = false

        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index) ?: continue

            if (entry.optString("id") == id) {
                found = true
            } else {
                updated.put(entry)
            }
        }

        return found && save(context, updated)
    }

    @Synchronized
    fun clear(context: Context): Boolean {
        return save(context, JSONArray())
    }

    fun count(context: Context): Int {
        return load(context).length()
    }
}
