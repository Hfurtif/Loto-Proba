package com.lotoproba.app.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import com.lotoproba.app.data.network.ImportReport
import com.lotoproba.app.data.network.InvalidLineReport
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportReportDialog(
    report: ImportReport,
    onDismiss: () -> Unit
) {
    val colors = lotoSemanticColors()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (report.validCount > 0) AppIcons.Verified else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (report.validCount > 0) colors.successAccent else colors.hotAccent
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Rapport d'analyse et import",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportStatItem("Lignes traitées", "${report.totalProcessed}", MaterialTheme.colorScheme.onSurface)
                    ReportStatItem("Tirages valides", "${report.validCount}", colors.successAccent)
                    ReportStatItem("Doublons ignorés", "${report.duplicateCount}", colors.warningIcon)
                    ReportStatItem("Rejetées", "${report.invalidCount}", colors.hotAccent)
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (report.invalidLines.isNotEmpty()) {
                    Text(
                        text = "Détail des lignes invalides ignorées (${report.invalidLines.size}) :",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.errorTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    ) {
                        itemsIndexed(
                            items = report.invalidLines,
                            key = { index, item -> "${index}_${item.lineNumber}_${item.reason}" }
                        ) { _, item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = colors.errorContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Ligne ${item.lineNumber} : ${item.reason}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.errorTitle,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.rawText,
                                        fontSize = 10.sp,
                                        color = colors.errorBody,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.successContainer)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Toutes les lignes analysées sont conformes aux règles (5 numéros distincts entre 0 et 90).",
                            color = colors.successText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Compris", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    )
}

@Composable
private fun ReportStatItem(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Column {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "ImportReport 320dp 1.5x")
@Composable
private fun ImportReportDialogPreview() {
    MyApplicationTheme {
        ImportReportDialog(
            report = ImportReport(
                totalProcessed = 12,
                validCount = 10,
                duplicateCount = 1,
                invalidCount = 1,
                invalidLines = listOf(
                    InvalidLineReport(4, "2026-11-01 ; 99 ; 12", "Numéro hors limites (0..90)")
                ),
                parsedDraws = emptyList()
            ),
            onDismiss = {}
        )
    }
}
