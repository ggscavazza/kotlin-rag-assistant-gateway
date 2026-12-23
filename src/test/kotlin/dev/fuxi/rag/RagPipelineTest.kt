package dev.fuxi.rag

import dev.fuxi.rag.domain.CircuitBreaker
import dev.fuxi.rag.domain.Citation
import dev.fuxi.rag.domain.FixedWindowRateLimiter
import dev.fuxi.rag.domain.InMemoryVectorStore
import dev.fuxi.rag.domain.chunkMarkdown
import dev.fuxi.rag.domain.validateQuestion
import dev.fuxi.rag.llm.GroundedFallbackProvider
import dev.fuxi.rag.llm.LlmGateway
import dev.fuxi.rag.llm.LlmProvider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RagPipelineTest {
    @Test
    fun `chunkMarkdown splits long content with overlap and rejects oversized prompts`() {
        val longText = "Kotlin ".repeat(150)
        val chunks = chunkMarkdown(longText, maxChars = 200, overlapChars = 40)
        assertTrue(chunks.size >= 5)
        assertNull(validateQuestion("   "))
        assertNull(validateQuestion("a".repeat(2_001)))
        assertEquals("What is RAG?", validateQuestion("  What is RAG?\u0000  "))
    }

    @Test
    fun `vector store retrieves most relevant document chunk`() {
        val store = InMemoryVectorStore()
        store.indexDocument("Payments", "Stripe webhooks handle invoice payment retries idempotently.")
        store.indexDocument("Coroutines", "Kotlin StateFlow caches latest market snapshot for SSE streaming.")

        val top = store.search("Kotlin StateFlow SSE", topK = 1).single()
        assertEquals("Coroutines", top.chunk.documentTitle)
        assertTrue(top.score > 0.0)
    }

    @Test
    fun `rate limiter enforces per-key quota within window`() {
        var now = 1_000L
        val limiter = FixedWindowRateLimiter(limitPerMinute = 2, nowMs = { now })

        assertTrue(limiter.allow("key-a"))
        assertTrue(limiter.allow("key-a"))
        assertFalse(limiter.allow("key-a"))
        assertTrue(limiter.allow("key-b"))

        now += 61_000L
        assertTrue(limiter.allow("key-a"))
    }

    @Test
    fun `circuit breaker trips after threshold and gateway falls back cleanly`() =
        runTest {
            val failing =
                object : LlmProvider {
                    override val name = "primary-failing"

                    override suspend fun generate(
                        question: String,
                        citations: List<Citation>,
                    ): String = throw RuntimeException("upstream down")
                }
            val breaker = CircuitBreaker(failureThreshold = 2, openDurationMs = 30_000L)
            val gateway =
                LlmGateway(
                    providers = listOf(failing, GroundedFallbackProvider()),
                    breakers = mapOf(failing.name to breaker),
                )
            val citation = Citation("Guide", 0, 0.9, "Use sealed interface for typed errors.")

            val r1 = gateway.ask("How to model errors?", listOf(citation))
            assertEquals("grounded-fallback", r1.providerName)
            assertFalse(breaker.isOpen())

            val r2 = gateway.ask("How to model errors?", listOf(citation))
            assertEquals("grounded-fallback", r2.providerName)
            assertTrue(breaker.isOpen())

            val tokens = gateway.streamTokens("Hello Kotlin RAG", delayMs = 0L).toList()
            assertEquals("Hello Kotlin RAG", tokens.joinToString(""))
        }
}
