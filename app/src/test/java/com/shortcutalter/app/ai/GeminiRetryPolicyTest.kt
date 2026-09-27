package com.shortcutalter.app.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GeminiRetryPolicyTest {
    private val perMinute429 = """
        {"error": {"code": 429, "status": "RESOURCE_EXHAUSTED", "details": [
          {"@type": "type.googleapis.com/google.rpc.QuotaFailure",
           "violations": [{"quotaId": "GenerateRequestsPerMinutePerProjectPerModel-FreeTier"}]},
          {"@type": "type.googleapis.com/google.rpc.RetryInfo", "retryDelay": "34s"}]}}
    """.trimIndent()

    private val perDay429 = """
        {"error": {"code": 429, "details": [
          {"violations": [{"quotaId": "GenerateRequestsPerDayPerProjectPerModel-FreeTier"}]},
          {"retryDelay": "20s"}]}}
    """.trimIndent()

    @Test
    fun `a per-minute 429 waits as long as Gemini asks`() {
        assertEquals(34_000L, GeminiClient.retryDelayMs(429, perMinute429, null, attempt = 0, waitedMs = 0))
    }

    @Test
    fun `a 429 with no hint backs off`() {
        assertEquals(2_000L, GeminiClient.retryDelayMs(429, "{}", null, attempt = 0, waitedMs = 0))
        assertEquals(8_000L, GeminiClient.retryDelayMs(429, "{}", null, attempt = 2, waitedMs = 6_000))
    }

    @Test
    fun `Retry-After header is honored`() {
        assertEquals(10_000L, GeminiClient.retryDelayMs(503, "", "10", attempt = 0, waitedMs = 0))
    }

    @Test
    fun `a daily quota is not retried`() {
        assertNull(GeminiClient.retryDelayMs(429, perDay429, null, attempt = 0, waitedMs = 0))
    }

    @Test
    fun `retrying stops once the total wait budget is spent`() {
        assertNull(GeminiClient.retryDelayMs(429, perMinute429, null, attempt = 3, waitedMs = 100_000))
    }

    @Test
    fun `a bad key is never retried`() {
        assertNull(GeminiClient.retryDelayMs(400, "", null, attempt = 0, waitedMs = 0))
    }
}
