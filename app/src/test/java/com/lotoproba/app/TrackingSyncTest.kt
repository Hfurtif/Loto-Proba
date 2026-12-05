package com.lotoproba.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lotoproba.app.data.db.LotoDao
import com.lotoproba.app.data.db.LotoDatabase
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.data.model.ProposedCombination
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrackingSyncTest {

    private lateinit var context: Context
    private lateinit var database: LotoDatabase
    private lateinit var dao: LotoDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("lotoproba_sync_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        database = Room.inMemoryDatabaseBuilder(context, LotoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.lotoDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun createScraperReturningCsv(csvBodyProvider: () -> String): WebScraper {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(csvBodyProvider().toResponseBody("text/csv".toMediaType()))
                    .build()
            })
            .build()
        return WebScraper(client = client, retryDelayMs = 0L)
    }

    @Test
    fun `cleanFakePropositionsOnce deletes only fake rows and runs strictly once`() = runBlocking {
        val repository = LotoRepository(lotoDao = dao, appContext = context)
        val fakeSummary = "Réc:40% | Glob:30% | Ret:30%"
        val fakeRows = (1..5).map { rank ->
            ProposedCombination(
                sourceId = "niger_loto",
                targetDateString = "2026-11-0$rank",
                rank = rank,
                numbersCsv = "1,2,3,4,5",
                scorePercent = 65.0 + rank * 2.5,
                weightsSummary = fakeSummary,
                evaluated = true,
                matchedCount = 1,
                matchedNumbersCsv = "3"
            )
        }
        val realRow = ProposedCombination(
            sourceId = "niger_loto",
            targetDateString = "2026-11-10",
            rank = 1,
            numbersCsv = "10,20,30,40,50",
            scorePercent = 71.2,
            weightsSummary = fakeSummary,
            evaluated = true,
            matchedCount = 2,
            matchedNumbersCsv = "10,20"
        )
        val retroRow = ProposedCombination(
            sourceId = "niger_loto",
            targetDateString = "2026-11-11",
            rank = 1,
            numbersCsv = "5,15,25,35,45",
            scorePercent = 70.0,
            weightsSummary = "rétro-test • $fakeSummary",
            evaluated = true,
            matchedCount = 1,
            matchedNumbersCsv = "15"
        )

        dao.insertCombinations(fakeRows + listOf(realRow, retroRow))

        val deletedFirstRun = repository.cleanFakePropositionsOnce(context)
        assertEquals(5, deletedFirstRun)
        assertTrue(SyncPreferences(context).hasCleanedFakePropositions())

        val remaining = dao.getAllCombinationsOnce("niger_loto")
        assertEquals(2, remaining.size)
        assertTrue(remaining.any { it.targetDateString == "2026-11-10" && !it.isRetroTest() })
        assertTrue(remaining.any { it.targetDateString == "2026-11-11" && it.isRetroTest() })

        // Vérifier que le nettoyage ne s'exécute qu'une seule fois grâce au drapeau SharedPreferences
        dao.insertCombinations(listOf(fakeRows.first()))
        val deletedSecondRun = repository.cleanFakePropositionsOnce(context)
        assertEquals(0, deletedSecondRun)
        assertEquals(3, dao.getAllCombinationsOnce("niger_loto").size)
    }

    @Test
    fun `initializeIfEmpty and resetWithSampleData never insert fake propositions`() = runBlocking {
        val repository = LotoRepository(lotoDao = dao, appContext = context)
        repository.initializeIfEmpty(context)

        assertTrue(dao.getDrawsBySource(SampleDataGenerator.DEFAULT_LOCAL_SOURCE_ID).isNotEmpty())
        assertTrue(dao.getAllCombinationsOnce(SampleDataGenerator.DEFAULT_LOCAL_SOURCE_ID).isEmpty())
        assertTrue(dao.getAllCombinationsOnce(SampleDataGenerator.DEFAULT_WEB_SOURCE_ID).isEmpty())

        repository.resetWithSampleData(SampleDataGenerator.DEFAULT_WEB_SOURCE_ID, context)
        assertTrue(dao.getAllCombinationsOnce(SampleDataGenerator.DEFAULT_WEB_SOURCE_ID).isEmpty())
    }

    @Test
    fun `auto generation creates unique complete package for latest draw plus 1 day and avoids duplicates across 2 syncs`() = runBlocking {
        val source = LotoSource(
            id = "src_test_web",
            name = "Source Test",
            country = "Niger",
            url = "https://example.org/draws.csv",
            parserPreset = "CSV"
        )
        dao.insertSource(source)

        val syncPrefs = SyncPreferences(context)
        syncPrefs.setWeights(50f, 25f, 25f)

        val csvPayload = """
            2026-11-26, 01, 11, 21, 31, 41
            2026-11-27, 02, 12, 22, 32, 42
            2026-11-28, 03, 13, 23, 33, 43
        """.trimIndent()
        val repository = LotoRepository(
            lotoDao = dao,
            scraper = createScraperReturningCsv { csvPayload },
            appContext = context
        )

        val firstSync = repository.refreshFromWebUrl(source, context)
        assertTrue(firstSync.isSuccess)

        val afterFirst = dao.getAllCombinationsOnce(source.id)
        // 5 pondérées + 1 NAP1 + 3 NAP2 + 2 NAP3 + 1 PERM5 = 12 éléments
        assertEquals(12, afterFirst.size)
        assertTrue(afterFirst.all { it.targetDateString == "2026-11-29" })
        assertTrue(afterFirst.all { !it.evaluated })
        assertEquals(
            "Réc:50% | Glob:25% | Ret:25%",
            afterFirst.first { it.rank == 1 }.weightsSummary
        )
        assertTrue(afterFirst.any { it.rank == 6 && it.weightsSummary == "NAP 1 (Repère)" })
        assertTrue(afterFirst.any { it.rank == 12 && it.weightsSummary == "PERM 5" })

        // Une 2e synchronisation consécutive avec les mêmes données ne doit créer aucun doublon
        val secondSync = repository.refreshFromWebUrl(source, context)
        assertTrue(secondSync.isSuccess)
        val afterSecond = dao.getAllCombinationsOnce(source.id)
        assertEquals(12, afterSecond.size)
    }

    @Test
    fun `bulk draw arrival evaluates pending combinations first then generates next target date`() = runBlocking {
        val source = LotoSource(
            id = "src_bulk",
            name = "Source Bulk",
            country = "Niger",
            url = "https://example.org/bulk.csv",
            parserPreset = "CSV"
        )
        dao.insertSource(source)
        dao.insertDraw(
            LotoDraw(
                sourceId = source.id,
                dateString = "2026-11-25",
                n1 = 10, n2 = 20, n3 = 30, n4 = 40, n5 = 50
            )
        )
        // Proposition en attente pour le 2026-11-26
        dao.insertCombinations(
            listOf(
                ProposedCombination(
                    sourceId = source.id,
                    targetDateString = "2026-11-26",
                    rank = 1,
                    numbersCsv = "5,15,25,35,45",
                    scorePercent = 70.0,
                    weightsSummary = "Réc:40% | Glob:30% | Ret:30%",
                    evaluated = false
                )
            )
        )

        // Arrivée en bloc de 3 nouveaux tirages (26, 27, 28 novembre)
        val bulkCsv = """
            2026-11-26, 05, 15, 60, 70, 80
            2026-11-27, 01, 11, 21, 31, 41
            2026-11-28, 02, 12, 22, 32, 42
        """.trimIndent()
        val repository = LotoRepository(
            lotoDao = dao,
            scraper = createScraperReturningCsv { bulkCsv },
            appContext = context
        )

        val result = repository.refreshFromWebUrl(source, context)
        assertTrue(result.isSuccess)

        val allCombos = dao.getAllCombinationsOnce(source.id)
        val evaluatedNov26 = allCombos.filter { it.targetDateString == "2026-11-26" }
        assertEquals(1, evaluatedNov26.size)
        assertTrue(evaluatedNov26.single().evaluated)
        assertEquals(2, evaluatedNov26.single().matchedCount)
        assertEquals("5,15", evaluatedNov26.single().matchedNumbersCsv)

        val pendingNov29 = allCombos.filter { it.targetDateString == "2026-11-29" }
        assertEquals(12, pendingNov29.size)
        assertTrue(pendingNov29.all { !it.evaluated })
        assertFalse(allCombos.any { it.targetDateString == "2026-11-27" || it.targetDateString == "2026-11-28" })
    }

    @Test
    fun `retro test uses strictly prior draws and tracking summary excludes retro tests`() = runBlocking {
        val sourceId = "src_retro"
        val startDate = LocalDate.of(2026, 10, 1)
        val draws = (0 until 35).map { offset ->
            val d = startDate.plusDays(offset.toLong()).toString()
            val base = (offset % 10) * 5 + 1
            LotoDraw(
                sourceId = sourceId,
                dateString = d,
                n1 = base,
                n2 = base + 1,
                n3 = base + 2,
                n4 = base + 3,
                n5 = base + 4
            )
        }
        dao.insertDraws(draws)

        val repository = LotoRepository(lotoDao = dao, appContext = context)
        val retroCount = repository.recalculateRetroTest30Days(
            sourceId = sourceId,
            weightRecent = 40f,
            weightGlobal = 30f,
            weightGap = 30f,
            daysCount = 30
        )
        assertEquals(30 * 5, retroCount)

        val stored = dao.getAllCombinationsOnce(sourceId)
        assertEquals(150, stored.size)
        assertTrue(stored.all { it.isRetroTest() && it.evaluated })

        // Vérifier que le jour cible utilise exclusivement les tirages strictement antérieurs
        val targetDate = startDate.plusDays(34).toString()
        val storedRank1 = stored.first { it.targetDateString == targetDate && it.rank == 1 }
        val expectedPriorOnly = LotoStatsCalculator.generate5ProposedCombinations(
            stats = LotoStatsCalculator.calculateNumberStats(draws.filter { it.dateString < targetDate }),
            weightRecent = 40f,
            weightGlobal = 30f,
            weightGap = 30f
        ).first { it.rank == 1 }
        assertEquals(expectedPriorOnly.numbers, storedRank1.getNumbersList())

        // Le bilan cumulé ne doit compter aucune ligne de rétro-test
        val retroOnlySummary = LotoStatsCalculator.evaluateTrackingBalance(stored)
        assertEquals(0, retroOnlySummary.totalTestedCombinations)

        // S'il y a 1 comparaison réelle évaluée, le bilan ne compte que cette 1 ligne réelle
        val realEval = ProposedCombination(
            sourceId = sourceId,
            targetDateString = "2026-11-05",
            rank = 1,
            numbersCsv = "1,2,3,4,5",
            scorePercent = 68.0,
            weightsSummary = "Réc:40% | Glob:30% | Ret:30%",
            evaluated = true,
            matchedCount = 2,
            matchedNumbersCsv = "1,2"
        )
        val mixedSummary = LotoStatsCalculator.evaluateTrackingBalance(stored + realEval)
        assertEquals(1, mixedSummary.totalTestedCombinations)
        assertEquals(2, mixedSummary.totalMatches)
    }
}
