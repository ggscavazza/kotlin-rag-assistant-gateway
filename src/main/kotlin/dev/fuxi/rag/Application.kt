package dev.fuxi.rag

import dev.fuxi.rag.domain.AskRequest
import dev.fuxi.rag.domain.AskResponse
import dev.fuxi.rag.domain.Citation
import dev.fuxi.rag.domain.FixedWindowRateLimiter
import dev.fuxi.rag.domain.InMemoryVectorStore
import dev.fuxi.rag.domain.StreamTokenEvent
import dev.fuxi.rag.domain.UploadDocumentRequest
import dev.fuxi.rag.domain.estimateTokens
import dev.fuxi.rag.domain.validateQuestion
import dev.fuxi.rag.llm.GroundedFallbackProvider
import dev.fuxi.rag.llm.LlmGateway
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.sse.SSE
import io.ktor.server.sse.sse
import io.ktor.sse.ServerSentEvent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

private val ragJson =
    Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8083
    val rateLimit = System.getenv("RATE_LIMIT_PER_MINUTE")?.toIntOrNull() ?: 30
    val vectorStore =
        InMemoryVectorStore().apply {
            indexDocument(
                title = "Kotlin Portfolio Overview",
                rawContent =
                    "This portfolio covers 5 Kotlin projects from Junior to Senior: " +
                        "kotlin-cli-ledger (CLI, Null Safety, BigDecimal), " +
                        "kotlin-expense-api (Spring Boot 3, PostgreSQL, JWT rotation, PWA), " +
                        "kotlin-async-market-aggregator (Ktor, Coroutines, StateFlow, SSE PWA), " +
                        "kotlin-event-processor (Hexagonal, Outbox, RabbitMQ, Idempotency, DLQ), " +
                        "and kotlin-rag-assistant-gateway (RAG, pgvector, SSE streaming, circuit breaker).",
            )
        }
    val gateway = LlmGateway(listOf(GroundedFallbackProvider()))
    val limiter = FixedWindowRateLimiter(rateLimit)

    embeddedServer(Netty, port = port) {
        ragModule(vectorStore, gateway, limiter)
    }.start(wait = true)
}

fun Application.ragModule(
    vectorStore: InMemoryVectorStore,
    gateway: LlmGateway,
    rateLimiter: FixedWindowRateLimiter,
) {
    val log = LoggerFactory.getLogger("RagGateway")

    install(ContentNegotiation) {
        json(ragJson)
    }
    install(CORS) {
        anyHost()
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-Api-Key")
    }
    install(SSE)

    routing {
        get("/health") {
            call.respond(mapOf("status" to "UP", "documents" to vectorStore.listDocuments().size.toString()))
        }

        get("/api/v1/documents") {
            call.respond(vectorStore.listDocuments())
        }

        post("/api/v1/documents") {
            val req = call.receive<UploadDocumentRequest>()
            if (req.title.isBlank() || req.content.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Title and content are required."))
                return@post
            }
            val summary = vectorStore.indexDocument(req.title, req.content)
            call.respond(HttpStatusCode.Created, summary)
        }

        post("/api/v1/ask") {
            val apiKey = call.request.headers["X-Api-Key"] ?: "anonymous"
            if (!rateLimiter.allow(apiKey)) {
                call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Rate limit exceeded."))
                return@post
            }
            val req = call.receive<AskRequest>()
            val question = validateQuestion(req.question)
            if (question == null) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Invalid or oversized question."))
                return@post
            }

            val start = System.currentTimeMillis()
            val citations =
                vectorStore.search(question, req.topK).map { scored ->
                    Citation(
                        documentTitle = scored.chunk.documentTitle,
                        chunkIndex = scored.chunk.chunkIndex,
                        score = "%.3f".format(scored.score).replace(',', '.').toDouble(),
                        excerpt = scored.chunk.content,
                    )
                }
            val result = gateway.ask(question, citations)
            val latencyMs = System.currentTimeMillis() - start
            val tokens = estimateTokens(question) + estimateTokens(result.text)
            log.info("RAG query answered by provider={} latencyMs={} estimatedTokens={}", result.providerName, latencyMs, tokens)

            call.respond(
                AskResponse(
                    answer = result.text,
                    provider = result.providerName,
                    latencyMs = latencyMs,
                    estimatedTokens = tokens,
                    citations = citations,
                ),
            )
        }

        get("/api/v1/ask/stream") {
            val apiKey = call.request.headers["X-Api-Key"] ?: "anonymous"
            if (!rateLimiter.allow(apiKey)) {
                call.respondText("Rate limit exceeded", status = HttpStatusCode.TooManyRequests)
                return@get
            }
        }

        sse("/api/v1/stream") {
            val rawQuestion = call.request.queryParameters["q"] ?: ""
            val question = validateQuestion(rawQuestion)
            if (question == null) {
                send(ServerSentEvent(data = """{"error":"Invalid or oversized question."}""", event = "error"))
                return@sse
            }
            val start = System.currentTimeMillis()
            val citations =
                vectorStore.search(question, topK = 3).map { scored ->
                    Citation(
                        documentTitle = scored.chunk.documentTitle,
                        chunkIndex = scored.chunk.chunkIndex,
                        score = "%.3f".format(scored.score).replace(',', '.').toDouble(),
                        excerpt = scored.chunk.content,
                    )
                }
            val answer = gateway.ask(question, citations)
            gateway.streamTokens(answer.text, delayMs = 15L).collect { token ->
                send(ServerSentEvent(data = ragJson.encodeToString(StreamTokenEvent(token)), event = "token"))
            }
            val meta =
                AskResponse(
                    answer = answer.text,
                    provider = answer.providerName,
                    latencyMs = System.currentTimeMillis() - start,
                    estimatedTokens = estimateTokens(question) + estimateTokens(answer.text),
                    citations = citations,
                )
            send(ServerSentEvent(data = ragJson.encodeToString(meta), event = "done"))
        }
    }
}
