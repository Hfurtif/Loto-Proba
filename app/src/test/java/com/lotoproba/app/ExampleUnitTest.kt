package com.lotoproba.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.lotoproba.app.data.db.LotoDatabase
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.data.network.SampleDataGenerator
import com.lotoproba.app.data.network.WebScraper
import com.lotoproba.app.data.repository.LotoRepository
import com.lotoproba.app.data.sync.SyncPreferences
import com.lotoproba.app.stats.LotoStatsCalculator
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LotoProbaUnitTest {

    @Test
    fun draw_validation_strictRules() {
        val validDraw = LotoDraw(
            sourceId = "test",
            dateString = "2026-11-08",
            n1 = 0, n2 = 14, n3 = 45, n4 = 72, n5 = 90
        )
        assertTrue(validDraw.isValid())

        val duplicateDraw = LotoDraw(
            sourceId = "test",
            dateString = "2026-11-08",
            n1 = 12, n2 = 12, n3 = 45, n4 = 72, n5 = 90
        )
        assertFalse(duplicateDraw.isValid())

        val outOfBoundsDraw = LotoDraw(
            sourceId = "test",
            dateString = "2026-11-08",
            n1 = 5, n2 = 14, n3 = 45, n4 = 72, n5 = 91
        )
        assertFalse(outOfBoundsDraw.isValid())
    }

    @Test
    fun default_sources_include_embedded_csv_and_loto_bonheur_web_active_by_default() {
        assertEquals(2, SampleDataGenerator.DEFAULT_SOURCES.size)

        val localSource = SampleDataGenerator.DEFAULT_SOURCES[0]
        assertEquals(SampleDataGenerator.LOCAL_CSV_ASSET_URI, localSource.url)
        assertFalse(localSource.url.contains("votresite.com", ignoreCase = true))
        assertEquals("CSV", localSource.parserPreset)

        val webSource = SampleDataGenerator.DEFAULT_SOURCES[1]
        assertEquals("Loto Bonheur – Niger (web)", webSource.name)
        assertEquals("https://sites.google.com/view/lotobonheur/historique-niger", webSource.url)
        assertEquals("AUTO", webSource.parserPreset)
        assertTrue(webSource.isActive)
        assertEquals(webSource.id, SyncPreferences.DEFAULT_SOURCE_ID)
    }

    @Test
    fun repository_initializeIfEmpty_never_modifies_existing_source_url() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = LotoDatabase.getDatabase(app)
        val dao = db.lotoDao()
        dao.getAllSourcesOnce().forEach { dao.deleteSource(it) }

        val customLotobonheurUrl = "https://sites.google.com/view/lotobonheur/historique-niger"
        val customUserUrl = "https://exemple-utilisateur.org/mes-tirages.csv"

        dao.insertSource(
            LotoSource(
                id = SampleDataGenerator.DEFAULT_LOCAL_SOURCE_ID,
                name = "Source personnalisée 1",
                country = "Niger",
                url = customLotobonheurUrl,
                parserPreset = "AUTO"
            )
        )
        dao.insertSource(
            LotoSource(
                id = SampleDataGenerator.DEFAULT_WEB_SOURCE_ID,
                name = "Source personnalisée 2",
                country = "Niger",
                url = customUserUrl,
                parserPreset = "CSV"
            )
        )

        val repository = LotoRepository(dao, appContext = app)
        repository.initializeIfEmpty(app)

        val reloadedLocal = dao.getSourceById(SampleDataGenerator.DEFAULT_LOCAL_SOURCE_ID)
        val reloadedWeb = dao.getSourceById(SampleDataGenerator.DEFAULT_WEB_SOURCE_ID)
        assertNotNull(reloadedLocal)
        assertNotNull(reloadedWeb)
        assertEquals(customLotobonheurUrl, reloadedLocal?.url)
        assertEquals(customUserUrl, reloadedWeb?.url)
    }

    @Test
    fun scraper_fetchAndParseUrl_uses_webview_fallback_on_js_page() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val jsShellHtml = "<html><body><div id=\"root\"></div><script>AF_initDataCallback({});</script></body></html>"
        val renderedText = """
              ii Samedi 28 novembre 2026 ii
              j RESULTAT LOTO NIGER // 71 - 80 - 40 - 14 - 43 // . - . - . - . - . //
              ii Vendredi 27 novembre 2026 ii
              j RESULTAT LOTO NIGER // 05 - 15 - 25 - 35 - 45 // . - . - . - . - . //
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

        var webViewInvoked = false
        val scraper = WebScraper(
            client = client,
            retryDelayMs = 0L,
            webViewTextFetcher = { _, _ ->
                webViewInvoked = true
                Result.success(renderedText)
            }
        )

        val result = scraper.fetchAndParseUrl(
            url = "https://sites.google.com/view/lotobonheur/historique-niger",
            sourceId = SampleDataGenerator.DEFAULT_WEB_SOURCE_ID,
            parserPreset = "AUTO",
            context = app
        )

        assertTrue(webViewInvoked)
        assertTrue(result.isSuccess)
        val report = result.getOrThrow()
        assertEquals(2, report.validCount)
        assertEquals("2026-11-28", report.parsedDraws[0].dateString)
        assertEquals(listOf(14, 40, 43, 71, 80), report.parsedDraws[0].getNumbersList())
    }

    @Test
    fun chiSquare_uniformityTest_calculated() {
        val testDraws = (1..100).map { i ->
            LotoDraw(
                sourceId = "test",
                dateString = "2026-01-${(i % 28 + 1).toString().padStart(2, '0')}",
                n1 = (i * 3) % 91,
                n2 = (i * 7 + 1) % 91,
                n3 = (i * 11 + 2) % 91,
                n4 = (i * 13 + 3) % 91,
                n5 = (i * 17 + 4) % 91
            )
        }

        val result = LotoStatsCalculator.calculateChiSquareTest(testDraws)
        assertEquals(90, result.degreesOfFreedom)
        assertTrue(result.chiSquareValue >= 0.0)
        assertTrue(result.plainFrenchExplanation.isNotBlank())
    }

    @Test
    fun combinations_generatesExactly5Combinations() {
        val sampleDraws = (1..50).map { i ->
            val set = mutableSetOf<Int>()
            var step = i
            while (set.size < 5) {
                set.add(step % 91)
                step += 7
            }
            val list = set.toList()
            LotoDraw(
                sourceId = "test",
                dateString = "2026-01-${(i % 28 + 1).toString().padStart(2, '0')}",
                n1 = list[0], n2 = list[1], n3 = list[2], n4 = list[3], n5 = list[4]
            )
        }

        val stats = LotoStatsCalculator.calculateNumberStats(sampleDraws)
        val combos = LotoStatsCalculator.generate5ProposedCombinations(stats, 40f, 30f, 30f)

        assertEquals(5, combos.size)
        combos.forEach { combo ->
            assertEquals(5, combo.numbers.size)
            assertEquals(5, combo.numbers.toSet().size)
            assertTrue(combo.numbers.all { it in 0..90 })
            assertTrue(combo.trueProbabilityText.contains("46 504 458"))
        }
    }

    @Test
    fun scraper_parser_validatesLinesAndDeduplicatesSameDate() {
        val scraper = WebScraper()
        val text = """
            2026-11-05 : 10, 20, 30, 40, 50
            2026-11-05 : 11, 21, 31, 41, 51
            2026-11-04 : 05, 05, 15, 25, 35
            2026-11-03 : 01, 02, 03, 04, 99
        """.trimIndent()

        val report = scraper.parseDraws(text, "test")
        assertEquals(1, report.validCount)
        assertEquals(1, report.duplicateCount)
        assertEquals(2, report.invalidCount)
    }

    @Test
    fun scraper_parser_googleSitesNigerFormat() {
        val scraper = WebScraper()
        val text = """
            <p>Samedi 07 novembre 2026</p>
            <p>RESULTAT LOTO NIGER // 53 - 59 - 17 - 29 - 51 // . - . - .</p>
            <p>Vendredi 06 novembre 2026</p>
            <p>RESULTAT LOTO NIGER // 03 - 14 - 35 - 20 - 55 // . - . - .</p>
            <p>Jeudi 05 novembre 2026</p>
            <p>RESULTAT LOTO NIGER // 41 - 65 - 47 - 99 - 90 // . - . - .</p>
        """.trimIndent()

        val report = scraper.parseDraws(text, "niger_loto")
        assertEquals(2, report.validCount)
        assertEquals(1, report.invalidCount)
        assertEquals("2026-11-07", report.parsedDraws[0].dateString)
        assertEquals(listOf(17, 29, 51, 53, 59), report.parsedDraws[0].getNumbersList())
    }

    @Test
    fun repository_importPreventsDuplicateDateInRoom() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dao = LotoDatabase.getDatabase(app).lotoDao()
        val sourceId = "dedup_test_source"
        dao.deleteAllDrawsForSource(sourceId)

        val repo = LotoRepository(dao, appContext = app)
        val firstImport = repo.importManualContent(
            "2026-11-10, 1, 2, 3, 4, 5\n2026-11-11, 6, 7, 8, 9, 10",
            sourceId
        )
        assertEquals(2, firstImport.validCount)
        assertEquals(0, firstImport.duplicateCount)

        // Deuxième import avec la même date 2026-11-10 -> ignoré comme doublon
        val secondImport = repo.importManualContent(
            "2026-11-10, 11, 12, 13, 14, 15\n2026-11-12, 16, 17, 18, 19, 20",
            sourceId
        )
        assertEquals(2, secondImport.validCount)
        assertEquals(1, secondImport.duplicateCount)

        val stored = dao.getDrawsBySource(sourceId)
        assertEquals(3, stored.size)
        assertEquals(listOf(1, 2, 3, 4, 5), stored.first { it.dateString == "2026-11-10" }.getNumbersList())
    }
}
