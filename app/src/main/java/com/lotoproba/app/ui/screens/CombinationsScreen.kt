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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.stats.GeneratedCombination
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.components.BallVariant
import com.lotoproba.app.ui.components.LotoBall
import com.lotoproba.app.ui.components.ScientificDisclaimerCard
import com.lotoproba.app.ui.theme.MyApplicationTheme

@Composable
fun CombinationsScreen(
    combinations: List<GeneratedCombination>,
    weightRecent: Float,
    weightGlobal: Float,
    weightGap: Float,
    onWeightsChanged: (recent: Float, global: Float, gap: Float) -> Unit,
    onSaveForTracking: () -> Unit,
    modifier: Modifier = Modifier
) {
    var localRecent by remember(weightRecent) { mutableFloatStateOf(weightRecent) }
    var localGlobal by remember(weightGlobal) { mutableFloatStateOf(weightGlobal) }
    var localGap by remember(weightGap) { mutableFloatStateOf(weightGap) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "scientific_disclaimer") {
            ScientificDisclaimerCard()
        }

        item(key = "weights_sliders_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pondérations descriptives des tirages passés",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Ajustez le poids relatif de chaque critère observé dans l'historique.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Fréquence observée récente (30 derniers tirages) : ${localRecent.toInt()} %",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Slider(
                        value = localRecent,
                        onValueChange = {
                            localRecent = it
                            onWeightsChanged(localRecent, localGlobal, localGap)
                        },
                        valueRange = 0f..100f
                    )

                    Text(
                        text = "Fréquence observée globale (Tout l'historique) : ${localGlobal.toInt()} %",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Slider(
                        value = localGlobal,
                        onValueChange = {
                            localGlobal = it
                            onWeightsChanged(localRecent, localGlobal, localGap)
                        },
                        valueRange = 0f..100f
                    )

                    Text(
                        text = "Écart actuel (Retard observé) : ${localGap.toInt()} %",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Slider(
                        value = localGap,
                        onValueChange = {
                            localGap = it
                            onWeightsChanged(localRecent, localGlobal, localGap)
                        },
                        valueRange = 0f..100f
                    )
                }
            }
        }

        item(key = "save_combinations_button") {
            Button(
                onClick = onSaveForTracking,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(AppIcons.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Archiver ces 5 sélections pour suivi comparatif",
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(
            items = combinations,
            key = { it.rank }
        ) { combo ->
            CombinationItemCard(combo = combo)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CombinationItemCard(combo: GeneratedCombination) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when (combo.rank) {
                                1 -> Color(0xFFD97706)
                                2 -> Color(0xFF2563EB)
                                3 -> Color(0xFF059669)
                                else -> Color(0xFF475569)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${combo.rank}${if (combo.rank == 1) "ère" else "e"} sélection",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Indice descriptif : ${combo.scorePercent} %",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "(Indicateur historique)",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                combo.numbers.forEach { num ->
                    LotoBall(
                        number = num,
                        size = 44.dp,
                        variant = if (combo.rank == 1) BallVariant.GOLD else BallVariant.DEFAULT
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(8.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            AppIcons.Casino,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Ratio combinatoire théorique (constant) :",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = combo.trueProbabilityText + " — identique pour toute combinaison de 5 numéros.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Combinations 320dp 1.5x")
@Preview(showBackground = true, widthDp = 360, name = "Combinations 360dp")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Combinations 411dp Sombre")
@Composable
private fun CombinationsScreenPreview() {
    MyApplicationTheme {
        CombinationsScreen(
            combinations = listOf(
                GeneratedCombination(1, listOf(5, 17, 42, 68, 89), 72.5, "40/30/30"),
                GeneratedCombination(2, listOf(2, 19, 33, 57, 81), 64.0, "40/30/30")
            ),
            weightRecent = 40f,
            weightGlobal = 30f,
            weightGap = 30f,
            onWeightsChanged = { _, _, _ -> },
            onSaveForTracking = {}
        )
    }
}
