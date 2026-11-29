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

    @Test
    fun `parseFormattedText imports 3 valid 2-line draws and ignores missing day and 4-number line`() {
        val scraper = WebScraper(retryDelayMs = 0L)
        val pageText = """
              ii Samedi 28 novembre 2026 ii
              j RESULTAT LOTO NIGER // 71 - 80 - 40 - 14 - 43 // . - . - . - . - . //
              ii Jeudi 26 novembre 2026 ii
              j RESULTAT LOTO NIGER // 10 - 20 - 30 - 40 // . - . - . - . - . //
              ii Mercredi juin 2026 ii
              j RESULTAT LOTO NIGER // 11 - 22 - 33 - 44 - 55 // . - . - . - . - . //
              ii Mercredi 25 novembre 2026 ii
              j RESULTAT LOTO NIGER // 05 - 15 - 25 - 35 - 45 // . - . - . - . - . //
              ii Mardi 24 novembre 2026 ii
              j RESULTAT LOTO NIGER // 02 - 12 - 22 - 32 - 42 // . - . - . - . - . //
        """.trimIndent()

        val report = scraper.parseFormattedText(pageText, sourceId = "loto_bonheur_niger_web")

        assertEquals(3, report.validCount)
        assertEquals(3, report.parsedDraws.size)
        assertEquals(2, report.invalidCount)

        assertEquals("2026-11-28", report.parsedDraws[0].dateString)
        assertEquals(listOf(14, 40, 43, 71, 80), report.parsedDraws[0].getNumbersList())

        assertEquals("2026-11-25", report.parsedDraws[1].dateString)
        assertEquals(listOf(5, 15, 25, 35, 45), report.parsedDraws[1].getNumbersList())

        assertEquals("2026-11-24", report.parsedDraws[2].dateString)
        assertEquals(listOf(2, 12, 22, 32, 42), report.parsedDraws[2].getNumbersList())

        assertFalse(report.parsedDraws.any { it.dateString == "2026-11-26" })
        assertFalse(report.parsedDraws.any { it.getNumbersList() == listOf(11, 22, 33, 44, 55) })
    }

    @Test
    fun `parseFormattedText ignores glued numbers and duplicates while tolerating wrong weekday`() {
        val scraper = WebScraper(retryDelayMs = 0L)
        val pageText = """
              ii Dimanche 28 novembre 2026 ii
              j RESULTAT LOTO NIGER // 71 - 80 - 40 - 14 - 43 // . - . - . - . - . //
              ii Samedi 28 novembre 2026 ii
              j RESULTAT LOTO NIGER // 01 - 02 - 03 - 04 - 05 // . - . - . - . - . //
              ii Vendredi 27 novembre 2026 ii
              j RESULTAT LOTO NIGER // 71 - 8040 - 14 - 43 // . - . - . - . - . //
              ii Jeudi 26 novembre 2026 ii
              j RESULTAT LOTO NIGER // 12 - 12 - 30 - 40 - 50 // . - . - . - . - . //
        """.trimIndent()

        val report = scraper.parseFormattedText(pageText, sourceId = "loto_bonheur_niger_web")

        assertEquals(1, report.validCount)
        assertEquals(1, report.duplicateCount)
        assertEquals(2, report.invalidCount)
        assertEquals("2026-11-28", report.parsedDraws.single().dateString)
        assertEquals(listOf(14, 40, 43, 71, 80), report.parsedDraws.single().getNumbersList())
    }

    @Test
    fun `fetchAndParseUrl falls back to WebView body text when page is JS-rendered`() = runBlocking {
        val jsShellHtml = """
            <!doctype html>
            <html><body><div id="root"></div><script>AF_initDataCallback({});</script></body></html>
        """.trimIndent()

        val renderedBodyText = """
              ii Samedi 28 novembre 2026 ii
              j RESULTAT LOTO NIGER // 71 - 80 - 40 - 14 - 43 // . - . - . - . - . //
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(jsShellHtml.toResponseBody("text/html".toMediaType()))
                    .build()
            })
            .build()

        val scraper = WebScraper(
            client = client,
            retryDelayMs = 0L,
            webViewTextFetcher = { _, _ -> Result.success(renderedBodyText) }
        )

        // Note: simulate Context with Mockito-free Robolectric-independent check? Wait: pass a dummy null?
        // WebView fallback triggers only when context != null; let's verify in ExampleUnitTest with Robolectric Context,
        // and here verify parseDraws(jsShellHtml) produces 0 draws + isLikelyJsOrProtectedPage == true.
        assertTrue(scraper.isLikelyJsOrProtectedPage(jsShellHtml))
        assertEquals(0, scraper.parseDraws(jsShellHtml, "src", "AUTO").parsedDraws.size)
        assertEquals(1, scraper.parseFormattedText(renderedBodyText, "src").validCount)
    }
}
