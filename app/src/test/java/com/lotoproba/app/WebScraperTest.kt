package com.lotoproba.app

import com.lotoproba.app.data.network.WebScraper
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class WebScraperTest {

    @Test
    fun `parseDraws strips numeric and french dates before extracting 5 numbers`() {
        val scraper = WebScraper(retryDelayMs = 0L)
        val input = """
            2026-11-07 : 12, 45, 68, 89, 05
            06/11/2026 ; 04 ; 18 ; 27 ; 56 ; 90
            Samedi 05 novembre 2026 : 01, 22, 33, 44, 55
        """.trimIndent()

        val report = scraper.parseDraws(input, sourceId = "test_src", parserPreset = "AUTO")

        assertEquals(3, report.validCount)
        assertEquals(0, report.invalidCount)
        assertEquals(0, report.duplicateCount)

        val d1 = report.parsedDraws[0]
        assertEquals("2026-11-07", d1.dateString)
        assertEquals(listOf(5, 12, 45, 68, 89), d1.getNumbersList())

        val d2 = report.parsedDraws[1]
        assertEquals("2026-11-06", d2.dateString)
        assertEquals(listOf(4, 18, 27, 56, 90), d2.getNumbersList())

        val d3 = report.parsedDraws[2]
        assertEquals("2026-11-05", d3.dateString)
        assertEquals(listOf(1, 22, 33, 44, 55), d3.getNumbersList())
    }

    @Test
    fun `parseHtmlTable extracts draws cleanly from table rows`() {
        val scraper = WebScraper(retryDelayMs = 0L)
        val html = """
            <html>
              <body>
                <table>
                  <tr><th>Date</th><th>N1</th><th>N2</th><th>N3</th><th>N4</th><th>N5</th></tr>
                  <tr><td>2026-11-07</td><td>12</td><td>45</td><td>68</td><td>89</td><td>05</td></tr>
                  <tr><td>2026-11-06</td><td>00</td><td>10</td><td>20</td><td>30</td><td>90</td></tr>
                </table>
              </body>
            </html>
        """.trimIndent()

        val report = scraper.parseDraws(html, sourceId = "html_src", parserPreset = "HTML_TABLE")
        assertEquals(2, report.validCount)
        assertEquals("2026-11-07", report.parsedDraws[0].dateString)
        assertEquals(listOf(5, 12, 45, 68, 89), report.parsedDraws[0].getNumbersList())
        assertEquals(listOf(0, 10, 20, 30, 90), report.parsedDraws[1].getNumbersList())
    }

    @Test
    fun `testSource retries transient errors and returns max 5 preview draws`() = runBlocking {
        val attempts = AtomicInteger(0)
        val mockBody = (1..7).joinToString("\n") { day ->
            "2026-11-${day.toString().padStart(2, '0')}, $day, ${day + 10}, ${day + 20}, ${day + 30}, ${day + 40}"
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val count = attempts.incrementAndGet()
                val req = chain.request()
                assertTrue(req.header("User-Agent")?.isNotBlank() == true)
                if (count < 3) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service Unavailable")
                        .body("".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(mockBody.toResponseBody("text/csv".toMediaType()))
                        .build()
                }
            })
            .build()

        val scraper = WebScraper(client = client, retryDelayMs = 0L)
        val result = scraper.testSource("https://example.org/tirages.csv", parserPreset = "CSV")

        assertEquals(3, attempts.get())
        assertTrue(result.isSuccess)
        assertEquals(7, result.validCount)
        assertEquals(5, result.previewDraws.size)
    }

    @Test
    fun `testSource detects javascript SPA shell and returns clear guidance`() = runBlocking {
        val spaHtml = """
            <!doctype html>
            <html><body><div id="root"></div><noscript>Please enable JavaScript to continue.</noscript></body></html>
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(spaHtml.toResponseBody("text/html".toMediaType()))
                    .build()
            })
            .build()

        val scraper = WebScraper(client = client, retryDelayMs = 0L)
        val result = scraper.testSource("https://example.org/spa", parserPreset = "AUTO")

        assertFalse(result.isSuccess)
        assertTrue(result.message.contains("JavaScript", ignoreCase = true))
    }
}
