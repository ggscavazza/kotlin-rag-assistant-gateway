package dev.fuxi.rag.domain

import java.time.Instant
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

data class ScoredChunk(
    val chunk: DocumentChunk,
    val score: Double,
)

class InMemoryVectorStore {
    private val documents = CopyOnWriteArrayList<DocumentSummary>()
    private val chunks = CopyOnWriteArrayList<DocumentChunk>()

    fun indexDocument(
        title: String,
        rawContent: String,
    ): DocumentSummary {
        val docId = UUID.randomUUID().toString()
        val sliced = chunkMarkdown(rawContent)
        val createdChunks =
            sliced.mapIndexed { index, text ->
                DocumentChunk(
                    id = UUID.randomUUID().toString(),
                    documentId = docId,
                    documentTitle = title.trim(),
                    chunkIndex = index,
                    content = text,
                    embedding = generateLocalEmbedding(text),
                )
            }
        chunks.addAll(createdChunks)
        val summary =
            DocumentSummary(
                id = docId,
                title = title.trim(),
                chunkCount = createdChunks.size,
                createdAtIso = Instant.now().toString(),
            )
        documents.add(summary)
        return summary
    }

    fun listDocuments(): List<DocumentSummary> = documents.toList()

    fun search(
        query: String,
        topK: Int = 3,
    ): List<ScoredChunk> {
        val queryVec = generateLocalEmbedding(query)
        return chunks
            .map { chunk -> ScoredChunk(chunk, cosineSimilarity(queryVec, chunk.embedding)) }
            .sortedByDescending { it.score }
            .take(topK.coerceIn(1, 10))
    }
}
