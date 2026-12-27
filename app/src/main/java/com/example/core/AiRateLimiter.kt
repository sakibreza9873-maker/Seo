package com.example.core

import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight per-user sliding-window AI rate limiter to protect API quotas against rapid taps/spam.
 * Default cap is 5 AI requests per 60 seconds, dynamically configurable via Admin Studio Controls.
 */
object AiRateLimiter {
    private const val WINDOW_MS = 60_000L
    private val userTimestamps = ConcurrentHashMap<String, ArrayDeque<Long>>()

    data class LimitCheckResult(
        val allowed: Boolean,
        val retryAfterSeconds: Int = 0
    )

    @Synchronized
    fun checkAndAcquire(
        userId: String,
        maxPerMinute: Int = 5,
        nowMillis: Long = System.currentTimeMillis()
    ): LimitCheckResult {
        val safeMax = maxPerMinute.coerceIn(1, 60)
        val key = userId.trim().ifBlank { "anonymous" }
        val deque = userTimestamps.getOrPut(key) { ArrayDeque() }
        val cutoff = nowMillis - WINDOW_MS
        while (deque.isNotEmpty() && deque.first() <= cutoff) {
            deque.removeFirst()
        }
        if (deque.size >= safeMax) {
            val oldest = deque.first()
            val remainingMs = (oldest + WINDOW_MS - nowMillis).coerceAtLeast(1000L)
            val waitSeconds = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return LimitCheckResult(allowed = false, retryAfterSeconds = waitSeconds)
        }
        deque.addLast(nowMillis)
        return LimitCheckResult(allowed = true, retryAfterSeconds = 0)
    }

    @Synchronized
    fun clearForTesting(userId: String? = null) {
        if (userId == null) userTimestamps.clear() else userTimestamps.remove(userId)
    }
}
