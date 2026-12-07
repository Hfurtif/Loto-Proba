package com.lotoproba.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

enum class MoreSection {
    HUB,
    RANDOMNESS_AUDIT,
    HISTORICAL_PERFORMANCE,
    AI_LAB,
    COMBINATIONS,
    AI_ANALYST,
    SOURCES
}

@Composable
fun MoreHubScreen(
    activeSourceName: String,
    sourcesCount: Int,
    lastSyncText: String,
    isAiConfigured: Boolean,
    onOpenCombinations: () -> Unit,
    onOpenAiAnalyst: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenRandomnessAudit: () -> Unit = {},
    onOpenHistoricalPerformance: () -> Unit = {},
    onOpenAiLab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = lotoSemanticColors()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("more_hub_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "more_hub_header") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.infoContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Outils complémentaires",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = colors.infoTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Source active : $activeSourceName",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.infoAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = lastSyncText,
                        fontSize = 11.5.sp,
                        color = colors.infoMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item(key = "more_card_combinations") {
            MoreMenuCard(
                icon = AppIcons.Tune,
                title = "Combinaisons pondérées",
                subtitle = "Ajustez les poids descriptifs (récent, global, retard) sur 5 sélections et comparez au ratio combinatoire constant.",
                badgeText = "5 sélections",
                onClick = onOpenCombinations,
                modifier = Modifier.testTag("more_open_combinations")
            )
        }

        item(key = "more_card_ai") {
            MoreMenuCard(
                icon = AppIcons.AutoAwesome,
                title = "Analyste IA",
                subtitle = "Synthèse historique descriptive (Gemini ou mode statistique 100 % local hors ligne) et comparaison rétrospective.",
                badgeText = if (isAiConfigured) "Clé Active" else "Mode Local",
                onClick = onOpenAiAnalyst,
                modifier = Modifier.testTag("more_open_ai")
            )
        }

        item(key = "more_card_sources") {
            MoreMenuCard(
                icon = AppIcons.Public,
                title = "Sources & CSV",
                subtitle = "Gérez vos URL de résultats, testez de nouvelles sources, configurez la synchro quotidienne et le CSV embarqué.",
                badgeText = "$sourcesCount source(s)",
                onClick = onOpenSources,
                modifier = Modifier.testTag("more_open_sources")
            )
        }

        item(key = "more_analyses_title") {
            Text(
                text = "Analyses",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 2.dp)
                    .testTag("more_analyses_header")
            )
        }

        item(key = "more_card_randomness_audit") {
            MoreMenuCard(
                icon = AppIcons.Verified,
                title = "Audit du hasard",
                subtitle = "Vérifie si l'historique est cohérent avec un tirage équitable (χ² des fréquences, rangs Q, répétitions et régularité).",
                badgeText = "4 tests",
                onClick = onOpenRandomnessAudit,
                modifier = Modifier.testTag("more_open_audit")
            )
        }

        item(key = "more_card_historical_performance") {
            MoreMenuCard(
                icon = AppIcons.AutoGraph,
                title = "Performance vs hasard",
                subtitle = "Compare la sélection passée (Combinaison 1 et NAP 1) au repère du hasard avec intervalle de confiance à 95 %.",
                badgeText = "Comparaison",
                onClick = onOpenHistoricalPerformance,
                modifier = Modifier.testTag("more_open_performance")
            )
        }

        item(key = "more_card_ai_lab") {
            MoreMenuCard(
                icon = AppIcons.Psychology,
                title = "Laboratoire IA",
                subtitle = "Régression logistique L2 testée sur les tirages les plus récents (AUC, Top-5 et log-loss vs modèle naïf).",
                badgeText = "Expérience",
                onClick = onOpenAiLab,
                modifier = Modifier.testTag("more_open_ai_lab")
            )
        }
    }
}

@Composable
private fun MoreMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = "Ouvrir $title",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Plus 320dp 1.5x")
@Preview(showBackground = true, widthDp = 360, name = "Plus 360dp")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Plus 411dp Sombre")
@Composable
private fun MoreHubScreenPreview() {
    MyApplicationTheme {
        MoreHubScreen(
            activeSourceName = "Niger Loto (CSV intégré)",
            sourcesCount = 2,
            lastSyncText = "Dernière synchro : 29/11/2026 à 08:00 — À jour",
            isAiConfigured = false,
            onOpenCombinations = {},
            onOpenAiAnalyst = {},
            onOpenSources = {},
            onOpenRandomnessAudit = {},
            onOpenHistoricalPerformance = {},
            onOpenAiLab = {}
        )
    }
}
