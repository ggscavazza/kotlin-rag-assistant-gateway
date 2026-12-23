# Kotlin RAG Assistant Gateway

Applied AI documentation assistant gateway combining Markdown chunking, vector similarity search (`pgvector`), SSE `Flow<String>` streaming, rate limiting, circuit breaker, LLM provider fallback, and an installable PWA chat interface.

## Language

**Document Chunk**:
A bounded, sanitized slice of an uploaded technical document paired with its embedding vector and source metadata for citation.
_Avoid_: Snippet, blob

**Citation**:
A traceable reference (document title, chunk index, similarity score, excerpt) returned alongside every grounded answer.
_Avoid_: Link, footnote

**Provider Fallback Chain**:
An ordered list of LLM adapters (remote API → local Ollama → extractive grounded fallback) guarded by a circuit breaker.
_Avoid_: Retry list
