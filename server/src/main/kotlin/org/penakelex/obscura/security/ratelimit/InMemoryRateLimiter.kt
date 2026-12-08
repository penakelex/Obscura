package org.penakelex.obscura.security.ratelimit

import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

class InMemoryRateLimiter(
    private val config: RateLimitConfig,
) {
    private val logger = LoggerFactory.getLogger(InMemoryRateLimiter::class.java)

    private val buckets = ConcurrentHashMap<String, MutableList<Instant>>()

    fun tryAcquire(key: String): RateLimitResult {
        val now = Clock.System.now()
        val windowStart = now - config.window

        val bucket = recordRequest(key, now, windowStart)
        val remaining = (config.maxRequests - bucket.size).coerceAtLeast(0)

        if (remaining == 0) {
            logger.debug(
                "Rate limit exceeded for key='{}' ({} requests in {})",
                key,
                bucket.size,
                config.window,
            )
        }

        return RateLimitResult(
            allowed = remaining > 0,
            remaining = remaining,
            retryAfter = retryAfterIfLimited(bucket, remaining, now),
            limit = config.maxRequests,
        )
    }

    private fun recordRequest(
        key: String,
        now: Instant,
        windowStart: Instant,
    ): List<Instant> =
        buckets.compute(key) { _, existing ->
            val list = existing ?: mutableListOf()
            list.removeAll { it < windowStart }
            list.add(now)
            list
        }!!

    private fun retryAfterIfLimited(
        bucket: List<Instant>,
        remaining: Int,
        now: Instant,
    ): Duration? {
        if (remaining > 0) {
            return null
        }

        val oldest = bucket.first()
        return (oldest + config.window) - now
    }
}
