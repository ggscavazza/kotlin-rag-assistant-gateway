package dev.fuxi.rag

import dev.fuxi.rag.domain.FixedWindowRateLimiter
import dev.fuxi.rag.domain.InMemoryVectorStore
import dev.fuxi.rag.llm.GroundedFallbackProvider
import dev.fuxi.rag.llm.LlmGateway
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RagRoutesTest {
    @Test
    fun `uploads document, answers with citations, and enforces 429 rate limit`() =
        testApplication {
            val store = InMemoryVectorStore()
            val gateway = LlmGateway(listOf(GroundedFallbackProvider()))
            val limiter = FixedWindowRateLimiter(limitPerMinute = 1)

            application {
                ragModule(store, gateway, limiter)
            }

            val upload =
                client.post("/api/v1/documents") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"title":"Architecture","content":"Transactional Outbox prevents dual-write loss."}""")
                }
            assertEquals(HttpStatusCode.Created, upload.status)

            val ask1 =
                client.post("/api/v1/ask") {
                    header("X-Api-Key", "client-1")
                    contentType(ContentType.Application.Json)
                    setBody("""{"question":"What prevents dual-write loss?"}""")
                }
            assertEquals(HttpStatusCode.OK, ask1.status)
            assertTrue(ask1.bodyAsText().contains("Architecture"))
            assertTrue(ask1.bodyAsText().contains("grounded-fallback"))

            val ask2 =
                client.post("/api/v1/ask") {
                    header("X-Api-Key", "client-1")
                    contentType(ContentType.Application.Json)
                    setBody("""{"question":"Second query"}""")
                }
            assertEquals(HttpStatusCode.TooManyRequests, ask2.status)

            val health = client.get("/health")
            assertEquals(HttpStatusCode.OK, health.status)
        }
}
