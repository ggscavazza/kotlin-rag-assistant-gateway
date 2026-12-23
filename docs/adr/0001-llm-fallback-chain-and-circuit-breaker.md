# Provider Fallback Chain with Circuit Breaker and Grounded Extractive Fallback

**Status**: accepted

We decided to isolate LLM execution behind a `LlmProvider` interface with an ordered fallback chain guarded by a per-provider circuit breaker: remote LLM API (when configured via env var) → local Ollama → grounded extractive fallback built directly from retrieved chunks. This prevents cascading timeouts during upstream outages and ensures deterministic local/CI demos with zero hardcoded secrets.
