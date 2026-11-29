package com.lotoproba.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.data.model.ProposedCombination
import com.lotoproba.app.stats.TrackingSummary
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.components.BallVariant
import com.lotoproba.app.ui.components.LotoBall
import com.lotoproba.app.ui.components.StatsHonestyBanner
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackingScreen(
    trackedCombinations: List<ProposedCombination>,
    summary: TrackingSummary,
    modifier: Modifier = Modifier
) {
    val colors = lotoSemanticColors()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "tracking_honesty_banner") {
            StatsHonestyBanner()
        }

        item(key = "tracking_summary_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.infoContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.Balance, contentDescription = null, tint = colors.infoAccent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bilan cumulé vs Hasard pur",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = colors.infoTitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = "${summary.totalTestedCombinations} sélections évaluées",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.infoMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Moyenne observée", fontSize = 11.sp, color = colors.infoMuted, maxLines = 1)
                            Text(
                                text = "${"%.3f".format(summary.averageMatchesObserved)} correspondance",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = colors.infoAccent,
                                maxLines = 1
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Espérance théorique", fontSize = 11.sp, color = colors.infoMuted, maxLines = 1)
                            Text(
                                text = "0,275 correspondance",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = colors.successAccent,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Répartition observée vs Théorique :",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.infoTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val total = summary.totalTestedCombinations.coerceAtLeast(1)
                    val pct0 = (summary.count0.toDouble() / total) * 100.0
                    val pct1 = (summary.count1.toDouble() / total) * 100.0
                    val pct2 = (summary.count2.toDouble() / total) * 100.0
                    val pct3Plus = (summary.count3Plus.toDouble() / total) * 100.0

                    DistributionRow(
                        label = "0 numéro",
                        observedPct = pct0,
                        theoreticalPct = summary.theoreticalPct0,
                        count = summary.count0
                    )
                    DistributionRow(
                        label = "1 numéro",
                        observedPct = pct1,
                        theoreticalPct = summary.theoreticalPct1,
                        count = summary.count1
                    )
                    DistributionRow(
                        label = "2 numéros",
                        observedPct = pct2,
                        theoreticalPct = summary.theoreticalPct2,
                        count = summary.count2
                    )
                    DistributionRow(
                        label = "3+ numéros",
                        observedPct = pct3Plus,
                        theoreticalPct = summary.theoreticalPct3Plus,
                        count = summary.count3Plus
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.infoSubContainer)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = summary.conclusionText,
                            fontSize = 12.sp,
                            color = colors.infoTitle,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        item(key = "tracking_history_header") {
            Text(
                text = "Historique des comparaisons archivées :",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trackedCombinations.isEmpty()) {
            item(key = "tracking_empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                AppIcons.HourglassEmpty,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aucune sélection archivée pour le moment.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = trackedCombinations,
                key = { it.id }
            ) { item ->
                TrackedCombinationCard(item = item)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DistributionRow(
    label: String,
    observedPct: Double,
    theoreticalPct: Double,
    count: Int
) {
    val colors = lotoSemanticColors()
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = "$label ($count fois)", fontSize = 11.sp, color = colors.infoBody, maxLines = 1)
            Text(
                text = "Obs : ${"%.1f".format(observedPct)} % | Théo : ${"%.1f".format(theoreticalPct)} %",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.infoMuted,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { (observedPct / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = colors.dividerLine.copy(alpha = 0.5f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackedCombinationCard(item: ProposedCombination) {
    val colors = lotoSemanticColors()
    val matchedList = item.getMatchedNumbersList()
    val allNumbers = item.getNumbersList()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Tirage du ${item.targetDateString}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "(#${item.rank})",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (item.evaluated) {
                    val totalNums = allNumbers.size
                    val isFullMatch = when (totalNums) {
                        1 -> item.matchedCount == 1
                        2 -> item.matchedCount == 2
                        3 -> item.matchedCount == 3
                        else -> item.matchedCount >= 3
                    }
                    val badgeColor = when {
                        isFullMatch -> colors.successContainer
                        item.matchedCount > 0 -> colors.infoSubContainer
                        else -> colors.neutralBadgeContainer
                    }
                    val textColor = when {
                        isFullMatch -> colors.successText
                        item.matchedCount > 0 -> colors.infoAccent
                        else -> colors.neutralBadgeText
                    }
                    val statusText = when (totalNums) {
                        1 -> if (item.matchedCount == 1) "NAP 1 observé (1/1)" else "Non sorti"
                        2 -> if (item.matchedCount == 2) "NAP 2 observé (2/2)" else "${item.matchedCount}/2 sorti"
                        3 -> if (item.matchedCount == 3) "NAP 3 observé (3/3)" else "${item.matchedCount}/3 sorti"
                        else -> "${item.matchedCount}/5 observé(s)"
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.warningContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "En attente du tirage",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.warningTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allNumbers.forEach { num ->
                    val isMatched = matchedList.contains(num)
                    val variant = when {
                        !item.evaluated -> BallVariant.DEFAULT
                        isMatched -> BallVariant.MATCHED
                        else -> BallVariant.UNMATCHED
                    }
                    LotoBall(
                        number = num,
                        size = 40.dp,
                        variant = variant,
                        isSelected = isMatched
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Indice descriptif : ${item.scorePercent}% (${item.weightsSummary})",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.evaluated && matchedList.isNotEmpty()) {
                    Text(
                        text = "Observé(s) : ${matchedList.joinToString(", ")}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.successAccent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Tracking 320dp 1.5x")
@Preview(showBackground = true, widthDp = 360, name = "Tracking 360dp")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Tracking 411dp Sombre")
@Composable
private fun TrackingScreenPreview() {
    MyApplicationTheme {
        TrackingScreen(
            trackedCombinations = listOf(
                ProposedCombination(
                    id = 1,
                    sourceId = "niger_loto",
                    targetDateString = "2026-11-28",
                    rank = 1,
                    numbersCsv = "5,17,45,68,82",
                    scorePercent = 72.0,
                    weightsSummary = "Réc:40% | Glob:30% | Ret:30%",
                    evaluated = true,
                    matchedCount = 1,
                    matchedNumbersCsv = "17"
                )
            ),
            summary = TrackingSummary(
                totalTestedCombinations = 10,
                totalMatches = 3,
                averageMatchesObserved = 0.30,
                averageMatchesExpected = 0.2747,
                count0 = 7,
                count1 = 3,
                count2 = 0,
                count3Plus = 0,
                conclusionText = "Écart normal conforme aux probabilités théoriques."
            )
        )
    }
}
