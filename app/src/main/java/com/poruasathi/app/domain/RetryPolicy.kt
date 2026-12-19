package com.poruasathi.app.domain

import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * Exponential backoff calculator for free-tier Gemini API rate limits (HTTP 429 / 503).
 */
object RetryPolicy {

    const val DEFAULT_MAX_ATTEMPTS = 5
    const val DEFAULT_BASE_DELAY_MS = 2_000L
    const val DEFAULT_MAX_DELAY_MS = 32_000L

    fun isRetryableStatus(httpCode: Int): Boolean {
        return httpCode == 429 || httpCode == 503 || httpCode == 500
    }

    fun computeDelayMs(
        attempt: Int,
        baseDelayMs: Long = DEFAULT_BASE_DELAY_MS,
        maxDelayMs: Long = DEFAULT_MAX_DELAY_MS,
        retryAfterHeaderSeconds: Long? = null,
        jitterRatio: Double = Random.nextDouble(0.0, 0.25)
    ): Long {
        if (retryAfterHeaderSeconds != null && retryAfterHeaderSeconds > 0L) {
            return (retryAfterHeaderSeconds * 1000L).coerceAtMost(maxDelayMs)
        }
        val exp = baseDelayMs * 2.0.pow((attempt - 1).coerceAtLeast(0))
        val capped = min(exp.toLong(), maxDelayMs)
        val jitter = (capped * jitterRatio).toLong()
        return capped + jitter
    }
}
