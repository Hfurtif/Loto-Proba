package com.lotoproba.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.stats.AuditBadge
import com.lotoproba.app.stats.AuditHistoryPoint
import com.lotoproba.app.stats.AuditLight
import com.lotoproba.app.stats.AuditTestResult
import com.lotoproba.app.stats.RandomnessAudit
import com.lotoproba.app.stats.RandomnessAuditReport
import com.lotoproba.app.stats.TemporalRegularityResult
import com.lotoproba.app.ui.components.StatsHonestyBanner
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RandomnessAuditScreen(
    report: RandomnessAuditReport?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = lotoSemanticColors()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("randomness_audit_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "audit_banner") {
            StatsHonestyBanner()
        }

        if (isLoading || report == null) {
            item(key = "audit_loading") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Calcul de l'audit statistique en cours...",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (report != null) {
            item(key = "audit_global_light") {
                val (bgColor, dotColor, titleColor) = when (report.globalLight) {
                    AuditLight.GREEN -> Triple(
                        colors.successContainer,
                        colors.successAccent,
                        colors.successText
                    )
                    AuditLight.ORANGE -> Triple(
                        colors.warningContainer,
                        colors.warningBorder,
                        colors.warningTitle
                    )
                    AuditLight.RED -> Triple(
                        colors.errorContainer,
                        colors.errorBody,
                        colors.errorTitle
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_global_light_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = bgColor)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = report.globalLight.label,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = titleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Tirages analysés : ${report.totalDrawsAnalyzed}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Plus petite p-valeur (a, b, c) : ${formatAuditPValue(report.minCorePValue)}",
                                fontSize = 12.sp,
                                color = titleColor.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "audit_test_a") {
                AuditTestCard(result = report.frequencyChiSquare)
            }

            item(key = "audit_test_b") {
                AuditTestCard(result = report.rankMeanMultivariate)
            }

            item(key = "audit_test_c") {
                AuditTestCard(result = report.consecutiveRepetition)
            }

            item(key = "audit_test_d") {
                TemporalRegularityCard(result = report.temporalRegularity)
            }

            item(key = "audit_timeline") {
                AuditTimelineCard(history = report.timelineHistory)
            }

            item(key = "audit_permanent_note") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_permanent_note"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.infoContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = colors.infoAccent,
                            modifier = Modifier
                                .size(20.dp)
                                .padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = report.permanentNote,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = colors.infoTitle
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuditTestCard(result: AuditTestResult) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_card_${result.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = result.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                AuditBadgeChip(badge = result.badge)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = result.explanation,
                fontSize = 12.sp,
                lineHeight = 16.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column {
                    Text(
                        text = result.statisticLabel,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "%.3f".format(result.statisticValue),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }

                Column {
                    Text(
                        text = "p-valeur",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatAuditPValue(result.pValue),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemporalRegularityCard(result: TemporalRegularityResult) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_card_temporal"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = result.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                AuditBadgeChip(badge = result.badge)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = result.explanation,
                fontSize = 12.sp,
                lineHeight = 16.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text(
                        text = "1re moitié (${result.firstHalfCount} tirages)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "χ² = ${"%.2f".format(result.firstHalfChi2)} • p = ${formatAuditPValue(result.firstHalfPValue)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column {
                    Text(
                        text = "2e moitié (${result.secondHalfCount} tirages)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "χ² = ${"%.2f".format(result.secondHalfChi2)} • p = ${formatAuditPValue(result.secondHalfPValue)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditTimelineCard(history: List<AuditHistoryPoint>) {
    val colors = lotoSemanticColors()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_timeline_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Évolution du voyant (tous les 30 tirages)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Recalcul cumulé sur les tranches de 30 tirages : permet de voir si un éventuel écart est passager ou durable.",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (history.isEmpty()) {
                Text(
                    text = "Au moins 30 tirages sont nécessaires pour afficher la frise cumulée.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    itemsIndexed(
                        items = history,
                        key = { _, pt -> pt.drawCount }
                    ) { _, point ->
                        val dotColor = when (point.light) {
                            AuditLight.GREEN -> colors.successAccent
                            AuditLight.ORANGE -> colors.warningBorder
                            AuditLight.RED -> colors.errorBody
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${point.drawCount}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditBadgeChip(badge: AuditBadge) {
    val colors = lotoSemanticColors()
    val (bg, fg) = when (badge) {
        AuditBadge.NORMAL -> colors.successContainer to colors.successText
        AuditBadge.WATCH -> colors.warningContainer to colors.warningTitle
        AuditBadge.ABNORMAL -> colors.errorContainer to colors.errorTitle
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = badge.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatAuditPValue(p: Double): String {
    return if (p < 0.0001) {
        "%.2e".format(p)
    } else {
        "%.4f".format(p)
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Audit 320dp 1.5x")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Audit Sombre")
@Composable
private fun RandomnessAuditPreview() {
    MyApplicationTheme {
        RandomnessAuditScreen(
            report = RandomnessAuditReport(
                totalDrawsAnalyzed = 722,
                hasEnoughDraws = true,
                globalLight = AuditLight.GREEN,
                minCorePValue = 0.0606,
                frequencyChiSquare = AuditTestResult(
                    id = "chi_square_freq",
                    title = "a) χ² des fréquences (0 à 90)",
                    explanation = "Compare les fréquences observées à l'attente théorique.",
                    statisticLabel = "χ² (dl = 90)",
                    statisticValue = 111.673,
                    pValue = 0.0606,
                    badge = AuditBadge.NORMAL
                ),
                rankMeanMultivariate = AuditTestResult(
                    id = "rank_mean_q",
                    title = "b) Moyenne par rang (Q multivarié)",
                    explanation = "Vérifie les moyennes conjointes des 5 rangs triés.",
                    statisticLabel = "Q (dl = 5)",
                    statisticValue = 1.783,
                    pValue = 0.8783,
                    badge = AuditBadge.NORMAL
                ),
                consecutiveRepetition = AuditTestResult(
                    id = "consecutive_rep",
                    title = "c) Répétition d'un tirage à l'autre",
                    explanation = "Moyenne observée : 0,2607 (attendu : 0,2747).",
                    statisticLabel = "z (paires = 721)",
                    statisticValue = -0.753,
                    pValue = 0.4514,
                    badge = AuditBadge.NORMAL
                ),
                consecutiveObservedMean = 0.2607,
                consecutiveZScore = -0.753,
                consecutivePairsCount = 721,
                temporalRegularity = TemporalRegularityResult(
                    title = "d) Régularité dans le temps (2 moitiés)",
                    explanation = "Test χ² séparé sur chaque moitié.",
                    firstHalfCount = 361,
                    secondHalfCount = 361,
                    firstHalfChi2 = 96.4,
                    firstHalfPValue = 0.302,
                    secondHalfChi2 = 88.1,
                    secondHalfPValue = 0.537,
                    minPValue = 0.302,
                    badge = AuditBadge.NORMAL
                ),
                permanentNote = RandomnessAudit.PERMANENT_AUDIT_NOTE,
                timelineHistory = listOf(
                    AuditHistoryPoint(30, "2024-12-01", AuditLight.GREEN, 0.42),
                    AuditHistoryPoint(60, "2025-01-01", AuditLight.GREEN, 0.25),
                    AuditHistoryPoint(90, "2025-02-01", AuditLight.ORANGE, 0.008)
                )
            ),
            isLoading = false
        )
    }
}
