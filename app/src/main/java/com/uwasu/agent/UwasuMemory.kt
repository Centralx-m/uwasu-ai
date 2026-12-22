
// app/src/main/java/com/uwasu/agent/UwasuMemory.kt

package com.uwasu.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class UwasuMemory(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("uwasu_local_memory", Context.MODE_PRIVATE)

    private val lock = Any()

    data class MemoryItem(
        val id: Long,
        val question: String,
        val answer: String,
        val category: String,
        val createdAt: Long
    )

    fun remember(
        question: String,
        answer: String,
        category: String = "general"
    ): Boolean {
        if (question.isBlank() || answer.isBlank()) return false

        synchronized(lock) {
            val memories = readAll().toMutableList()

            memories.add(
                MemoryItem(
                    id = System.currentTimeMillis(),
                    question = question.trim(),
                    answer = answer.trim(),
                    category = category.trim(),
                    createdAt = System.currentTimeMillis()
                )
            )

            return saveAll(memories)
        }
    }

    fun teach(
        subject: String,
        information: String
    ): Boolean {
        return remember(
            question = subject,
            answer = information,
            category = "taught"
        )
    }

    fun recall(query: String): List<MemoryItem> {
        if (query.isBlank()) return emptyList()

        val terms = query.lowercase()
            .split(Regex("\\W+"))
            .filter { it.length > 1 }
            .toSet()

        return readAll()
            .map { item ->
                val searchable = (
                    item.question + " " +
                    item.answer + " " +
                    item.category
                ).lowercase()

                val score = terms.count { searchable.contains(it) }

                item to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(10)
            .map { it.first }
    }

    fun getAll(): List<MemoryItem> = readAll()

    fun getTaughtKnowledge(): List<MemoryItem> {
        return readAll().filter {
            it.category == "taught"
        }
    }

    fun forget(id: Long): Boolean {
        synchronized(lock) {
            val memories = readAll()
                .filterNot { it.id == id }

            return saveAll(memories)
        }
    }

    fun clear(): Boolean {
        synchronized(lock) {
            return preferences.edit()
                .remove("memories")
                .commit()
        }
    }

    fun count(): Int = readAll().size

    private fun readAll(): List<MemoryItem> {
        val result = mutableListOf<MemoryItem>()

        try {
            val json = preferences.getString("memories", "[]")
                ?: "[]"

            val array = JSONArray(json)

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                result.add(
                    MemoryItem(
                        id = item.optLong("id"),
                        question = item.optString("question"),
                        answer = item.optString("answer"),
                        category = item.optString("category"),
                        createdAt = item.optLong("createdAt")
                    )
                )
            }
        } catch (_: Exception) {
            // Keep the app running if stored data is damaged.
        }

        return result
    }

    private fun saveAll(
        memories: List<MemoryItem>
    ): Boolean {
        return try {
            val array = JSONArray()

            memories.forEach { memory ->
                array.put(
                    JSONObject().apply {
                        put("id", memory.id)
                        put("question", memory.question)
                        put("answer", memory.answer)
                        put("category", memory.category)
                        put("createdAt", memory.createdAt)
                    }
                )
            }

            preferences.edit()
                .putString("memories", array.toString())
                .commit()
        } catch (_: Exception) {
            false
        }
    }
}
