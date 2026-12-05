package com.lotoproba.app.data.repository

import android.content.Context
import com.lotoproba.app.data.db.LotoDao
import com.lotoproba.app.data.model.AiEvaluationRecord
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.data.model.ProposedCombination
import com.lotoproba.app.data.network.DataImporterExporter
import com.lotoproba.app.data.network.ImportReport
import com.lotoproba.app.data.network.SampleDataGenerator
import com.lotoproba.app.data.network.WebScraper
import com.lotoproba.app.data.sync.SyncPreferences
import com.lotoproba.app.stats.LotoStatsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.IOException

enum class PropositionReplaceMode {
    ALL_REAL,
    WEIGHTED_5,
    NAP_PACKAGE,
    USER_CUSTOM
}

class LotoRepository(
    private val lotoDao: LotoDao,
    private val scraper: WebScraper = WebScraper(),
    private val appContext: Context? = null
) {

    val allSources: Flow<List<LotoSource>> = lotoDao.getAllSourcesFlow()

    fun getDrawsFlow(sourceId: String): Flow<List<LotoDraw>> =
        lotoDao.getDrawsBySourceFlow(sourceId)

    suspend fun getStoredDraws(sourceId: String): List<LotoDraw> = withContext(Dispatchers.IO) {
        lotoDao.getDrawsBySource(sourceId)
    }

    suspend fun getSourceById(sourceId: String): LotoSource? = withContext(Dispatchers.IO) {
        lotoDao.getSourceById(sourceId)
    }

    suspend fun getAllSourcesOnce(): List<LotoSource> = withContext(Dispatchers.IO) {
        lotoDao.getAllSourcesOnce()
    }

    fun getEvaluatedCombinationsFlow(sourceId: String): Flow<List<ProposedCombination>> =
        lotoDao.getEvaluatedCombinationsFlow(sourceId)

    fun getAllCombinationsFlow(sourceId: String): Flow<List<ProposedCombination>> =
        lotoDao.getAllCombinationsFlow(sourceId)

    fun getCombinationsByDateFlow(sourceId: String, date: String): Flow<List<ProposedCombination>> =
        lotoDao.getCombinationsByDateFlow(sourceId, date)

    /**
     * Nettoie une seule fois les anciennes lignes factices générées aléatoirement.
     */
    suspend fun cleanFakePropositionsOnce(context: Context): Int = withContext(Dispatchers.IO) {
        val syncPrefs = SyncPreferences(context)
        if (syncPrefs.hasCleanedFakePropositions()) {
            return@withContext 0
        }
        val deleted = lotoDao.deleteFakeSamplePropositions()
        syncPrefs.setFakePropositionsCleaned(true)
        deleted
    }

    /**
     * Initialise la base au premier lancement avec les sources par défaut
     * (CSV intégré hors ligne + Loto Bonheur – Niger (web)) sans jamais modifier
     * l'URL ni les paramètres d'une source déjà enregistrée.
     */
    suspend fun initializeIfEmpty(context: Context) = withContext(Dispatchers.IO) {
        cleanFakePropositionsOnce(context)

        val syncPrefs = SyncPreferences(context)
        val existingSources = lotoDao.getAllSourcesOnce()

        if (existingSources.isEmpty()) {
            lotoDao.insertSources(SampleDataGenerator.DEFAULT_SOURCES)

            val localSource = SampleDataGenerator.DEFAULT_SOURCES.first {
                it.id == SampleDataGenerator.DEFAULT_LOCAL_SOURCE_ID
            }
            val localDraws = SampleDataGenerator.loadTwoYearsHistory(context, localSource.id)
            lotoDao.insertDraws(localDraws)

            val webSource = SampleDataGenerator.DEFAULT_SOURCES.first {
                it.id == SampleDataGenerator.DEFAULT_WEB_SOURCE_ID
            }
            val webBaselineDraws = SampleDataGenerator.loadTwoYearsHistory(context, webSource.id)
            lotoDao.insertDraws(webBaselineDraws)

            syncPrefs.setDefaultWebSourceSeeded(true)
            return@withContext
        }

        val localSource = SampleDataGenerator.DEFAULT_SOURCES.first {
            it.id == SampleDataGenerator.DEFAULT_LOCAL_SOURCE_ID
        }
        if (lotoDao.getSourceById(localSource.id) == null) {
            lotoDao.insertSource(localSource)
            val localDraws = SampleDataGenerator.loadTwoYearsHistory(context, localSource.id)
            lotoDao.insertDraws(localDraws)
        }

        val webSource = SampleDataGenerator.DEFAULT_SOURCES.first {
            it.id == SampleDataGenerator.DEFAULT_WEB_SOURCE_ID
        }
        if (lotoDao.getSourceById(webSource.id) == null && !syncPrefs.hasSeededDefaultWebSource()) {
            lotoDao.insertSource(webSource)
            val webBaselineDraws = SampleDataGenerator.loadTwoYearsHistory(context, webSource.id)
            lotoDao.insertDraws(webBaselineDraws)
            syncPrefs.setDefaultWebSourceSeeded(true)
        } else if (lotoDao.getSourceById(webSource.id) != null && !syncPrefs.hasSeededDefaultWebSource()) {
            syncPrefs.setDefaultWebSourceSeeded(true)
        }
    }

    /**
     * Recharge soit le CSV embarqué (hors ligne), soit la page web distante (avec tolérance aux erreurs et sans effacer les données locales).
     */
    suspend fun refreshFromWebUrl(
        source: LotoSource,
        context: Context? = appContext
    ): Result<ImportReport> = withContext(Dispatchers.IO) {
        if (source.url.startsWith("asset://")) {
            if (context == null) {
                return@withContext Result.failure(
                    IllegalStateException("Contexte indisponible pour relire le fichier CSV intégré.")
                )
            }
            val localDraws = SampleDataGenerator.loadTwoYearsHistory(context, source.id)
            val ids = lotoDao.insertDraws(localDraws)
            val insertedCount = ids.count { it > 0 }
            val duplicateCount = localDraws.size - insertedCount
            evaluatePendingCombinations(source.id)

            val syncPrefs = SyncPreferences(context)
            autoGenerateNextDrawPackageIfMissing(
                sourceId = source.id,
                weightRecent = syncPrefs.getWeightRecent(),
                weightGlobal = syncPrefs.getWeightGlobal(),
                weightGap = syncPrefs.getWeightGap()
            )

            val report = ImportReport(
                totalProcessed = localDraws.size,
                validCount = localDraws.size,
                duplicateCount = duplicateCount,
                invalidCount = 0,
                invalidLines = emptyList(),
                parsedDraws = localDraws
            )

            val statusMsg = if (insertedCount > 0) {
                "$insertedCount tirage(s) chargé(s) depuis le CSV intégré"
            } else {
                "À jour (${localDraws.size} tirages locaux vérifiés)"
            }

            lotoDao.updateSource(
                source.copy(
                    lastUpdateTimestamp = System.currentTimeMillis(),
                    lastUpdateStatus = statusMsg
                )
            )
            return@withContext Result.success(report)
        }

        val fetchAndParseResult = scraper.fetchAndParseUrl(
            url = source.url,
            sourceId = source.id,
            parserPreset = source.parserPreset,
            context = context
        )
        if (fetchAndParseResult.isFailure) {
            val ex = fetchAndParseResult.exceptionOrNull()
                ?: IOException("Erreur de connexion à la source.")
            lotoDao.updateSource(
                source.copy(
                    lastUpdateTimestamp = System.currentTimeMillis(),
                    lastUpdateStatus = "Échec de la synchronisation : ${ex.message ?: "erreur réseau"}"
                )
            )
            return@withContext Result.failure(ex)
        }

        val report = fetchAndParseResult.getOrNull()!!
        if (report.parsedDraws.isEmpty()) {
            val msg = "Aucun tirage valide (5 numéros 0-90) détecté sur la page. Les données locales ont été conservées."
            lotoDao.updateSource(
                source.copy(
                    lastUpdateTimestamp = System.currentTimeMillis(),
                    lastUpdateStatus = "Échec de la synchronisation : page non reconnue ou aucun tirage détecté (données locales conservées)"
                )
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        // Insertion avec OnConflictStrategy.IGNORE sur (sourceId, dateString) pour éviter tout doublon
        val ids = lotoDao.insertDraws(report.parsedDraws)
        val insertedCount = ids.count { it > 0 }
        evaluatePendingCombinations(source.id)

        val syncPrefs = (context ?: appContext)?.let { SyncPreferences(it) }
        autoGenerateNextDrawPackageIfMissing(
            sourceId = source.id,
            weightRecent = syncPrefs?.getWeightRecent() ?: 40f,
            weightGlobal = syncPrefs?.getWeightGlobal() ?: 30f,
            weightGap = syncPrefs?.getWeightGap() ?: 30f
        )

        val dbDuplicates = report.parsedDraws.size - insertedCount
        val finalReport = report.copy(duplicateCount = report.duplicateCount + dbDuplicates)

        val statusMsg = if (insertedCount > 0) {
            "$insertedCount nouveau(x) tirage(s) importé(s)"
        } else {
            "À jour (${report.parsedDraws.size} tirages vérifiés)"
        }

        lotoDao.updateSource(
            source.copy(
                lastUpdateTimestamp = System.currentTimeMillis(),
                lastUpdateStatus = statusMsg
            )
        )

        Result.success(finalReport)
    }

    /**
     * Teste une source web ou locale avant de l'enregistrer et renvoie les 5 premiers tirages détectés.
     */
    suspend fun testSource(
        url: String,
        parserPreset: String = "AUTO",
        context: Context? = appContext
    ): com.lotoproba.app.data.network.SourceTestResult = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (trimmed.startsWith("asset://")) {
            val ctx = context ?: return@withContext com.lotoproba.app.data.network.SourceTestResult(
                isSuccess = false,
                message = "Contexte indisponible pour tester le CSV embarqué."
            )
            val localDraws = SampleDataGenerator.loadTwoYearsHistory(ctx, "preview_local")
            return@withContext com.lotoproba.app.data.network.SourceTestResult(
                isSuccess = localDraws.isNotEmpty(),
                previewDraws = localDraws.take(5),
                validCount = localDraws.size,
                duplicateCount = 0,
                invalidCount = 0,
                message = "${localDraws.size} tirage(s) local(aux) prêt(s) depuis assets/niger_2years.csv."
            )
        }
        scraper.testSource(trimmed, parserPreset, context = context)
    }

    /**
     * Importation manuelle de texte ou CSV avec dédoublonnage par date.
     */
    suspend fun importManualContent(
        content: String,
        sourceId: String
    ): ImportReport = withContext(Dispatchers.IO) {
        val report = DataImporterExporter.parseCsv(content, sourceId)
        var insertedCount = 0
        if (report.parsedDraws.isNotEmpty()) {
            val ids = lotoDao.insertDraws(report.parsedDraws)
            insertedCount = ids.count { it > 0 }
            evaluatePendingCombinations(sourceId)
        }
        val dbDuplicates = report.parsedDraws.size - insertedCount
        report.copy(duplicateCount = report.duplicateCount + dbDuplicates)
    }

    /**
     * Exporte les tirages de la source en CSV.
     */
    suspend fun exportDrawsToCsv(sourceId: String): String = withContext(Dispatchers.IO) {
        val draws = lotoDao.getDrawsBySource(sourceId)
        DataImporterExporter.exportToCsv(draws)
    }

    /**
     * Compare les combinaisons enregistrées en attente dès qu'un tirage pour cette date existe.
     */
    suspend fun evaluatePendingCombinations(sourceId: String) = withContext(Dispatchers.IO) {
        val pending = lotoDao.getPendingCombinations().filter { it.sourceId == sourceId }
        for (comb in pending) {
            val actualDraw = lotoDao.getDrawByDate(comb.sourceId, comb.targetDateString)
            if (actualDraw != null) {
                val proposedNumbers = comb.getNumbersList()
                val drawnNumbers = actualDraw.getNumbersList()
                val matched = proposedNumbers.intersect(drawnNumbers.toSet()).sorted()

                lotoDao.updateCombination(
                    comb.copy(
                        evaluated = true,
                        matchedCount = matched.size,
                        matchedNumbersCsv = matched.joinToString(",")
                    )
                )
            }
        }
    }

    /**
     * Génère et enregistre le paquet complet (5 combinaisons pondérées + synthèse NAP 1/2/3 et PERM 5)
     * pour le prochain tirage (date du dernier tirage importé + 1 jour) si aucune proposition réelle
     * n'existe déjà pour cette date cible. N'utilise que les tirages antérieurs à la date cible.
     */
    suspend fun autoGenerateNextDrawPackageIfMissing(
        sourceId: String,
        weightRecent: Float = 40f,
        weightGlobal: Float = 30f,
        weightGap: Float = 30f
    ): Int = withContext(Dispatchers.IO) {
        val allDraws = lotoDao.getDrawsBySource(sourceId)
        val latestDate = allDraws.maxOfOrNull { it.dateString } ?: return@withContext 0
        val targetDate = LotoStatsCalculator.nextDayIso(latestDate) ?: return@withContext 0

        if (lotoDao.countRealCombinationsForDate(sourceId, targetDate) > 0) {
            return@withContext 0
        }

        val priorDraws = allDraws.filter { it.dateString < targetDate }
        if (priorDraws.isEmpty()) return@withContext 0

        val stats = LotoStatsCalculator.calculateNumberStats(priorDraws)
        val combos = LotoStatsCalculator.generate5ProposedCombinations(
            stats = stats,
            weightRecent = weightRecent,
            weightGlobal = weightGlobal,
            weightGap = weightGap
        )
        val napPkg = LotoStatsCalculator.calculateDailyNapPackage(priorDraws, targetDate)
        val wSummary =
            "Réc:${weightRecent.toInt()}% | Glob:${weightGlobal.toInt()}% | Ret:${weightGap.toInt()}%"

        val packageEntities = mutableListOf<ProposedCombination>()

        combos.forEach { combo ->
            packageEntities.add(
                ProposedCombination(
                    sourceId = sourceId,
                    targetDateString = targetDate,
                    rank = combo.rank,
                    numbersCsv = combo.numbers.joinToString(","),
                    scorePercent = combo.scorePercent,
                    weightsSummary = wSummary,
                    evaluated = false
                )
            )
        }

        packageEntities.add(
            ProposedCombination(
                sourceId = sourceId,
                targetDateString = targetDate,
                rank = 6,
                numbersCsv = napPkg.mainBankerNap1.numbers.joinToString(","),
                scorePercent = napPkg.mainBankerNap1.confidencePercent.toDouble(),
                weightsSummary = "NAP 1 (Repère)",
                evaluated = false
            )
        )

        napPkg.topNap2Pairs.forEachIndexed { idx, pair ->
            packageEntities.add(
                ProposedCombination(
                    sourceId = sourceId,
                    targetDateString = targetDate,
                    rank = 7 + idx,
                    numbersCsv = pair.numbers.joinToString(","),
                    scorePercent = pair.confidencePercent.toDouble(),
                    weightsSummary = "NAP 2 n°${idx + 1}",
                    evaluated = false
                )
            )
        }

        napPkg.topNap3Trios.forEachIndexed { idx, trio ->
            packageEntities.add(
                ProposedCombination(
                    sourceId = sourceId,
                    targetDateString = targetDate,
                    rank = 10 + idx,
                    numbersCsv = trio.numbers.joinToString(","),
                    scorePercent = trio.confidencePercent.toDouble(),
                    weightsSummary = "NAP 3 n°${idx + 1}",
                    evaluated = false
                )
            )
        }

        packageEntities.add(
            ProposedCombination(
                sourceId = sourceId,
                targetDateString = targetDate,
                rank = 12,
                numbersCsv = napPkg.perm5.numbers.joinToString(","),
                scorePercent = napPkg.perm5.confidencePercent.toDouble(),
                weightsSummary = "PERM 5",
                evaluated = false
            )
        )

        lotoDao.insertCombinations(packageEntities)
        packageEntities.size
    }

    /**
     * Calcule un rétro-test honnête sur les 30 derniers jours : pour chaque tirage cible,
     * n'utilise exclusivement que les tirages strictement antérieurs (< date) et compare avec le tirage réel.
     */
    suspend fun recalculateRetroTest30Days(
        sourceId: String,
        weightRecent: Float = 40f,
        weightGlobal: Float = 30f,
        weightGap: Float = 30f,
        daysCount: Int = 30
    ): Int = withContext(Dispatchers.IO) {
        val sortedAsc = lotoDao.getDrawsBySource(sourceId).sortedBy { it.dateString }
        lotoDao.deleteRetroTestCombinations(sourceId)
        if (sortedAsc.size < 2) return@withContext 0

        val targetDraws = sortedAsc.drop(1).takeLast(daysCount.coerceAtLeast(1))
        val retroRows = mutableListOf<ProposedCombination>()
        val weightsLabel =
            "rétro-test • Réc:${weightRecent.toInt()}% | Glob:${weightGlobal.toInt()}% | Ret:${weightGap.toInt()}%"

        for (targetDraw in targetDraws) {
            val priorDraws = sortedAsc.filter { it.dateString < targetDraw.dateString }
            if (priorDraws.isEmpty()) continue

            val stats = LotoStatsCalculator.calculateNumberStats(priorDraws)
            val combos = LotoStatsCalculator.generate5ProposedCombinations(
                stats = stats,
                weightRecent = weightRecent,
                weightGlobal = weightGlobal,
                weightGap = weightGap
            )
            val actualSet = targetDraw.getNumbersList().toSet()

            for (combo in combos) {
                val matched = combo.numbers.intersect(actualSet).sorted()
                retroRows.add(
                    ProposedCombination(
                        sourceId = sourceId,
                        targetDateString = targetDraw.dateString,
                        rank = combo.rank,
                        numbersCsv = combo.numbers.joinToString(","),
                        scorePercent = combo.scorePercent,
                        weightsSummary = weightsLabel,
                        evaluated = true,
                        matchedCount = matched.size,
                        matchedNumbersCsv = matched.joinToString(",")
                    )
                )
            }
        }

        if (retroRows.isNotEmpty()) {
            lotoDao.insertCombinations(retroRows)
        }
        retroRows.size
    }

    /**
     * Enregistre une liste de combinaisons pour une date cible donnée (hors rétro-tests).
     */
    suspend fun saveDailyPropositions(
        combinations: List<ProposedCombination>,
        replaceMode: PropositionReplaceMode = PropositionReplaceMode.ALL_REAL
    ) = withContext(Dispatchers.IO) {
        if (combinations.isEmpty()) return@withContext
        val sourceId = combinations[0].sourceId
        val targetDate = combinations[0].targetDateString
        when (replaceMode) {
            PropositionReplaceMode.ALL_REAL ->
                lotoDao.deleteRealCombinationsForDate(sourceId, targetDate)
            PropositionReplaceMode.WEIGHTED_5 ->
                lotoDao.deleteRealCombinationsByRankRange(sourceId, targetDate, 1, 5)
            PropositionReplaceMode.NAP_PACKAGE ->
                lotoDao.deleteRealCombinationsByRankRange(sourceId, targetDate, 6, 12)
            PropositionReplaceMode.USER_CUSTOM ->
                lotoDao.deleteRealCustomCombinationsForDate(sourceId, targetDate)
        }
        lotoDao.insertCombinations(combinations)
        evaluatePendingCombinations(sourceId)
    }

    suspend fun insertOrUpdateSource(source: LotoSource) = withContext(Dispatchers.IO) {
        lotoDao.insertSource(source)
    }

    suspend fun deleteSource(source: LotoSource) = withContext(Dispatchers.IO) {
        lotoDao.deleteSource(source)
        lotoDao.deleteAllDrawsForSource(source.id)
    }

    suspend fun insertDraw(draw: LotoDraw): Long = withContext(Dispatchers.IO) {
        val id = lotoDao.insertDraw(draw)
        if (id > 0) {
            evaluatePendingCombinations(draw.sourceId)
        }
        id
    }

    suspend fun deleteDraw(draw: LotoDraw) = withContext(Dispatchers.IO) {
        lotoDao.deleteDraw(draw)
    }

    suspend fun resetWithSampleData(
        sourceId: String,
        context: Context? = appContext
    ) = withContext(Dispatchers.IO) {
        lotoDao.deleteAllDrawsForSource(sourceId)
        val draws = if (context != null) {
            SampleDataGenerator.loadTwoYearsHistory(context, sourceId)
        } else {
            SampleDataGenerator.generateHistoricalDraws(sourceId, count = 90)
        }
        lotoDao.insertDraws(draws)
    }

    fun getAiEvaluationsFlow(sourceId: String): Flow<List<AiEvaluationRecord>> =
        lotoDao.getAllAiEvaluationsFlow(sourceId)

    suspend fun getLatestAiEvaluation(sourceId: String): AiEvaluationRecord? = withContext(Dispatchers.IO) {
        lotoDao.getLatestAiEvaluation(sourceId)
    }

    suspend fun saveAiEvaluation(record: AiEvaluationRecord): Long = withContext(Dispatchers.IO) {
        lotoDao.insertAiEvaluation(record)
    }

    suspend fun updateAiEvaluation(record: AiEvaluationRecord) = withContext(Dispatchers.IO) {
        lotoDao.updateAiEvaluation(record)
    }

    suspend fun deleteAiEvaluation(record: AiEvaluationRecord) = withContext(Dispatchers.IO) {
        lotoDao.deleteAiEvaluation(record)
    }
}
