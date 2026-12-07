package com.lotoproba.app.ui.screens

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.data.sync.LabExperimentRecord
import com.lotoproba.app.stats.LogisticLabAnalyzer
import com.lotoproba.app.stats.LogisticLabResult
import com.lotoproba.app.ui.components.StatsHonestyBanner
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogisticLabScreen(
    totalDrawsAvailable: Int,
    result: LogisticLabResult?,
    isRunning: Boolean,
    progress: Float,
    history: List<LabExperimentRecord>,
    onRunExperiment: () -> Unit,
    onCancelExperiment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = lotoSemanticColors()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("logistic_lab_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "lab_banner") {
            StatsHonestyBanner()
        }

        // Encadré d'explication en français simple
        item(key = "lab_explanation") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_explanation_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.infoContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = colors.infoAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Que mesure cette expérience ?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = colors.infoTitle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Ce que fait l'expérience : elle entraîne localement une régression logistique sur 6 indices passés (fréquences globale, sur 10, 30 et 100 tirages, retard normalisé et numéro/90).\n" +
                            "• Pourquoi tester sur des tirages jamais vus : à partir du 100e tirage, les 70 % premiers servent à l'apprentissage et les 30 % derniers servent exclusivement de contrôle.\n" +
                            "• Pourquoi un bon score passé ne prouve rien : sur des tirages indépendants, un modèle peut capter un bruit temporaire qui disparaît sur les tirages suivants.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = colors.infoBody
                    )
                }
            }
        }

        // Contrôles de lancement et progression annulable (sans Row + weight)
        item(key = "lab_controls") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Base disponible : $totalDrawsAvailable tirage(s) (minimum requis : ${LogisticLabAnalyzer.MIN_DRAWS_FOR_LAB})",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRunExperiment,
                            enabled = !isRunning && totalDrawsAvailable >= LogisticLabAnalyzer.MIN_DRAWS_FOR_LAB,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("lab_run_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Lancer l'expérience",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isRunning) {
                            OutlinedButton(
                                onClick = onCancelExperiment,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("lab_cancel_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Annuler l'expérience",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Annuler",
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (isRunning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Apprentissage et contrôle en cours (${(progress * 100).toInt()} %)...",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Résultats de l'expérience sur l'ensemble de test (30 % jamais vus)
        if (result != null) {
            item(key = "lab_result_card") {
                val (bgColor, titleColor) = if (result.isFavorableAboveChance) {
                    colors.warningContainer to colors.warningTitle
                } else {
                    colors.infoContainer to colors.infoTitle
                }
                val lowerChance = (result.chanceExpectedTop5 - result.top5Margin95).coerceAtLeast(0.0)
                val upperChance = result.chanceExpectedTop5 + result.top5Margin95

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lab_result_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = result.verdictTitle,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = titleColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = result.repeatWarningText,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = titleColor.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Apprentissage : ${result.trainDaysCount} jours (${result.trainSamplesCount} lignes) • Test jamais vu : ${result.testDaysCount} jours (${result.testSamplesCount} lignes)",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // 1) AUC
                        LabMetricRow(
                            title = "1) AUC sur tirages de test (0,500 = hasard)",
                            valueText = "${"%.4f".format(result.testAuc)} ± ${"%.4f".format(result.testAucMargin95)}"
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // 2) Moyenne top-5 par jour vs 0,2747
                        LabMetricRow(
                            title = "2) Top-5 scores / jour vs hasard (IC 95 %)",
                            valueText = "${"%.4f".format(result.top5MeanMatches)} (hasard : 0,2747 [${"%.3f".format(lowerChance)} ; ${"%.3f".format(upperChance)}])"
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // 3) Log-loss vs modèle naïf (5/91)
                        LabMetricRow(
                            title = "3) Log-loss modèle vs naïf (proba 5/91)",
                            valueText = "${"%.5f".format(result.modelLogLoss)} vs ${"%.5f".format(result.naiveLogLoss)}"
                        )
                    }
                }
            }
        }

        // Historique des 20 derniers essais mémorisés
        item(key = "lab_history_header") {
            Text(
                text = "Historique des essais (${history.size}/20) :",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (history.isEmpty()) {
            item(key = "lab_history_empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "Aucun essai enregistré. Appuyez sur « Lancer l'expérience » pour archiver un test hors-échantillon.",
                        modifier = Modifier.padding(14.dp),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                }
            }
        } else {
            itemsIndexed(
                items = history,
                key = { idx, item -> "${item.timestamp}_$idx" }
            ) { idx, record ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lab_history_item_$idx"),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${record.dateLabel} • ${record.drawCount} tirages",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = record.verdict,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "AUC : ${"%.4f".format(record.auc)}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = "Moyenne top-5 : ${"%.4f".format(record.top5Mean)}",
                                fontSize = 11.5.sp,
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
private fun LabMetricRow(title: String, valueText: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(10.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = valueText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Labo 320dp 1.5x")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Labo Sombre")
@Composable
private fun LogisticLabPreview() {
    MyApplicationTheme {
        LogisticLabScreen(
            totalDrawsAvailable = 722,
            result = LogisticLabResult(
                totalDrawsAvailable = 722,
                evaluatedDaysCount = 623,
                trainDaysCount = 436,
                testDaysCount = 187,
                trainSamplesCount = 39676,
                testSamplesCount = 17017,
                testAuc = 0.5042,
                testAucMargin95 = 0.0185,
                top5MeanMatches = 0.2781,
                top5Margin95 = 0.0713,
                chanceExpectedTop5 = 25.0 / 91.0,
                modelLogLoss = 0.21284,
                naiveLogLoss = 0.21281,
                verdictTitle = "Pas mieux que le hasard",
                isFavorableAboveChance = false,
                repeatWarningText = LogisticLabAnalyzer.REPEAT_WARNING,
                weightsLearned = listOf(0.01, -0.02, 0.0, 0.01, 0.02, -0.01)
            ),
            isRunning = false,
            progress = 1f,
            history = listOf(
                LabExperimentRecord(1700000000L, "07/12/2026 04:10", 722, 0.5042, 0.2781, "Pas mieux que le hasard")
            ),
            onRunExperiment = {},
            onCancelExperiment = {}
        )
    }
}
