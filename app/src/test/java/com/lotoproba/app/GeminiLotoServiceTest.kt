package com.lotoproba.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.lotoproba.app.data.api.ApiKeyManager
import com.lotoproba.app.data.api.GeminiLotoService
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.stats.LotoStatsCalculator
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiLotoServiceTest {

    private lateinit var context: Context
    private lateinit var apiKeyManager: ApiKeyManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        apiKeyManager = ApiKeyManager(context)
        apiKeyManager.clearCustomApiKey()
    }

    private fun sampleDraws(): List<LotoDraw> = listOf(
        LotoDraw(sourceId = "s1", dateString = "2026-11-07", n1 = 5, n2 = 12, n3 = 45, n4 = 68, n5 = 89),
        LotoDraw(sourceId = "s1", dateString = "2026-11-06", n1 = 4, n2 = 18, n3 = 27, n4 = 56, n5 = 90)
    )

    @Test
    fun `generateDescriptiveSummary sends key strictly in header with 2048 tokens and parses response`() = runBlocking {
        apiKeyManager.setCustomApiKey("test-secret-key-xyz")
        val requestedUrls = mutableListOf<String>()
        var headerKey: String? = null
        var maxOutputTokens = -1

        val mockJson = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      {
                        "text": "{\"bankerN1\":12,\"nap2Pairs\":[[12,45],[5,68]],\"nap3Trios\":[[12,45,68]],\"perm5\":[5,12,45,68,89],\"confidenceScore\":50,\"aiReasoning\":\"Synthèse descriptive uniquement.\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                requestedUrls.add(req.url.toString())
                headerKey = req.header("x-goog-api-key")
                val buffer = Buffer()
                req.body?.writeTo(buffer)
                val reqObj = JSONObject(buffer.readUtf8())
                maxOutputTokens = reqObj.getJSONObject("generationConfig").getInt("maxOutputTokens")

                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(mockJson.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val service = GeminiLotoService(apiKeyManager = apiKeyManager, client = client)
        val draws = sampleDraws()
        val stats = LotoStatsCalculator.calculateNumberStats(draws)
        val pairs = LotoStatsCalculator.calculateTopPairs(draws)

        val outcome = service.generateDescriptiveSummary(draws, stats, pairs, "s1", "Test").getOrThrow()

        assertFalse(outcome.usedLocalFallback)
        assertEquals(12, outcome.record.bankerN1)
        assertEquals("test-secret-key-xyz", headerKey)
        assertEquals(2048, maxOutputTokens)
        assertTrue(requestedUrls.all { !it.contains("key=") && !it.contains("test-secret-key-xyz") })
    }

    @Test
    fun `generateDescriptiveSummary falls back cleanly on MAX_TOKENS truncated json`() = runBlocking {
        apiKeyManager.setCustomApiKey("test-secret-key-xyz")
        val truncatedResponse = """
            {
              "candidates": [
                {
                  "finishReason": "MAX_TOKENS",
                  "content": {
                    "parts": [
                      {
                        "text": "{\"bankerN1\": 12, \"nap2Pairs\": [[12"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(truncatedResponse.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val service = GeminiLotoService(apiKeyManager = apiKeyManager, client = client)
        val draws = sampleDraws()
        val stats = LotoStatsCalculator.calculateNumberStats(draws)
        val pairs = LotoStatsCalculator.calculateTopPairs(draws)

        val outcome = service.generateDescriptiveSummary(draws, stats, pairs, "s1", "Test").getOrThrow()

        assertTrue(outcome.usedLocalFallback)
        assertEquals(5, outcome.record.getPerm5List().size)
        assertTrue(outcome.record.aiReasoning.contains("Synthèse statistique locale"))
    }

    @Test
    fun `generateDescriptiveSummary switches to fallback model if first model fails`() = runBlocking {
        apiKeyManager.setCustomApiKey("test-secret-key-xyz")
        val calledUrls = mutableListOf<String>()
        val okJson = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      {
                        "text": "{\"bankerN1\":45,\"nap2Pairs\":[[45,68]],\"nap3Trios\":[[12,45,68]],\"perm5\":[5,12,45,68,89],\"confidenceScore\":50,\"aiReasoning\":\"Ok sur modèle 2\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                calledUrls.add(url)
                if (url.contains("gemini-2.5-flash")) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Overloaded")
                        .body("{}".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(okJson.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val service = GeminiLotoService(apiKeyManager = apiKeyManager, client = client)
        val draws = sampleDraws()
        val stats = LotoStatsCalculator.calculateNumberStats(draws)
        val pairs = LotoStatsCalculator.calculateTopPairs(draws)

        val outcome = service.generateDescriptiveSummary(draws, stats, pairs, "s1", "Test").getOrThrow()

        assertFalse(outcome.usedLocalFallback)
        assertEquals(45, outcome.record.bankerN1)
        assertEquals(2, calledUrls.size)
        assertTrue(calledUrls[0].contains("gemini-2.5-flash"))
        assertTrue(calledUrls[1].contains("gemini-2.0-flash"))
    }
}
