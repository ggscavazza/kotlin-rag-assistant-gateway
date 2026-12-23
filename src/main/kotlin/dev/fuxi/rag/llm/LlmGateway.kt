package dev.fuxi.rag.llm

import dev.fuxi.rag.domain.CircuitBreaker
import dev.fuxi.rag.domain.Citation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface LlmProvider {
    val name: String

    suspend fun generate(
        question: String,
        citations: List<Citation>,
    ): String
}

class GroundedFallbackProvider : LlmProvider {
    override val name: String = "grounded-fallback"

    override suspend fun generate(
        question: String,
        citations: List<Citation>,
    ): String {
        if (citations.isEmpty()) {
            return "No indexed documentation matched '$question'. Upload a Markdown guide first."
        }
        val context =
            citations.joinToString("\n\n") { citation ->
                "- [${citation.documentTitle} #${citation.chunkIndex}]: ${citation.excerpt}"
            }
        return "Based on the indexed documentation for '$question':\n\n$context"
    }
}

data class FallbackAnswer(
    val text: String,
    val providerName: String,
)

class LlmGateway(
    private val providers: List<LlmProvider>,
    private val breakers: Map<String, CircuitBreaker> = providers.associate { it.name to CircuitBreaker() },
) {
    suspend fun ask(
        question: String,
        citations: List<Citation>,
    ): FallbackAnswer {
        var lastError: Exception? = null
        for (provider in providers) {
            val breaker = breakers[provider.name]
            if (breaker != null && !breaker.allowRequest()) {
                continue
            }
            try {
                val answer = provider.generate(question, citations)
                breaker?.recordSuccess()
                return FallbackAnswer(answer, provider.name)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                breaker?.recordFailure()
                lastError = e
            }
        }
        throw IllegalStateException("All LLM providers failed.", lastError)
    }

    fun streamTokens(
        fullAnswer: String,
        delayMs: Long = 20L,
    ): Flow<String> =
        flow {
            val words = fullAnswer.split(Regex("(?<=\\s)"))
            for (word in words) {
                if (word.isNotEmpty()) {
                    emit(word)
                    if (delayMs > 0L) delay(delayMs)
                }
            }
        }
}
