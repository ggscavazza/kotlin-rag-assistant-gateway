package dev.fuxi.rag.domain

import kotlin.math.sqrt

const val MAX_PROMPT_LENGTH = 2_000
const val EMBEDDING_DIMENSIONS = 64

fun sanitizeInput(raw: String): String =
    raw
        .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), " ")
        .trim()

fun validateQuestion(raw: String): String? {
    val clean = sanitizeInput(raw)
    if (clean.isEmpty() || clean.length > MAX_PROMPT_LENGTH) {
        return null
    }
    return clean
}

fun chunkMarkdown(
    text: String,
    maxChars: Int = 450,
    overlapChars: Int = 60,
): List<String> {
    val clean = sanitizeInput(text)
    if (clean.isEmpty()) return emptyList()
    if (clean.length <= maxChars) return listOf(clean)

    val chunks = mutableListOf<String>()
    var start = 0
    while (start < clean.length) {
        val end = minOf(clean.length, start + maxChars)
        chunks.add(clean.substring(start, end).trim())
        if (end >= clean.length) break
        start = maxOf(start + 1, end - overlapChars)
    }
    return chunks.filter { it.isNotEmpty() }
}

/**
 * Deterministic lightweight embedding generator (bag-of-tokens hashing) so local
 * tests, CI, and zero-key demos execute vector similarity search reliably.
 */
fun generateLocalEmbedding(
    text: String,
    dimensions: Int = EMBEDDING_DIMENSIONS,
): FloatArray {
    val vector = FloatArray(dimensions)
    val tokens =
        text
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
    if (tokens.isEmpty()) return vector

    tokens.forEach { token ->
        val idx = (token.hashCode() and 0x7FFFFFFF) % dimensions
        vector[idx] += 1f
    }
    val norm = sqrt(vector.fold(0f) { acc, v -> acc + v * v })
    if (norm > 0f) {
        for (i in vector.indices) {
            vector[i] /= norm
        }
    }
    return vector
}

fun cosineSimilarity(
    a: FloatArray,
    b: FloatArray,
): Double {
    val length = minOf(a.size, b.size)
    if (length == 0) return 0.0
    var dot = 0.0
    var normA = 0.0
    var normB = 0.0
    for (i in 0 until length) {
        dot += a[i] * b[i]
        normA += a[i] * a[i]
        normB += b[i] * b[i]
    }
    val denom = sqrt(normA) * sqrt(normB)
    return if (denom == 0.0) 0.0 else dot / denom
}

fun estimateTokens(text: String): Int = maxOf(1, (text.trim().length + 3) / 4)
