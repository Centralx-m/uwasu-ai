// app/src/main/java/com/uwasu/agent/UwasuKnowledgeIndex.kt

package com.uwasu.agent

import android.content.Context
import java.io.File
import java.util.Locale

/**
 * Lightweight offline keyword index over imported document text.
 *
 * Uses token overlap and inverse document frequency. It is not an embedding
 * model and does not provide semantic/vector search.
 */
class UwasuKnowledgeIndex(context: Context) {

    private val processor = UwasuDocumentProcessor(context)

    data class SearchResult(
        val documentTitle: String,
        val fileName: String,
        val score: Double,
        val excerpt: String
    )

    fun search(query: String, limit: Int = 5): List<SearchResult> {
        val queryTerms = tokenize(query).toSet()
        if (queryTerms.isEmpty()) return emptyList()

        val documents = processor.list().mapNotNull { metadata ->
            val content = runCatching { processor.read(metadata) }
                .getOrNull() ?: return@mapNotNull null
            val terms = tokenize(content)
            if (terms.isEmpty()) return@mapNotNull null
            Triple(metadata, content, terms)
        }

        if (documents.isEmpty()) return emptyList()

        val documentFrequency = mutableMapOf<String, Int>()
        queryTerms.forEach { term ->
            documentFrequency[term] = documents.count { (_, _, terms) ->
                term in terms
            }
        }

        return documents.mapNotNull { (metadata, content, terms) ->
            val frequencies = terms.groupingBy { it }.eachCount()
            val lengthNorm = 1.0 + (terms.size / 500.0)

            val score = queryTerms.sumOf { term ->
                val tf = frequencies[term] ?: 0
                if (tf == 0) 0.0
                else {
                    val df = documentFrequency[term] ?: 0
                    val idf = kotlin.math.ln(
                        1.0 + (documents.size - df + 0.5) / (df + 0.5)
                    )
                    (tf.toDouble() / lengthNorm) * idf
                }
            }

            if (score <= 0.0) return@mapNotNull null

            SearchResult(
                documentTitle = metadata.title,
                fileName = metadata.fileName,
                score = score,
                excerpt = makeExcerpt(content, queryTerms)
            )
        }.sortedByDescending { it.score }.take(limit.coerceIn(1, 20))
    }

    fun indexedDocumentCount(): Int = processor.list().size

    private fun tokenize(value: String): List<String> {
        return value.lowercase(Locale.ROOT)
            .split(Regex("""[^\p{L}\p{N}]+"""))
            .filter { it.length >= 2 }
    }

    private fun makeExcerpt(content: String, terms: Set<String>): String {
        val lower = content.lowercase(Locale.ROOT)
        val firstMatch = terms.map { lower.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull() ?: 0

        val start = (firstMatch - 100).coerceAtLeast(0)
        val end = (firstMatch + 260).coerceAtMost(content.length)

        return content.substring(start, end)
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
