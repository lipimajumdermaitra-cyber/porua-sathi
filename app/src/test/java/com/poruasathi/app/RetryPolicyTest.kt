package com.poruasathi.app

import com.poruasathi.app.domain.RetryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryPolicyTest {

    @Test
    fun isRetryableStatus_matchesRateLimitAndServerErrors() {
        assertTrue(RetryPolicy.isRetryableStatus(429))
        assertTrue(RetryPolicy.isRetryableStatus(503))
        assertTrue(RetryPolicy.isRetryableStatus(500))
        assertFalse(RetryPolicy.isRetryableStatus(400))
        assertFalse(RetryPolicy.isRetryableStatus(403))
    }

    @Test
    fun computeDelayMs_usesExponentialBackoffAndRespectsRetryAfter() {
        val d1 = RetryPolicy.computeDelayMs(attempt = 1, baseDelayMs = 1000L, jitterRatio = 0.0)
        val d2 = RetryPolicy.computeDelayMs(attempt = 2, baseDelayMs = 1000L, jitterRatio = 0.0)
        val d3 = RetryPolicy.computeDelayMs(attempt = 3, baseDelayMs = 1000L, jitterRatio = 0.0)
        assertEquals(1000L, d1)
        assertEquals(2000L, d2)
        assertEquals(4000L, d3)

        val headerDelay = RetryPolicy.computeDelayMs(attempt = 1, retryAfterHeaderSeconds = 7L, jitterRatio = 0.0)
        assertEquals(7000L, headerDelay)
    }
}
