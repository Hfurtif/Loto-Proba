package com.lotoproba.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lotoproba.app.data.api.ApiKeyManager
import com.lotoproba.app.data.api.GeminiLotoService
import com.lotoproba.app.data.db.LotoDatabase
import com.lotoproba.app.data.model.AiEvaluationRecord
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.data.model.ProposedCombination
import com.lotoproba.app.data.network.DataImporterExporter
import com.lotoproba.app.data.network.ImportReport
import com.lotoproba.app.data.network.SampleDataGenerator
import com.lotoproba.app.data.network.SourceTestResult
import com.lotoproba.app.data.repository.LotoRepository
import com.lotoproba.app.data.repository.PropositionReplaceMode
import com.lotoproba.app.data.sync.DailySyncScheduler
import com.lotoproba.app.data.sync.LabExperimentRecord
import com.lotoproba.app.data.sync.LabExperimentStorage
import com.lotoproba.app.data.sync.SyncPreferences
import com.lotoproba.app.stats.ChiSquareResult
import com.lotoproba.app.stats.DailyNapPackage
import com.lotoproba.app.stats.GapAndColdAnalysis
import com.lotoproba.app.stats.GeneratedCombination
import com.lotoproba.app.stats.HistoricalPerformanceAnalyzer
import com.lotoproba.app.stats.HistoricalPerformanceReport
import com.lotoproba.app.stats.LogisticLabAnalyzer
import com.lotoproba.app.stats.LogisticLabResult
import com.lotoproba.app.stats.LotoStatsCalculator
import com.lotoproba.app.stats.NapItem
import com.lotoproba.app.stats.NumberFrequency
import com.lotoproba.app.stats.NumberGapStat
import com.lotoproba.app.stats.NumberStat
import com.lotoproba.app.stats.PairStat
import com.lotoproba.app.stats.PairsAndTriosAnalysis
import com.lotoproba.app.stats.RandomnessAudit
import com.lotoproba.app.stats.RandomnessAuditReport
import com.lotoproba.app.stats.TrackingSummary
import com.lotoproba.app.stats.TrioStat
import com.lotoproba.app.stats.UserNumbersAnalysis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SourceTestUiState {
    data object Idle : SourceTestUiState
    data object Testing : SourceTestUiState
    data class Completed(val result: SourceTestResult) : SourceTestUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class LotoViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LotoRepository = LotoRepository(
        lotoDao = LotoDatabase.getDatabase(application).lotoDao(),
        appContext = application
    )
    private val syncPreferences = SyncPreferences(application)
    private val labExperimentStorage = LabExperimentStorage(application)
    val apiKeyManager = ApiKeyManager(application)
    private val aiService = GeminiLotoService(apiKeyManager)

    // Sources
    val sources: StateFlow<List<LotoSource>> = repository.allSources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedSourceId = MutableStateFlow(syncPreferences.getActiveSourceId())
    val selectedSourceId: StateFlow<String> = _selectedSourceId.asStateFlow()

    // Synchronisation quotidienne automatique
    private val _dailySyncEnabled = MutableStateFlow(syncPreferences.isDailySyncEnabled())
    val dailySyncEnabled: StateFlow<Boolean> = _dailySyncEnabled.asStateFlow()

    private val _syncNotificationsEnabled = MutableStateFlow(syncPreferences.isSyncNotificationsEnabled())
    val syncNotificationsEnabled: StateFlow<Boolean> = _syncNotificationsEnabled.asStateFlow()

    private val _lastSyncText = MutableStateFlow(syncPreferences.getSnapshot().formatLastSyncDisplay())
    val lastSyncText: StateFlow<String> = _lastSyncText.asStateFlow()

    // Tirages de la source sélectionnée
    val draws: StateFlow<List<LotoDraw>> = _selectedSourceId.flatMapLatest { sourceId ->
        repository.getDrawsFlow(sourceId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Sélections archivées et suivi rétrospectif
    val allTrackedCombinations: StateFlow<List<ProposedCombination>> =
        _selectedSourceId.flatMapLatest { sourceId ->
            repository.getAllCombinationsFlow(sourceId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trackingSummary: StateFlow<TrackingSummary> = allTrackedCombinations.map { list ->
        val realEvaluated = list.filter { it.evaluated && !it.isRetroTest() }
        LotoStatsCalculator.evaluateTrackingBalance(realEvaluated)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TrackingSummary(
            totalTestedCombinations = 0,
            totalMatches = 0,
            averageMatchesObserved = 0.0,
            averageMatchesExpected = 0.2747,
            count0 = 0,
            count1 = 0,
            count2 = 0,
            count3Plus = 0,
            conclusionText = "Aucun suivi enregistré"
        )
    )

    // Pondérations personnalisées pour les 5 combinaisons descriptives
    val weightRecent = MutableStateFlow(syncPreferences.getWeightRecent())
    val weightGlobal = MutableStateFlow(syncPreferences.getWeightGlobal())
    val weightGap = MutableStateFlow(syncPreferences.getWeightGap())

    // Numéro actuellement inspecté pour la courbe de l'historique
    val selectedNumberForCurve = MutableStateFlow(7)

    // États UI
    val isRefreshing = MutableStateFlow(false)
    val isCalculatingRetroTest = MutableStateFlow(false)
    val snackbarMessage = MutableStateFlow<String?>(null)
    val importReport = MutableStateFlow<ImportReport?>(null)
    val showFirstLaunchDialog = MutableStateFlow(false)
    val showManualImportDialog = MutableStateFlow(false)
    val showAddDrawDialog = MutableStateFlow(false)
    val showAddSourceDialog = MutableStateFlow(false)
    val editingSource = MutableStateFlow<LotoSource?>(null)

    private val _sourceTestState = MutableStateFlow<SourceTestUiState>(SourceTestUiState.Idle)
    val sourceTestState: StateFlow<SourceTestUiState> = _sourceTestState.asStateFlow()

    // États de l'Intelligence Artificielle (IA)
    private val _customApiKey = MutableStateFlow(apiKeyManager.getCustomApiKey())
    val customApiKey: StateFlow<String> = _customApiKey.asStateFlow()
    val isApiKeyConfigured = MutableStateFlow(apiKeyManager.isKeyConfigured())
    val isAiGenerating = MutableStateFlow(false)
    val isAiEvaluating = MutableStateFlow(false)

    val aiEvaluations: StateFlow<List<AiEvaluationRecord>> =
        _selectedSourceId.flatMapLatest { sourceId ->
            repository.getAiEvaluationsFlow(sourceId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestAiSummary: StateFlow<AiEvaluationRecord?> = aiEvaluations.map { list ->
        list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Statistiques calculées réactivement
    val numberStats: StateFlow<List<NumberStat>> = draws.combine(_selectedSourceId) { list, _ ->
        LotoStatsCalculator.calculateNumberStats(list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _numberFrequencies01To90 = MutableStateFlow(
        LotoStatsCalculator.calculateNumberFrequencies01To90(emptyList())
    )
    val numberFrequencies01To90: StateFlow<List<NumberFrequency>> =
        _numberFrequencies01To90.asStateFlow()

    val frequencyMap01To90: StateFlow<Map<String, Int>> = _numberFrequencies01To90.map { list ->
        list.associate { it.formattedNumber to it.count }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        (1..90).associate { it.toString().padStart(2, '0') to 0 }
    )

    private val _pairTrioLimit = MutableStateFlow(10)
    val pairTrioLimit: StateFlow<Int> = _pairTrioLimit.asStateFlow()

    private val _pairsAndTriosAnalysis = MutableStateFlow(
        PairsAndTriosAnalysis(
            totalDrawsAnalyzed = 0,
            topPairs = emptyList(),
            topTrios = emptyList()
        )
    )
    val pairsAndTriosAnalysis: StateFlow<PairsAndTriosAnalysis> =
        _pairsAndTriosAnalysis.asStateFlow()

    private val _recentWindowSize = MutableStateFlow(30)
    val recentWindowSize: StateFlow<Int> = _recentWindowSize.asStateFlow()

    private val _gapTopLimit = MutableStateFlow(10)

    private val _gapAndColdAnalysis = MutableStateFlow(
        LotoStatsCalculator.calculateNumberGapsAndLeastRecent(emptyList())
    )
    val gapAndColdAnalysis: StateFlow<GapAndColdAnalysis> =
        _gapAndColdAnalysis.asStateFlow()

    val numberGaps: StateFlow<List<NumberGapStat>> = gapAndColdAnalysis.map { it.numberGaps }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val gapByNumberMap: StateFlow<Map<Int, Int>> = gapAndColdAnalysis.map { analysis ->
        analysis.numberGaps.associate { it.number to it.drawsSinceLastAppearance }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val highestGapNumbers: StateFlow<List<NumberGapStat>> =
        gapAndColdAnalysis.map { it.longestGaps }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val leastRecentlyDrawnNumbers: StateFlow<List<NumberGapStat>> =
        gapAndColdAnalysis.map { it.leastRecentlyDrawn }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _userProposedNumbers = MutableStateFlow<List<Int>>(emptyList())
    val userProposedNumbers: StateFlow<List<Int>> = _userProposedNumbers.asStateFlow()

    private val _userNumbersAnalysis = MutableStateFlow<UserNumbersAnalysis?>(null)
    val userNumbersAnalysis: StateFlow<UserNumbersAnalysis?> = _userNumbersAnalysis.asStateFlow()

    private val _userNumbersAiReport = MutableStateFlow<String?>(null)
    val userNumbersAiReport: StateFlow<String?> = _userNumbersAiReport.asStateFlow()

    val isAnalyzingUserNumbersWithAi = MutableStateFlow(false)

    private val _chiSquareResult = MutableStateFlow(
        ChiSquareResult(0.0, 90, 113.145, 1.0, true, "Calcul des statistiques en cours...")
    )
    val chiSquareResult: StateFlow<ChiSquareResult> = _chiSquareResult.asStateFlow()

    // Écran 1 : Audit du hasard (calculé sur Dispatchers.Default)
    private val _auditReport = MutableStateFlow<RandomnessAuditReport?>(null)
    val auditReport: StateFlow<RandomnessAuditReport?> = _auditReport.asStateFlow()
    private val _isAuditLoading = MutableStateFlow(false)
    val isAuditLoading: StateFlow<Boolean> = _isAuditLoading.asStateFlow()

    // Écran 2 : Performance vs hasard (calculé sur Dispatchers.Default)
    private val _historicalPerformanceReport = MutableStateFlow<HistoricalPerformanceReport?>(null)
    val historicalPerformanceReport: StateFlow<HistoricalPerformanceReport?> = _historicalPerformanceReport.asStateFlow()
    private val _isHistoricalPerformanceLoading = MutableStateFlow(false)
    val isHistoricalPerformanceLoading: StateFlow<Boolean> = _isHistoricalPerformanceLoading.asStateFlow()

    // Écran 3 : Laboratoire IA (calculé sur Dispatchers.Default, annulable)
    private val _labResult = MutableStateFlow<LogisticLabResult?>(null)
    val labResult: StateFlow<LogisticLabResult?> = _labResult.asStateFlow()
    private val _isLabRunning = MutableStateFlow(false)
    val isLabRunning: StateFlow<Boolean> = _isLabRunning.asStateFlow()
    private val _labProgress = MutableStateFlow(0f)
    val labProgress: StateFlow<Float> = _labProgress.asStateFlow()
    private val _labHistory = MutableStateFlow(labExperimentStorage.loadHistory())
    val labHistory: StateFlow<List<LabExperimentRecord>> = _labHistory.asStateFlow()
    private var labJob: Job? = null

    init {
        DailySyncScheduler.ensureScheduled(application)
        val initialSourceId = _selectedSourceId.value
        viewModelScope.launch {
            repository.initializeIfEmpty(application)
            val allSources = repository.getAllSourcesOnce()
            if (allSources.isNotEmpty() &&
                _selectedSourceId.value == initialSourceId &&
                allSources.none { it.id == initialSourceId }
            ) {
                val fallbackId = allSources.find { it.id == SampleDataGenerator.DEFAULT_WEB_SOURCE_ID }?.id
                    ?: allSources.first().id
                selectSource(fallbackId)
            }
            syncIfStaleOnStartup()
        }
        viewModelScope.launch {
            draws.collect { list ->
                _numberFrequencies01To90.value =
                    LotoStatsCalculator.calculateNumberFrequencies01To90(list)
                val limit = _pairTrioLimit.value
                _pairsAndTriosAnalysis.value =
                    LotoStatsCalculator.analyzeTopPairsAndTrios(
                        draws = list,
                        pairLimit = limit,
                        trioLimit = limit
                    )
                _gapAndColdAnalysis.value =
                    LotoStatsCalculator.calculateNumberGapsAndLeastRecent(
                        draws = list,
                        recentWindowSize = _recentWindowSize.value,
                        topLimit = _gapTopLimit.value
                    )
                _chiSquareResult.value = LotoStatsCalculator.calculateChiSquareTest(list)
                val userNums = _userProposedNumbers.value
                if (userNums.isNotEmpty()) {
                    _userNumbersAnalysis.value =
                        LotoStatsCalculator.analyzeUserProposedNumbers(userNums, list)
                }
            }
        }

        // Recalcul automatique de l'Audit du hasard sur Dispatchers.Default
        viewModelScope.launch {
            draws.collectLatest { list ->
                _isAuditLoading.value = true
                try {
                    val report = withContext(Dispatchers.Default) {
                        RandomnessAudit.runFullAudit(list)
                    }
                    _auditReport.value = report
                } finally {
                    _isAuditLoading.value = false
                }
            }
        }

        // Recalcul automatique de Performance vs hasard sur Dispatchers.Default
        viewModelScope.launch {
            combine(draws, weightRecent, weightGlobal, weightGap) { list, wR, wG, wGap ->
                listOf(list, wR, wG, wGap)
            }.collectLatest { tuple ->
                @Suppress("UNCHECKED_CAST")
                val list = tuple[0] as List<LotoDraw>
                val wR = tuple[1] as Float
                val wG = tuple[2] as Float
                val wGap = tuple[3] as Float
                _isHistoricalPerformanceLoading.value = true
                try {
                    val report = withContext(Dispatchers.Default) {
                        HistoricalPerformanceAnalyzer.analyze(
                            draws = list,
                            weightRecent = wR,
                            weightGlobal = wG,
                            weightGap = wGap,
                            shouldContinue = { coroutineContext.isActive }
                        )
                    }
                    _historicalPerformanceReport.value = report
                } finally {
                    _isHistoricalPerformanceLoading.value = false
                }
            }
        }
    }

    fun runLogisticLabExperiment() {
        val currentDraws = draws.value
        if (currentDraws.size < LogisticLabAnalyzer.MIN_DRAWS_FOR_LAB) {
            snackbarMessage.value =
                "Au moins ${LogisticLabAnalyzer.MIN_DRAWS_FOR_LAB} tirages sont requis pour lancer l'expérience."
            return
        }
        labJob?.cancel()
        labJob = viewModelScope.launch {
            _isLabRunning.value = true
            _labProgress.value = 0f
            try {
                val outcome = withContext(Dispatchers.Default) {
                    LogisticLabAnalyzer.runExperiment(
                        draws = currentDraws,
                        onProgress = { pct -> _labProgress.value = pct },
                        shouldContinue = {
                            ensureActive()
                            true
                        }
                    )
                }
                if (outcome != null) {
                    _labResult.value = outcome
                    _labHistory.value = labExperimentStorage.appendExperiment(
                        drawCount = outcome.totalDrawsAvailable,
                        auc = outcome.testAuc,
                        top5Mean = outcome.top5MeanMatches,
                        verdict = outcome.verdictTitle
                    )
                }
            } catch (_: CancellationException) {
                snackbarMessage.value = "Expérience annulée."
            } finally {
                _isLabRunning.value = false
            }
        }
    }

    fun cancelLogisticLabExperiment() {
        labJob?.cancel()
        labJob = null
        _isLabRunning.value = false
    }

    val topPairs: StateFlow<List<PairStat>> = pairsAndTriosAnalysis.map { it.topPairs }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val topTrios: StateFlow<List<TrioStat>> = pairsAndTriosAnalysis.map { it.topTrios }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Combinaisons descriptives générées dynamiquement selon les pondérations
    val generatedCombinations: StateFlow<List<GeneratedCombination>> = combine(
        numberStats,
        weightRecent,
        weightGlobal,
        weightGap
    ) { stats, wRecent, wGlobal, wGap ->
        LotoStatsCalculator.generate5ProposedCombinations(stats, wRecent, wGlobal, wGap)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Synthèse NAP (NAP 1, NAP 2, NAP 3 et PERM 5) basée sur l'historique observé
    val dailyNapPackage: StateFlow<DailyNapPackage> = draws.combine(_selectedSourceId) { list, _ ->
        val targetDate = LotoStatsCalculator.nextDrawTargetDate(list)
        LotoStatsCalculator.calculateDailyNapPackage(list, targetDate)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DailyNapPackage(
            targetDate = "Demain",
            mainBankerNap1 = NapItem("NAP 1 (Repère)", "N1", listOf(12), 50, "Calcul en cours...", ""),
            alternativeNap1 = listOf(45, 78),
            topNap2Pairs = emptyList(),
            topNap3Trios = emptyList(),
            perm5 = NapItem("PERM 5", "PERM5", listOf(12, 45, 78, 23, 56), 50, "", "")
        )
    )

    fun refreshSyncBanner() {
        _lastSyncText.value = syncPreferences.getSnapshot().formatLastSyncDisplay()
    }

    fun setDailySyncEnabled(enabled: Boolean) {
        DailySyncScheduler.setDailySyncEnabled(getApplication(), enabled)
        _dailySyncEnabled.value = enabled
        snackbarMessage.value = if (enabled) {
            "Synchronisation quotidienne automatique activée (toutes les 24 h)."
        } else {
            "Synchronisation quotidienne automatique désactivée."
        }
    }

    fun setSyncNotificationsEnabled(enabled: Boolean) {
        syncPreferences.setSyncNotificationsEnabled(enabled)
        _syncNotificationsEnabled.value = enabled
        snackbarMessage.value = if (enabled) {
            "Notifications discrètes de synchronisation activées."
        } else {
            "Notifications de synchronisation désactivées."
        }
    }

    fun saveTodayNapPropositions() {
        val napPkg = dailyNapPackage.value
        val targetDate = LotoStatsCalculator.nextDrawTargetDate(draws.value)

        val entities = mutableListOf<ProposedCombination>()

        entities.add(
            ProposedCombination(
                sourceId = _selectedSourceId.value,
                targetDateString = targetDate,
                rank = 6,
                numbersCsv = napPkg.mainBankerNap1.numbers.joinToString(","),
                scorePercent = napPkg.mainBankerNap1.confidencePercent.toDouble(),
                weightsSummary = "NAP 1 (Repère)",
                evaluated = false
            )
        )

        napPkg.topNap2Pairs.forEachIndexed { idx, pair ->
            entities.add(
                ProposedCombination(
                    sourceId = _selectedSourceId.value,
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
            entities.add(
                ProposedCombination(
                    sourceId = _selectedSourceId.value,
                    targetDateString = targetDate,
                    rank = 10 + idx,
                    numbersCsv = trio.numbers.joinToString(","),
                    scorePercent = trio.confidencePercent.toDouble(),
                    weightsSummary = "NAP 3 n°${idx + 1}",
                    evaluated = false
                )
            )
        }

        entities.add(
            ProposedCombination(
                sourceId = _selectedSourceId.value,
                targetDateString = targetDate,
                rank = 12,
                numbersCsv = napPkg.perm5.numbers.joinToString(","),
                scorePercent = napPkg.perm5.confidencePercent.toDouble(),
                weightsSummary = "PERM 5",
                evaluated = false
            )
        )

        viewModelScope.launch {
            repository.saveDailyPropositions(entities, PropositionReplaceMode.NAP_PACKAGE)
            snackbarMessage.value = "Synthèse NAP 1, NAP 2 et NAP 3 archivée pour suivi le $targetDate."
        }
    }

    fun recalculateRetroTest30Days() {
        viewModelScope.launch {
            isCalculatingRetroTest.value = true
            try {
                val count = repository.recalculateRetroTest30Days(
                    sourceId = _selectedSourceId.value,
                    weightRecent = weightRecent.value,
                    weightGlobal = weightGlobal.value,
                    weightGap = weightGap.value
                )
                snackbarMessage.value = if (count > 0) {
                    "Rétro-test honnête recalculé ($count combinaisons sur les 30 derniers tirages)."
                } else {
                    "Historique insuffisant (au moins 2 tirages requis pour le rétro-test)."
                }
            } finally {
                isCalculatingRetroTest.value = false
            }
        }
    }

    fun selectSource(sourceId: String) {
        _selectedSourceId.value = sourceId
        syncPreferences.setActiveSourceId(sourceId)
    }

    fun processStoredDrawsFrequency(storedDraws: List<LotoDraw>): Map<String, Int> {
        val frequencies = LotoStatsCalculator.calculateNumberFrequencies01To90(storedDraws)
        _numberFrequencies01To90.value = frequencies
        return frequencies.associate { it.formattedNumber to it.count }
    }

    fun calculateNumberFrequencies01To90(sourceId: String = _selectedSourceId.value) {
        viewModelScope.launch {
            val storedDraws = repository.getStoredDraws(sourceId)
            val frequencies = LotoStatsCalculator.calculateNumberFrequencies01To90(storedDraws)
            _numberFrequencies01To90.value = frequencies
        }
    }

    fun processHistoricalDrawsForPairsAndTrios(
        historicalDraws: List<LotoDraw>,
        limit: Int = _pairTrioLimit.value
    ): PairsAndTriosAnalysis {
        val safeLimit = limit.coerceIn(1, 50)
        _pairTrioLimit.value = safeLimit
        val analysis = LotoStatsCalculator.analyzeTopPairsAndTrios(
            draws = historicalDraws,
            pairLimit = safeLimit,
            trioLimit = safeLimit
        )
        _pairsAndTriosAnalysis.value = analysis
        return analysis
    }

    fun analyzePairsAndTriosFromHistory(
        sourceId: String = _selectedSourceId.value,
        limit: Int = _pairTrioLimit.value
    ) {
        val safeLimit = limit.coerceIn(1, 50)
        _pairTrioLimit.value = safeLimit
        viewModelScope.launch {
            val storedDraws = repository.getStoredDraws(sourceId)
            _pairsAndTriosAnalysis.value = LotoStatsCalculator.analyzeTopPairsAndTrios(
                draws = storedDraws,
                pairLimit = safeLimit,
                trioLimit = safeLimit
            )
        }
    }

    fun updatePairTrioLimit(limit: Int) {
        val safeLimit = limit.coerceIn(1, 50)
        _pairTrioLimit.value = safeLimit
        val currentDraws = draws.value
        if (currentDraws.isNotEmpty()) {
            _pairsAndTriosAnalysis.value = LotoStatsCalculator.analyzeTopPairsAndTrios(
                draws = currentDraws,
                pairLimit = safeLimit,
                trioLimit = safeLimit
            )
        } else {
            analyzePairsAndTriosFromHistory(_selectedSourceId.value, safeLimit)
        }
    }

    fun processHistoricalDrawsForGapsAndCold(
        historicalDraws: List<LotoDraw>,
        recentWindowSize: Int = _recentWindowSize.value,
        topLimit: Int = _gapTopLimit.value
    ): GapAndColdAnalysis {
        val safeWindow = recentWindowSize.coerceIn(5, 180)
        val safeLimit = topLimit.coerceIn(1, LotoStatsCalculator.TOTAL_NUMBERS)
        _recentWindowSize.value = safeWindow
        _gapTopLimit.value = safeLimit
        val analysis = LotoStatsCalculator.calculateNumberGapsAndLeastRecent(
            draws = historicalDraws,
            recentWindowSize = safeWindow,
            topLimit = safeLimit
        )
        _gapAndColdAnalysis.value = analysis
        return analysis
    }

    fun calculateGapsAndLeastRecentFromHistory(
        sourceId: String = _selectedSourceId.value,
        recentWindowSize: Int = _recentWindowSize.value,
        topLimit: Int = _gapTopLimit.value
    ) {
        val safeWindow = recentWindowSize.coerceIn(5, 180)
        val safeLimit = topLimit.coerceIn(1, LotoStatsCalculator.TOTAL_NUMBERS)
        _recentWindowSize.value = safeWindow
        _gapTopLimit.value = safeLimit
        viewModelScope.launch {
            val storedDraws = repository.getStoredDraws(sourceId)
            _gapAndColdAnalysis.value = LotoStatsCalculator.calculateNumberGapsAndLeastRecent(
                draws = storedDraws,
                recentWindowSize = safeWindow,
                topLimit = safeLimit
            )
        }
    }

    fun updateRecentWindowSize(windowSize: Int) {
        val safeWindow = windowSize.coerceIn(5, 180)
        _recentWindowSize.value = safeWindow
        val currentDraws = draws.value
        if (currentDraws.isNotEmpty()) {
            _gapAndColdAnalysis.value = LotoStatsCalculator.calculateNumberGapsAndLeastRecent(
                draws = currentDraws,
                recentWindowSize = safeWindow,
                topLimit = _gapTopLimit.value
            )
        } else {
            calculateGapsAndLeastRecentFromHistory(_selectedSourceId.value, safeWindow, _gapTopLimit.value)
        }
    }

    fun runChiSquareEquityTest(historicalDraws: List<LotoDraw>): ChiSquareResult {
        val result = LotoStatsCalculator.calculateChiSquareTest(historicalDraws)
        _chiSquareResult.value = result
        return result
    }

    fun runChiSquareEquityTestFromHistory(sourceId: String = _selectedSourceId.value) {
        viewModelScope.launch {
            val storedDraws = repository.getStoredDraws(sourceId)
            _chiSquareResult.value = LotoStatsCalculator.calculateChiSquareTest(storedDraws)
        }
    }

    fun runChiSquareEquityTestOnFrequencies(observedCountsByNumber: Map<Int, Int>): ChiSquareResult {
        val countsArray = IntArray(LotoStatsCalculator.TOTAL_NUMBERS) { number ->
            observedCountsByNumber[number]?.coerceAtLeast(0) ?: 0
        }
        val result = LotoStatsCalculator.calculateChiSquareFromObservedCounts(countsArray)
        _chiSquareResult.value = result
        return result
    }

    fun updateWeights(recent: Float, global: Float, gap: Float) {
        weightRecent.value = recent
        weightGlobal.value = global
        weightGap.value = gap
        syncPreferences.setWeights(recent, global, gap)
    }

    fun selectNumberForCurve(number: Int) {
        selectedNumberForCurve.value = number.coerceIn(0, 90)
    }

    fun testSourceConnection(url: String, parserPreset: String) {
        if (url.isBlank()) {
            _sourceTestState.value = SourceTestUiState.Completed(
                SourceTestResult(
                    isSuccess = false,
                    message = "Veuillez saisir une URL avant de lancer le test."
                )
            )
            return
        }
        viewModelScope.launch {
            _sourceTestState.value = SourceTestUiState.Testing
            val testResult = repository.testSource(url.trim(), parserPreset, getApplication())
            _sourceTestState.value = SourceTestUiState.Completed(testResult)
        }
    }

    fun clearSourceTestState() {
        _sourceTestState.value = SourceTestUiState.Idle
    }

    private suspend fun syncIfStaleOnStartup() {
        if (!syncPreferences.shouldAutoSyncOnStartup()) return
        val activeSource = repository.getSourceById(_selectedSourceId.value)
            ?: return
        if (activeSource.url.startsWith("asset://")) return

        isRefreshing.value = true
        val result = try {
            repository.refreshFromWebUrl(activeSource, getApplication())
        } finally {
            isRefreshing.value = false
        }
        result.onSuccess { report ->
            val statusLabel = "${report.validCount} tirage(s) analysé(s)"
            syncPreferences.recordSyncResult(System.currentTimeMillis(), statusLabel)
            refreshSyncBanner()
        }.onFailure { ex ->
            syncPreferences.recordSyncResult(
                System.currentTimeMillis(),
                "Échec (${ex.message?.take(90) ?: "hors ligne"})"
            )
            refreshSyncBanner()
        }
    }

    /**
     * Actualise les tirages depuis la source sélectionnée (CSV embarqué ou page web avec timeout 15 s + WebView secours).
     */
    fun refreshCurrentSourceWeb() {
        val currentSource = sources.value.find { it.id == _selectedSourceId.value }
        if (currentSource == null) {
            snackbarMessage.value = "Source introuvable."
            return
        }

        viewModelScope.launch {
            isRefreshing.value = true
            val result = try {
                repository.refreshFromWebUrl(currentSource, getApplication())
            } finally {
                isRefreshing.value = false
            }
            result.onSuccess { report ->
                importReport.value = report
                val statusLabel = "${report.validCount} tirage(s) analysé(s)"
                syncPreferences.recordSyncResult(System.currentTimeMillis(), statusLabel)
                refreshSyncBanner()
                snackbarMessage.value =
                    "Mise à jour terminée : ${report.validCount} tirage(s) analysé(s) (${report.duplicateCount} doublon(s) ignoré(s))."
            }.onFailure { ex ->
                syncPreferences.recordSyncResult(
                    System.currentTimeMillis(),
                    "Échec (${ex.message?.take(90) ?: "hors ligne"})"
                )
                refreshSyncBanner()
                snackbarMessage.value =
                    "${ex.message ?: "Erreur lors du chargement."} Les données locales restent disponibles."
            }
        }
    }

    fun importManualText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            isRefreshing.value = true
            val report = repository.importManualContent(text, _selectedSourceId.value)
            isRefreshing.value = false
            importReport.value = report
            snackbarMessage.value =
                "Import terminé : ${report.validCount} tirage(s) valide(s), ${report.duplicateCount} doublon(s) ignoré(s), ${report.invalidCount} ligne(s) rejetée(s)."
        }
    }

    fun addSingleDraw(
        dateString: String,
        n1: Int,
        n2: Int,
        n3: Int,
        n4: Int,
        n5: Int,
        drawName: String
    ): Boolean {
        val draw = LotoDraw(
            sourceId = _selectedSourceId.value,
            dateString = dateString.trim(),
            drawName = drawName.ifBlank { "Tirage Quotidien" },
            n1 = n1,
            n2 = n2,
            n3 = n3,
            n4 = n4,
            n5 = n5
        )
        if (!draw.isValid()) {
            snackbarMessage.value = "Tirage invalide : 5 numéros distincts entre 0 et 90 requis."
            return false
        }

        viewModelScope.launch {
            val id = repository.insertDraw(draw)
            if (id > 0) {
                snackbarMessage.value = "Tirage du ${draw.dateString} enregistré avec succès."
            } else {
                snackbarMessage.value = "Un tirage existe déjà pour cette date (${draw.dateString})."
            }
        }
        return true
    }

    fun deleteDraw(draw: LotoDraw) {
        viewModelScope.launch {
            repository.deleteDraw(draw)
            snackbarMessage.value = "Tirage supprimé."
        }
    }

    fun saveTodayPropositions() {
        val currentCombos = generatedCombinations.value
        if (currentCombos.isEmpty()) {
            snackbarMessage.value = "Aucune combinaison à enregistrer."
            return
        }

        val targetDate = LotoStatsCalculator.nextDrawTargetDate(draws.value)

        val wSummary =
            "Réc:${weightRecent.value.toInt()}% | Glob:${weightGlobal.value.toInt()}% | Ret:${weightGap.value.toInt()}%"

        val entities = currentCombos.map { combo ->
            ProposedCombination(
                sourceId = _selectedSourceId.value,
                targetDateString = targetDate,
                rank = combo.rank,
                numbersCsv = combo.numbers.joinToString(","),
                scorePercent = combo.scorePercent,
                weightsSummary = wSummary,
                evaluated = false
            )
        }

        viewModelScope.launch {
            repository.saveDailyPropositions(entities, PropositionReplaceMode.WEIGHTED_5)
            snackbarMessage.value = "5 combinaisons archivées pour comparaison le $targetDate."
        }
    }

    fun saveSource(name: String, country: String, url: String, parserPreset: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank() || name.isBlank()) {
            snackbarMessage.value = "Veuillez renseigner le nom et l'URL."
            return
        }

        val existing = editingSource.value
        val sourceToSave = existing?.copy(
            name = name.trim(),
            country = country.trim(),
            url = trimmedUrl,
            parserPreset = parserPreset
        ) ?: LotoSource(
            id = "src_" + System.currentTimeMillis(),
            name = name.trim(),
            country = country.trim().ifBlank { "International" },
            url = trimmedUrl,
            parserPreset = parserPreset
        )

        viewModelScope.launch {
            repository.insertOrUpdateSource(sourceToSave)
            selectSource(sourceToSave.id)
            editingSource.value = null
            showAddSourceDialog.value = false
            clearSourceTestState()
            snackbarMessage.value = "Source '${sourceToSave.name}' enregistrée."
        }
    }

    fun deleteSource(source: LotoSource) {
        viewModelScope.launch {
            repository.deleteSource(source)
            val remaining = sources.value.filter { it.id != source.id }
            if (remaining.isNotEmpty()) {
                selectSource(remaining[0].id)
            }
            snackbarMessage.value = "Source '${source.name}' supprimée."
        }
    }

    fun exportDrawsCsv(): String {
        val currentDraws = draws.value
        return DataImporterExporter.exportToCsv(currentDraws)
    }

    fun resetSampleData() {
        viewModelScope.launch {
            isRefreshing.value = true
            repository.resetWithSampleData(_selectedSourceId.value, getApplication())
            isRefreshing.value = false
            syncPreferences.recordSyncResult(System.currentTimeMillis(), "CSV local rechargé")
            refreshSyncBanner()
            snackbarMessage.value = "Données locales rechargées depuis le CSV intégré (assets/niger_2years.csv)."
        }
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    fun clearImportReport() {
        importReport.value = null
    }

    // --- Actions Intelligence Artificielle (IA) ---

    fun saveCustomApiKey(key: String) {
        apiKeyManager.setCustomApiKey(key)
        _customApiKey.value = apiKeyManager.getCustomApiKey()
        isApiKeyConfigured.value = apiKeyManager.isKeyConfigured()
        snackbarMessage.value = "Clé API enregistrée de manière chiffrée."
    }

    fun clearCustomApiKey() {
        apiKeyManager.clearCustomApiKey()
        _customApiKey.value = ""
        isApiKeyConfigured.value = apiKeyManager.isKeyConfigured()
        snackbarMessage.value = "Clé API personnalisée effacée."
    }

    fun generateAiSummary() {
        viewModelScope.launch {
            isAiGenerating.value = true
            try {
                val currentSource = sources.value.find { it.id == _selectedSourceId.value }
                val sourceName = currentSource?.name ?: "Niger Loto (CSV intégré)"
                val result = aiService.generateDescriptiveSummary(
                    recentDraws = draws.value,
                    numberStats = numberStats.value,
                    topPairs = topPairs.value,
                    sourceId = _selectedSourceId.value,
                    sourceName = sourceName
                )
                result.onSuccess { outcome ->
                    repository.saveAiEvaluation(outcome.record)
                    snackbarMessage.value = outcome.statusNotice
                        ?: "Synthèse descriptive enregistrée pour le ${outcome.record.targetDate}."
                }.onFailure { err ->
                    snackbarMessage.value = "Erreur IA : ${err.localizedMessage}"
                }
            } finally {
                isAiGenerating.value = false
            }
        }
    }

    fun evaluateLatestDrawWithAi() {
        val latestDraw = draws.value.firstOrNull()
        if (latestDraw == null) {
            snackbarMessage.value = "Aucun tirage disponible pour la comparaison."
            return
        }

        val targetSummary = aiEvaluations.value.firstOrNull { !it.evaluated } ?: aiEvaluations.value.firstOrNull()
        if (targetSummary == null) {
            snackbarMessage.value = "Aucune synthèse IA à comparer. Générez d'abord une synthèse."
            return
        }

        viewModelScope.launch {
            isAiEvaluating.value = true
            try {
                val result = aiService.evaluateDrawRetrospectively(
                    latestDraw = latestDraw,
                    archivedSummary = targetSummary
                )
                result.onSuccess { outcome ->
                    repository.saveAiEvaluation(outcome.record)
                    snackbarMessage.value = outcome.statusNotice ?: "Comparaison rétrospective terminée."
                }.onFailure { err ->
                    snackbarMessage.value = "Erreur pendant la comparaison : ${err.localizedMessage}"
                }
            } finally {
                isAiEvaluating.value = false
            }
        }
    }

    fun deleteAiEvaluation(record: AiEvaluationRecord) {
        viewModelScope.launch {
            repository.deleteAiEvaluation(record)
            snackbarMessage.value = "Rapport supprimé."
        }
    }

    // --- Analyse des chiffres saisis par l'utilisateur ---

    fun analyzeUserProposedNumbers(
        numbers: List<Int>,
        historicalDraws: List<LotoDraw> = draws.value
    ): UserNumbersAnalysis? {
        val valid = numbers.filter { it in 0..90 }.distinct().sorted().take(5)
        if (valid.isEmpty()) {
            snackbarMessage.value = "Veuillez saisir au moins 1 numéro valide entre 0 et 90."
            return null
        }
        _userProposedNumbers.value = valid
        _userNumbersAiReport.value = null
        val analysis = LotoStatsCalculator.analyzeUserProposedNumbers(valid, historicalDraws)
        _userNumbersAnalysis.value = analysis
        return analysis
    }

    fun analyzeUserProposedNumbersFromHistory(
        numbers: List<Int>,
        sourceId: String = _selectedSourceId.value
    ) {
        val valid = numbers.filter { it in 0..90 }.distinct().sorted().take(5)
        if (valid.isEmpty()) {
            snackbarMessage.value = "Veuillez saisir au moins 1 numéro valide entre 0 et 90."
            return
        }
        _userProposedNumbers.value = valid
        _userNumbersAiReport.value = null
        viewModelScope.launch {
            val storedDraws = repository.getStoredDraws(sourceId)
            _userNumbersAnalysis.value = LotoStatsCalculator.analyzeUserProposedNumbers(valid, storedDraws)
        }
    }

    fun submitUserNumbersInput(rawInput: String): Boolean {
        val tokens = rawInput.trim()
            .split(Regex("[,;\\s\\-/]+"))
            .filter { it.isNotBlank() }

        if (tokens.isEmpty()) {
            if (_userProposedNumbers.value.isNotEmpty()) {
                analyzeUserProposedNumbersFromHistory(_userProposedNumbers.value)
                return true
            }
            snackbarMessage.value = "Entrez 1 à 5 numéros entre 0 et 90 (ex : 12, 27, 45)."
            return false
        }

        val parsed = mutableListOf<Int>()
        for (token in tokens) {
            val value = token.toIntOrNull()
            if (value == null || value !in 0..90) {
                snackbarMessage.value = "Numéro invalide « $token » : utilisez uniquement des chiffres entre 0 et 90."
                return false
            }
            if (!parsed.contains(value)) {
                parsed.add(value)
            }
        }

        val combined = if (parsed.size == 1 && _userProposedNumbers.value.size < 5) {
            (_userProposedNumbers.value + parsed).distinct()
        } else {
            parsed
        }

        if (combined.size > 5) {
            snackbarMessage.value = "Maximum 5 numéros par analyse (seuls les 5 premiers sont retenus)."
        }

        val finalSelection = combined.take(5).sorted()
        val currentDraws = draws.value
        if (currentDraws.isNotEmpty()) {
            analyzeUserProposedNumbers(finalSelection, currentDraws)
        } else {
            analyzeUserProposedNumbersFromHistory(finalSelection)
        }
        return true
    }

    fun removeUserProposedNumber(number: Int) {
        val updated = _userProposedNumbers.value.filter { it != number }
        _userProposedNumbers.value = updated
        _userNumbersAiReport.value = null
        if (updated.isEmpty()) {
            _userNumbersAnalysis.value = null
        } else {
            val currentDraws = draws.value
            if (currentDraws.isNotEmpty()) {
                _userNumbersAnalysis.value = LotoStatsCalculator.analyzeUserProposedNumbers(updated, currentDraws)
            } else {
                analyzeUserProposedNumbersFromHistory(updated)
            }
        }
    }

    fun clearUserProposedNumbers() {
        _userProposedNumbers.value = emptyList()
        _userNumbersAnalysis.value = null
        _userNumbersAiReport.value = null
    }

    fun requestAiAnalysisForUserNumbers() {
        val currentAnalysis = _userNumbersAnalysis.value
        if (currentAnalysis == null) {
            snackbarMessage.value = "Analysez d'abord vos chiffres avant de demander une lecture descriptive."
            return
        }
        viewModelScope.launch {
            isAnalyzingUserNumbersWithAi.value = true
            try {
                val currentSource = sources.value.find { it.id == _selectedSourceId.value }
                val sourceName = currentSource?.name ?: "Niger Loto (CSV intégré)"
                val result = aiService.analyzeUserNumbers(
                    analysis = currentAnalysis,
                    recentDraws = draws.value,
                    sourceName = sourceName
                )
                result.onSuccess { outcome ->
                    _userNumbersAiReport.value = outcome.reportText
                    outcome.statusNotice?.let { snackbarMessage.value = it }
                }.onFailure { err ->
                    snackbarMessage.value = "Erreur IA : ${err.localizedMessage}"
                }
            } finally {
                isAnalyzingUserNumbersWithAi.value = false
            }
        }
    }

    fun saveUserProposedNumbersForTracking() {
        val analysis = _userNumbersAnalysis.value
        if (analysis == null || analysis.numbers.isEmpty()) {
            snackbarMessage.value = "Sélectionnez et analysez vos chiffres d'abord."
            return
        }
        val targetDate = LotoStatsCalculator.nextDrawTargetDate(draws.value)

        val entity = ProposedCombination(
            sourceId = _selectedSourceId.value,
            targetDateString = targetDate,
            rank = 0,
            numbersCsv = analysis.numbers.joinToString(","),
            scorePercent = analysis.statisticalScorePercent,
            weightsSummary = "Perso ${analysis.gameTypeLabel}",
            evaluated = false
        )

        viewModelScope.launch {
            repository.saveDailyPropositions(listOf(entity), PropositionReplaceMode.USER_CUSTOM)
            snackbarMessage.value =
                "Sélection (${analysis.numbers.joinToString(" - ")}) archivée pour comparaison le $targetDate."
        }
    }
}
