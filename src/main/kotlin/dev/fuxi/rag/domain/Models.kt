package dev.fuxi.rag.domain

import kotlinx.serialization.Serializable

@Serializable
data class DocumentSummary(
    val id: String,
    val title: String,
    val chunkCount: Int,
    val createdAtIso: String,
)

data class DocumentChunk(
    val id: String,
    val documentId: String,
    val documentTitle: String,
    val chunkIndex: Int,
    val content: String,
    val embedding: FloatArray,
)

@Serializable
data class Citation(
    val documentTitle: String,
    val chunkIndex: Int,
    val score: Double,
    val excerpt: String,
)

@Serializable
data class UploadDocumentRequest(
    val title: String,
    val content: String,
)

@Serializable
data class AskRequest(
    val question: String,
    val topK: Int = 3,
)

@Serializable
data class AskResponse(
    val answer: String,
    val provider: String,
    val latencyMs: Long,
    val estimatedTokens: Int,
    val citations: List<Citation>,
)

@Serializable
data class StreamTokenEvent(
    val token: String,
)
