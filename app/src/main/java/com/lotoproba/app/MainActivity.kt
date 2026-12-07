package com.lotoproba.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lotoproba.app.ui.LotoViewModel
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.dialogs.AddDrawDialog
import com.lotoproba.app.ui.dialogs.AddSourceDialog
import com.lotoproba.app.ui.dialogs.ImportReportDialog
import com.lotoproba.app.ui.dialogs.ManualImportDialog
import com.lotoproba.app.ui.screens.AiScreen
import com.lotoproba.app.ui.screens.CombinationsScreen
import com.lotoproba.app.ui.screens.DrawsScreen
import com.lotoproba.app.ui.screens.HistoricalPerformanceScreen
import com.lotoproba.app.ui.screens.LogisticLabScreen
import com.lotoproba.app.ui.screens.MoreHubScreen
import com.lotoproba.app.ui.screens.MoreSection
import com.lotoproba.app.ui.screens.NapScreen
import com.lotoproba.app.ui.screens.RandomnessAuditScreen
import com.lotoproba.app.ui.screens.SourcesScreen
import com.lotoproba.app.ui.screens.StatsScreen
import com.lotoproba.app.ui.screens.TrackingScreen
import com.lotoproba.app.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LotoViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                val snackbarHostState = remember { SnackbarHostState() }
                val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

                LaunchedEffect(snackbarMessage) {
                    snackbarMessage?.let {
                        snackbarHostState.showSnackbar(it)
                        viewModel.clearSnackbar()
                    }
                }

                val sources by viewModel.sources.collectAsStateWithLifecycle()
                val selectedSourceId by viewModel.selectedSourceId.collectAsStateWithLifecycle()
                val draws by viewModel.draws.collectAsStateWithLifecycle()
                val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
                val dailySyncEnabled by viewModel.dailySyncEnabled.collectAsStateWithLifecycle()
                val syncNotificationsEnabled by viewModel.syncNotificationsEnabled.collectAsStateWithLifecycle()
                val lastSyncText by viewModel.lastSyncText.collectAsStateWithLifecycle()

                val numberStats by viewModel.numberStats.collectAsStateWithLifecycle()
                val numberFrequencies01To90 by viewModel.numberFrequencies01To90.collectAsStateWithLifecycle()
                val topPairs by viewModel.topPairs.collectAsStateWithLifecycle()
                val topTrios by viewModel.topTrios.collectAsStateWithLifecycle()
                val pairsAndTriosAnalysis by viewModel.pairsAndTriosAnalysis.collectAsStateWithLifecycle()
                val pairTrioLimit by viewModel.pairTrioLimit.collectAsStateWithLifecycle()
                val gapAndColdAnalysis by viewModel.gapAndColdAnalysis.collectAsStateWithLifecycle()
                val recentWindowSize by viewModel.recentWindowSize.collectAsStateWithLifecycle()
                val chiSquareResult by viewModel.chiSquareResult.collectAsStateWithLifecycle()
                val generatedCombinations by viewModel.generatedCombinations.collectAsStateWithLifecycle()
                val weightRecent by viewModel.weightRecent.collectAsStateWithLifecycle()
                val weightGlobal by viewModel.weightGlobal.collectAsStateWithLifecycle()
                val weightGap by viewModel.weightGap.collectAsStateWithLifecycle()
                val selectedNumberForCurve by viewModel.selectedNumberForCurve.collectAsStateWithLifecycle()
                val allTrackedCombinations by viewModel.allTrackedCombinations.collectAsStateWithLifecycle()
                val trackingSummary by viewModel.trackingSummary.collectAsStateWithLifecycle()
                val isCalculatingRetroTest by viewModel.isCalculatingRetroTest.collectAsStateWithLifecycle()

                val dailyNapPackage by viewModel.dailyNapPackage.collectAsStateWithLifecycle()
                val userProposedNumbers by viewModel.userProposedNumbers.collectAsStateWithLifecycle()
                val userNumbersAnalysis by viewModel.userNumbersAnalysis.collectAsStateWithLifecycle()
                val userNumbersAiReport by viewModel.userNumbersAiReport.collectAsStateWithLifecycle()
                val isAnalyzingUserNumbersWithAi by viewModel.isAnalyzingUserNumbersWithAi.collectAsStateWithLifecycle()
                val showManualImport by viewModel.showManualImportDialog.collectAsStateWithLifecycle()
                val showAddDraw by viewModel.showAddDrawDialog.collectAsStateWithLifecycle()
                val showAddSource by viewModel.showAddSourceDialog.collectAsStateWithLifecycle()
                val importReport by viewModel.importReport.collectAsStateWithLifecycle()
                val editingSource by viewModel.editingSource.collectAsStateWithLifecycle()
                val sourceTestState by viewModel.sourceTestState.collectAsStateWithLifecycle()

                val customApiKey by viewModel.customApiKey.collectAsStateWithLifecycle()
                val isApiKeyConfigured by viewModel.isApiKeyConfigured.collectAsStateWithLifecycle()
                val isAiGenerating by viewModel.isAiGenerating.collectAsStateWithLifecycle()
                val isAiEvaluating by viewModel.isAiEvaluating.collectAsStateWithLifecycle()
                val aiEvaluations by viewModel.aiEvaluations.collectAsStateWithLifecycle()
                val latestAiSummary by viewModel.latestAiSummary.collectAsStateWithLifecycle()

                val auditReport by viewModel.auditReport.collectAsStateWithLifecycle()
                val isAuditLoading by viewModel.isAuditLoading.collectAsStateWithLifecycle()
                val historicalPerformanceReport by viewModel.historicalPerformanceReport.collectAsStateWithLifecycle()
                val isHistoricalPerformanceLoading by viewModel.isHistoricalPerformanceLoading.collectAsStateWithLifecycle()
                val labResult by viewModel.labResult.collectAsStateWithLifecycle()
                val isLabRunning by viewModel.isLabRunning.collectAsStateWithLifecycle()
                val labProgress by viewModel.labProgress.collectAsStateWithLifecycle()
                val labHistory by viewModel.labHistory.collectAsStateWithLifecycle()

                // 0: Résultats, 1: NAP 1-2-3, 2: Statistiques, 3: Suivi, 4: Plus
                var currentTab by rememberSaveable { mutableIntStateOf(0) }
                var currentMoreSection by rememberSaveable { mutableStateOf(MoreSection.HUB) }

                val currentSource = sources.find { it.id == selectedSourceId }

                BackHandler(enabled = currentTab == 4 && currentMoreSection != MoreSection.HUB) {
                    currentMoreSection = MoreSection.HUB
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = "LotoProba",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = when (currentTab) {
                                        0 -> "Résultats & Tirages"
                                        1 -> "Synthèse NAP 1-2-3"
                                        2 -> "Statistiques & χ²"
                                        3 -> "Suivi statistique"
                                        else -> when (currentMoreSection) {
                                            MoreSection.HUB -> "Plus d'outils"
                                            MoreSection.RANDOMNESS_AUDIT -> "Audit du hasard"
                                            MoreSection.HISTORICAL_PERFORMANCE -> "Performance vs hasard"
                                            MoreSection.AI_LAB -> "Laboratoire IA"
                                            MoreSection.COMBINATIONS -> "Combinaisons pondérées"
                                            MoreSection.AI_ANALYST -> "Analyste IA"
                                            MoreSection.SOURCES -> "Sources & CSV"
                                        }
                                    }
                                    Text(
                                        text = subtitle,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(horizontal = 14.dp)
                                            .size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    IconButton(
                                        onClick = { viewModel.refreshCurrentSourceWeb() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("topbar_refresh_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Actualiser la source active",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                icon = {
                                    Icon(
                                        AppIcons.FormatListNumbered,
                                        contentDescription = "Résultats"
                                    )
                                },
                                label = {
                                    Text(
                                        "Résultats",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (currentTab == 0) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = { currentTab = 1 },
                                icon = {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = "NAP 1-2-3"
                                    )
                                },
                                label = {
                                    Text(
                                        "NAP 1-2-3",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (currentTab == 1) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = {
                                    Icon(
                                        AppIcons.Analytics,
                                        contentDescription = "Stats"
                                    )
                                },
                                label = {
                                    Text(
                                        "Stats",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (currentTab == 2) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            NavigationBarItem(
                                selected = currentTab == 3,
                                onClick = { currentTab = 3 },
                                icon = {
                                    Icon(
                                        AppIcons.FactCheck,
                                        contentDescription = "Suivi"
                                    )
                                },
                                label = {
                                    Text(
                                        "Suivi",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (currentTab == 3) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            NavigationBarItem(
                                selected = currentTab == 4,
                                onClick = {
                                    if (currentTab == 4) {
                                        currentMoreSection = MoreSection.HUB
                                    } else {
                                        currentTab = 4
                                    }
                                },
                                icon = {
                                    Icon(
                                        AppIcons.MoreHoriz,
                                        contentDescription = "Plus"
                                    )
                                },
                                label = {
                                    Text(
                                        "Plus",
                                        fontSize = 10.5.sp,
                                        fontWeight = if (currentTab == 4) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                        ) {
                            when (currentTab) {
                                0 -> DrawsScreen(
                                    sources = sources,
                                    selectedSourceId = selectedSourceId,
                                    draws = draws,
                                    isRefreshing = isRefreshing,
                                    lastSyncText = lastSyncText,
                                    onSelectSource = { viewModel.selectSource(it) },
                                    onRefreshWeb = { viewModel.refreshCurrentSourceWeb() },
                                    onOpenManualImport = { viewModel.showManualImportDialog.value = true },
                                    onOpenAddDraw = { viewModel.showAddDrawDialog.value = true },
                                    onOpenAddSource = {
                                        viewModel.editingSource.value = null
                                        viewModel.clearSourceTestState()
                                        viewModel.showAddSourceDialog.value = true
                                    },
                                    onEditCurrentSource = { source ->
                                        viewModel.editingSource.value = source
                                        viewModel.clearSourceTestState()
                                        viewModel.showAddSourceDialog.value = true
                                    },
                                    onExportCsv = { viewModel.exportDrawsCsv() },
                                    onDeleteDraw = { viewModel.deleteDraw(it) }
                                )

                                1 -> NapScreen(
                                    napPackage = dailyNapPackage,
                                    onSaveForTracking = { viewModel.saveTodayNapPropositions() },
                                    userProposedNumbers = userProposedNumbers,
                                    userNumbersAnalysis = userNumbersAnalysis,
                                    userNumbersAiReport = userNumbersAiReport,
                                    isAnalyzingUserNumbersWithAi = isAnalyzingUserNumbersWithAi,
                                    onSubmitUserNumbers = { viewModel.submitUserNumbersInput(it) },
                                    onRemoveUserNumber = { viewModel.removeUserProposedNumber(it) },
                                    onClearUserNumbers = { viewModel.clearUserProposedNumbers() },
                                    onRequestAiAnalysisForUserNumbers = { viewModel.requestAiAnalysisForUserNumbers() },
                                    onSaveUserNumbersForTracking = { viewModel.saveUserProposedNumbersForTracking() }
                                )

                                2 -> StatsScreen(
                                    stats = numberStats,
                                    draws = draws,
                                    topPairs = topPairs,
                                    topTrios = topTrios,
                                    chiSquareResult = chiSquareResult,
                                    selectedNumberForCurve = selectedNumberForCurve,
                                    onSelectNumberForCurve = { viewModel.selectNumberForCurve(it) },
                                    frequencies01To90 = numberFrequencies01To90,
                                    onRecalculateFrequencies01To90 = { viewModel.calculateNumberFrequencies01To90() },
                                    pairsAndTriosAnalysis = pairsAndTriosAnalysis,
                                    pairTrioLimit = pairTrioLimit,
                                    onSelectPairTrioLimit = { viewModel.updatePairTrioLimit(it) },
                                    onRecalculatePairsAndTrios = { viewModel.analyzePairsAndTriosFromHistory() },
                                    gapAndColdAnalysis = gapAndColdAnalysis,
                                    recentWindowSize = recentWindowSize,
                                    onSelectRecentWindowSize = { viewModel.updateRecentWindowSize(it) },
                                    onRecalculateGapsAndCold = { viewModel.calculateGapsAndLeastRecentFromHistory() },
                                    onRecalculateChiSquare = { viewModel.runChiSquareEquityTestFromHistory() }
                                )

                                3 -> TrackingScreen(
                                    trackedCombinations = allTrackedCombinations,
                                    summary = trackingSummary,
                                    isCalculatingRetroTest = isCalculatingRetroTest,
                                    onRecalculateRetroTest = { viewModel.recalculateRetroTest30Days() }
                                )

                                else -> when (currentMoreSection) {
                                    MoreSection.HUB -> MoreHubScreen(
                                        activeSourceName = currentSource?.name ?: "Niger Loto (CSV intégré)",
                                        sourcesCount = sources.size,
                                        lastSyncText = lastSyncText,
                                        isAiConfigured = isApiKeyConfigured,
                                        onOpenCombinations = { currentMoreSection = MoreSection.COMBINATIONS },
                                        onOpenAiAnalyst = { currentMoreSection = MoreSection.AI_ANALYST },
                                        onOpenSources = { currentMoreSection = MoreSection.SOURCES },
                                        onOpenRandomnessAudit = { currentMoreSection = MoreSection.RANDOMNESS_AUDIT },
                                        onOpenHistoricalPerformance = { currentMoreSection = MoreSection.HISTORICAL_PERFORMANCE },
                                        onOpenAiLab = { currentMoreSection = MoreSection.AI_LAB }
                                    )

                                    MoreSection.RANDOMNESS_AUDIT -> Column(modifier = Modifier.fillMaxSize()) {
                                        SubSectionBackHeader(
                                            title = "Audit du hasard",
                                            onBack = { currentMoreSection = MoreSection.HUB }
                                        )
                                        RandomnessAuditScreen(
                                            report = auditReport,
                                            isLoading = isAuditLoading,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    MoreSection.HISTORICAL_PERFORMANCE -> Column(modifier = Modifier.fillMaxSize()) {
                                        SubSectionBackHeader(
                                            title = "Performance vs hasard",
                                            onBack = { currentMoreSection = MoreSection.HUB }
                                        )
                                        HistoricalPerformanceScreen(
                                            report = historicalPerformanceReport,
                                            isLoading = isHistoricalPerformanceLoading,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    MoreSection.AI_LAB -> Column(modifier = Modifier.fillMaxSize()) {
                                        SubSectionBackHeader(
                                            title = "Laboratoire IA",
                                            onBack = { currentMoreSection = MoreSection.HUB }
                                        )
                                        LogisticLabScreen(
                                            totalDrawsAvailable = draws.size,
                                            result = labResult,
                                            isRunning = isLabRunning,
                                            progress = labProgress,
                                            history = labHistory,
                                            onRunExperiment = { viewModel.runLogisticLabExperiment() },
                                            onCancelExperiment = { viewModel.cancelLogisticLabExperiment() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    MoreSection.COMBINATIONS -> Column(modifier = Modifier.fillMaxSize()) {
                                        SubSectionBackHeader(
                                            title = "Combinaisons pondérées",
                                            onBack = { currentMoreSection = MoreSection.HUB }
                                        )
                                        CombinationsScreen(
                                            combinations = generatedCombinations,
                                            weightRecent = weightRecent,
                                            weightGlobal = weightGlobal,
                                            weightGap = weightGap,
                                            onWeightsChanged = { r, g, gap -> viewModel.updateWeights(r, g, gap) },
                                            onSaveForTracking = { viewModel.saveTodayPropositions() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    MoreSection.AI_ANALYST -> Column(modifier = Modifier.fillMaxSize()) {
                                        SubSectionBackHeader(
                                            title = "Analyste IA",
                                            onBack = { currentMoreSection = MoreSection.HUB }
                                        )
                                        AiScreen(
                                            customApiKey = customApiKey,
                                            isKeyConfigured = isApiKeyConfigured,
                                            isAiGenerating = isAiGenerating,
                                            isAiEvaluating = isAiEvaluating,
                                            latestSummary = latestAiSummary,
                                            aiEvaluations = aiEvaluations,
                                            latestDraw = draws.firstOrNull(),
                                            onSaveApiKey = { viewModel.saveCustomApiKey(it) },
                                            onClearApiKey = { viewModel.clearCustomApiKey() },
                                            onGenerateSummary = { viewModel.generateAiSummary() },
                                            onEvaluateLatestDraw = { viewModel.evaluateLatestDrawWithAi() },
                                            onDeleteEvaluation = { viewModel.deleteAiEvaluation(it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    MoreSection.SOURCES -> Column(modifier = Modifier.fillMaxSize()) {
                                        SubSectionBackHeader(
                                            title = "Sources & CSV",
                                            onBack = { currentMoreSection = MoreSection.HUB }
                                        )
                                        SourcesScreen(
                                            sources = sources,
                                            selectedSourceId = selectedSourceId,
                                            lastSyncText = lastSyncText,
                                            dailySyncEnabled = dailySyncEnabled,
                                            syncNotificationsEnabled = syncNotificationsEnabled,
                                            onToggleDailySync = { viewModel.setDailySyncEnabled(it) },
                                            onToggleSyncNotifications = { viewModel.setSyncNotificationsEnabled(it) },
                                            onSelectSource = { viewModel.selectSource(it) },
                                            onAddSource = {
                                                viewModel.editingSource.value = null
                                                viewModel.clearSourceTestState()
                                                viewModel.showAddSourceDialog.value = true
                                            },
                                            onEditSource = { source ->
                                                viewModel.editingSource.value = source
                                                viewModel.clearSourceTestState()
                                                viewModel.showAddSourceDialog.value = true
                                            },
                                            onDeleteSource = { viewModel.deleteSource(it) },
                                            onRefreshSource = { viewModel.refreshCurrentSourceWeb() },
                                            onResetSampleData = { viewModel.resetSampleData() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showManualImport) {
                    ManualImportDialog(
                        onDismiss = { viewModel.showManualImportDialog.value = false },
                        onImport = { text -> viewModel.importManualText(text) }
                    )
                }

                if (showAddDraw) {
                    AddDrawDialog(
                        onDismiss = { viewModel.showAddDrawDialog.value = false },
                        onConfirm = { date, n1, n2, n3, n4, n5, name ->
                            viewModel.addSingleDraw(date, n1, n2, n3, n4, n5, name)
                        }
                    )
                }

                if (showAddSource) {
                    AddSourceDialog(
                        sourceToEdit = editingSource,
                        testState = sourceTestState,
                        onTestSource = { url, preset ->
                            viewModel.testSourceConnection(url, preset)
                        },
                        onDismiss = {
                            viewModel.showAddSourceDialog.value = false
                            viewModel.editingSource.value = null
                            viewModel.clearSourceTestState()
                        },
                        onSave = { name, country, url, preset ->
                            viewModel.saveSource(name, country, url, preset)
                        }
                    )
                }

                importReport?.let { report ->
                    ImportReportDialog(
                        report = report,
                        onDismiss = { viewModel.clearImportReport() }
                    )
                }
            }
        }
    }
}

@Composable
private fun SubSectionBackHeader(
    title: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onBack)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("more_subscreen_back_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.ChevronLeft,
                contentDescription = "Retour vers Plus",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Plus",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = " / $title",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider()
    }
}
