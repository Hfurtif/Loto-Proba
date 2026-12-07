package com.lotoproba.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.stats.DailyPerformancePoint
import com.lotoproba.app.stats.HalfComparisonSummary
import com.lotoproba.app.stats.HistoricalPerformanceAnalyzer
import com.lotoproba.app.stats.HistoricalPerformanceReport
import com.lotoproba.app.stats.MonthlyPerformanceBar
import com.lotoproba.app.ui.components.StatsHonestyBanner
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoricalPerformanceScreen(
    report: HistoricalPerformanceReport?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = lotoSemanticColors()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("historical_performance_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "perf_banner") {
            StatsHonestyBanner()
        }

        if (isLoading || report == null) {
            item(key = "perf_loading") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Évaluation hors-échantillon en cours (à partir du 60e tirage)...",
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

        if (report != null && !report.hasEnoughDraws) {
            item(key = "perf_not_enough") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.warningContainer)
                ) {
                    Text(
                        text = report.verdictText,
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.warningTitle
                    )
                }
            }
        } else if (report != null) {
            // Verdict & Moyenne globale + IC 95 %
            item(key = "perf_verdict_card") {
                val (bgColor, titleColor) = if (report.isWithinChanceInterval) {
                    colors.infoContainer to colors.infoTitle
                } else {
                    colors.warningContainer to colors.warningTitle
                }
                val lowerBound = (report.chanceExpectedMean - report.margin95).coerceAtLeast(0.0)
                val upperBound = report.chanceExpectedMean + report.margin95

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_verdict_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = bgColor)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = report.verdictText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = titleColor,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Combinaison n°1 recalculée chaque jour avec les seuls tirages antérieurs (${report.weightsSummary}) sur ${report.evaluatedCount} jours (à partir du 60e tirage).",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = titleColor.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Moyenne observée / jour",
                                    fontSize = 11.sp,
                                    color = titleColor.copy(alpha = 0.8f),
                                    maxLines = 1
                                )
                                Text(
                                    text = "${"%.4f".format(report.globalMeanMatches)} ± ${"%.4f".format(report.margin95)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = colors.infoAccent,
                                    maxLines = 1
                                )
                            }

                            Column {
                                Text(
                                    text = "Référence du hasard (IC 95 %)",
                                    fontSize = 11.sp,
                                    color = titleColor.copy(alpha = 0.8f),
                                    maxLines = 1
                                )
                                Text(
                                    text = "0,2747 [${"%.3f".format(lowerBound)} ; ${"%.3f".format(upperBound)}]",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = colors.successAccent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Comparaison 1re moitié vs 2e moitié
            item(key = "perf_halves_card") {
                val delta = report.halfComparison.secondHalfMean - report.halfComparison.firstHalfMean
                val deltaSign = if (delta >= 0.0) "+" else ""
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_halves_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Évolution 1re moitié vs 2e moitié",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Si l'indice s'améliorait avec davantage d'historique, la 2e moitié dépasserait durablement la 1re.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = "1re moitié (${report.halfComparison.firstHalfCount} j.)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "%.4f".format(report.halfComparison.firstHalfMean),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Column {
                                Text(
                                    text = "2e moitié (${report.halfComparison.secondHalfCount} j.)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "%.4f".format(report.halfComparison.secondHalfMean),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Column {
                                Text(
                                    text = "Écart (2e - 1re)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$deltaSign${"%.4f".format(delta)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Graphique en barres par mois (Canvas Compose)
            item(key = "perf_monthly_chart") {
                MonthlyBarsChartCard(
                    bars = report.monthlyBars,
                    chanceLine = report.chanceExpectedMean
                )
            }

            // Courbe cumulée dans le temps avec bande de confiance à 95 %
            item(key = "perf_cumulative_chart") {
                CumulativeCurveChartCard(
                    points = report.dailyPoints,
                    chanceLine = report.chanceExpectedMean
                )
            }

            // Analyse NAP 1 (meilleur numéro seul vs 5/91 = 0,0549)
            item(key = "perf_nap1_card") {
                val nap1Lower = (report.nap1ChanceExpected - report.nap1Margin95).coerceAtLeast(0.0)
                val nap1Upper = report.nap1ChanceExpected + report.nap1Margin95
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_nap1_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Comparaison au hasard — NAP 1 (1 numéro)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Observé NAP 1 / jour",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${"%.4f".format(report.nap1MeanMatches)} ± ${"%.4f".format(report.nap1Margin95)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.5.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Column {
                                Text(
                                    text = "Attente hasard (5/91)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "0,0549 [${"%.3f".format(nap1Lower)} ; ${"%.3f".format(nap1Upper)}]",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colors.successAccent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "1re moitié : ${"%.4f".format(report.nap1HalfComparison.firstHalfMean)} • 2e moitié : ${"%.4f".format(report.nap1HalfComparison.secondHalfMean)}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyBarsChartCard(
    bars: List<MonthlyPerformanceBar>,
    chanceLine: Double
) {
    val barColor = MaterialTheme.colorScheme.primary
    val chanceColor = lotoSemanticColors().successAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_monthly_chart"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Moyenne mensuelle des numéros en commun",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ChartLegendItem(color = barColor, label = "Moyenne du mois")
                ChartLegendItem(color = chanceColor, label = "Hasard (0,2747)")
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (bars.isEmpty()) {
                Text(
                    text = "Pas assez de mois évalués pour tracer le graphique.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxVal = maxOf(
                    bars.maxOf { it.averageMatches },
                    chanceLine * 1.4,
                    0.55
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val leftPad = 6.dp.toPx()
                    val rightPad = 6.dp.toPx()
                    val topPad = 8.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val chartW = (w - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

                    // Lignes horizontales de repère
                    drawLine(
                        color = gridColor,
                        start = Offset(leftPad, topPad + chartH),
                        end = Offset(leftPad + chartW, topPad + chartH),
                        strokeWidth = 1.dp.toPx()
                    )

                    val slotW = chartW / bars.size.toFloat()
                    val barW = (slotW * 0.68f).coerceAtLeast(2f)

                    bars.forEachIndexed { idx, bar ->
                        val ratio = (bar.averageMatches / maxVal).toFloat().coerceIn(0f, 1f)
                        val barH = ratio * chartH
                        val x = leftPad + idx * slotW + (slotW - barW) / 2f
                        val y = topPad + chartH - barH
                        drawRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH)
                        )
                    }

                    // Ligne horizontale du hasard (0.2747)
                    val chanceY = topPad + chartH * (1f - (chanceLine / maxVal).toFloat().coerceIn(0f, 1f))
                    drawLine(
                        color = chanceColor,
                        start = Offset(leftPad, chanceY),
                        end = Offset(leftPad + chartW, chanceY),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = bars.first().monthKey,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "${bars.size} mois • Max : ${"%.2f".format(bars.maxOf { it.averageMatches })}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = bars.last().monthKey,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CumulativeCurveChartCard(
    points: List<DailyPerformancePoint>,
    chanceLine: Double
) {
    val curveColor = MaterialTheme.colorScheme.primary
    val bandColor = lotoSemanticColors().successAccent.copy(alpha = 0.20f)
    val chanceColor = lotoSemanticColors().successAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_cumulative_chart"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Moyenne cumulée dans le temps",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ChartLegendItem(color = curveColor, label = "Moyenne cumulée")
                ChartLegendItem(color = chanceColor, label = "Hasard ± IC 95 %")
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (points.size < 2) {
                Text(
                    text = "Pas assez de points pour tracer la courbe cumulée.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Sous-échantillonnage léger pour des tracés fluides si historique long
                val step = (points.size / 180).coerceAtLeast(1)
                val sampled = points.filterIndexed { idx, _ -> idx % step == 0 || idx == points.lastIndex }

                val minY = 0.0
                val maxY = maxOf(
                    sampled.maxOf { maxOf(it.cumulativeMean, it.bandUpper95) },
                    chanceLine * 1.5,
                    0.50
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val leftPad = 6.dp.toPx()
                    val rightPad = 6.dp.toPx()
                    val topPad = 8.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val chartW = (w - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

                    fun yFor(value: Double): Float {
                        val norm = ((value - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f)
                        return topPad + chartH * (1f - norm)
                    }

                    fun xFor(index: Int): Float {
                        return leftPad + chartW * (index.toFloat() / (sampled.size - 1).coerceAtLeast(1).toFloat())
                    }

                    // Axe inférieur
                    drawLine(
                        color = gridColor,
                        start = Offset(leftPad, topPad + chartH),
                        end = Offset(leftPad + chartW, topPad + chartH),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Bande de confiance à 95 % autour de 0,2747
                    val bandPath = Path().apply {
                        sampled.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val yUp = yFor(pt.bandUpper95)
                            if (idx == 0) moveTo(x, yUp) else lineTo(x, yUp)
                        }
                        for (idx in sampled.indices.reversed()) {
                            val x = xFor(idx)
                            val yLow = yFor(sampled[idx].bandLower95)
                            lineTo(x, yLow)
                        }
                        close()
                    }
                    drawPath(path = bandPath, color = bandColor)

                    // Ligne du hasard (0,2747)
                    val chanceY = yFor(chanceLine)
                    drawLine(
                        color = chanceColor,
                        start = Offset(leftPad, chanceY),
                        end = Offset(leftPad + chartW, chanceY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    // Courbe de la moyenne cumulée observée
                    val curvePath = Path().apply {
                        sampled.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val y = yFor(pt.cumulativeMean)
                            if (idx == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(
                        path = curvePath,
                        color = curveColor,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = points.first().dateString,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "Échelle Y : 0,00 – ${"%.2f".format(maxY)}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = points.last().dateString,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Perf 320dp 1.5x")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Perf Sombre")
@Composable
private fun HistoricalPerformancePreview() {
    MyApplicationTheme {
        HistoricalPerformanceScreen(
            report = HistoricalPerformanceReport(
                totalDrawsAvailable = 722,
                evaluatedCount = 663,
                hasEnoughDraws = true,
                weightsSummary = "Réc:40% | Glob:30% | Ret:30%",
                globalMeanMatches = 0.2715,
                margin95 = 0.0379,
                chanceExpectedMean = HistoricalPerformanceAnalyzer.CHANCE_EXPECTED_TOP5,
                verdictText = "Dans la marge du hasard",
                isWithinChanceInterval = true,
                halfComparison = HalfComparisonSummary(331, 0.268, 332, 0.274),
                nap1MeanMatches = 0.0528,
                nap1Margin95 = 0.0173,
                nap1ChanceExpected = HistoricalPerformanceAnalyzer.CHANCE_EXPECTED_NAP1,
                nap1HalfComparison = HalfComparisonSummary(331, 0.051, 332, 0.054),
                monthlyBars = listOf(
                    MonthlyPerformanceBar("2025-01", 30, 0.23),
                    MonthlyPerformanceBar("2025-02", 28, 0.31),
                    MonthlyPerformanceBar("2025-03", 31, 0.26)
                ),
                dailyPoints = listOf(
                    DailyPerformancePoint(60, "2025-01-01", listOf(1, 2, 3, 4, 5), listOf(2, 10, 20, 30, 40), 1, 0.35, 0.15, 0.40, 1, false),
                    DailyPerformancePoint(61, "2025-01-02", listOf(1, 2, 3, 4, 5), listOf(11, 12, 20, 30, 40), 0, 0.28, 0.18, 0.37, 1, false)
                )
            ),
            isLoading = false
        )
    }
}
