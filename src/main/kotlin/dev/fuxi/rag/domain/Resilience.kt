package dev.fuxi.rag.domain

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class FixedWindowRateLimiter(
    private val limitPerMinute: Int,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private data class Bucket(
        val windowStartMs: Long,
        val count: Int,
    )

    private val buckets = ConcurrentHashMap<String, Bucket>()

    fun allow(apiKey: String): Boolean {
        val now = nowMs()
        val updated =
            buckets.compute(apiKey) { _, current ->
                if (current == null || now - current.windowStartMs >= WINDOW_MS) {
                    Bucket(now, 1)
                } else {
                    current.copy(count = current.count + 1)
                }
            }
        return updated != null && updated.count <= limitPerMinute
    }

    private companion object {
        const val WINDOW_MS = 60_000L
    }
}

class CircuitBreaker(
    private val failureThreshold: Int = 3,
    private val openDurationMs: Long = 30_000L,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private val failures = AtomicInteger(0)
    private val openUntilMs = AtomicLong(0L)

    fun allowRequest(): Boolean {
        val openUntil = openUntilMs.get()
        return openUntil == 0L || nowMs() >= openUntil
    }

    fun recordSuccess() {
        failures.set(0)
        openUntilMs.set(0L)
    }

    fun recordFailure() {
        if (failures.incrementAndGet() >= failureThreshold) {
            openUntilMs.set(nowMs() + openDurationMs)
        }
    }

    fun isOpen(): Boolean = !allowRequest()
}
