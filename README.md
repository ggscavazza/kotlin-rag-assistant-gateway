<div align="center">

# `kotlin-rag-assistant-gateway` — Applied AI RAG Gateway + Streaming PWA

**Ktor 3 · `pgvector` · Markdown Chunking · SSE `Flow<String>` Streaming · Rate Limiting · Circuit Breaker · LLM Fallback · Installable PWA**

[![CI](https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)](./.github/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.10%20(Ktor%203.0)-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://ktor.io/)
[![PWA](https://img.shields.io/badge/Frontend-React%20%2B%20Chat%20PWA-61DAFB?style=flat-square&logo=react&logoColor=black)](./web/)
[![English](https://img.shields.io/badge/Docs-English-blue?style=flat-square)](#english)
[![Português](https://img.shields.io/badge/Docs-Português-green?style=flat-square)](#português)

</div>

---

## <a id="english"></a>🇺🇸 English

### Objective
Project 5 (capstone) of the **Kotlin Portfolio Track (Junior → Senior)** — uniting modern Kotlin backend engineering (**Ktor 3**, **Coroutines / `Flow<String>`**) with **Applied AI (RAG)**: Markdown chunking, input sanitization & prompt-length caps, vector similarity search, per-API-key rate limiting (`429`), circuit breaker, provider fallback chain (with grounded extractive fallback for zero-key demos), token/latency telemetry, citations, and an installable **Chat PWA**.

### Quick Start & Testing
```bash
# Start pgvector + Kotlin RAG Gateway + Installable Chat PWA
docker compose up --build
```
- **Chat PWA:** `http://localhost:3002`
- **API:** `http://localhost:8083/api/v1/documents` · `/api/v1/ask` · `/api/v1/stream?q=...`

```bash
# Run ktlint, RAG pipeline tests, and build
./gradlew ktlintCheck test build

# Build PWA frontend
cd web && npm install && npm run typecheck && npm run build
```

---

## <a id="português"></a>🇵🇹/🇧🇷 Português

### Objetivo
Projeto 5 (conclusão) da **Trilha de Portfólio Kotlin (Júnior → Sênior)** — unindo **Ktor 3 + `Flow<String>`** com **IA Aplicada (RAG)**: chunking de Markdown, sanitização e limite de prompt, busca vetorial (`pgvector`), rate limiting por API key (`429`), circuit breaker, fallback entre provedores, telemetria de latência/tokens, citações e um **Chat PWA instalável**.

### Como Subir e Testar
```bash
docker compose up --build
```
- **Chat PWA:** `http://localhost:3002`
- **API:** `http://localhost:8083/api/v1/documents` · `/api/v1/ask` · `/api/v1/stream?q=...`

```bash
./gradlew ktlintCheck test build
cd web && npm install && npm run typecheck && npm run build
```
> No Windows PowerShell, use `.\gradlew.bat` no lugar de `./gradlew`.
