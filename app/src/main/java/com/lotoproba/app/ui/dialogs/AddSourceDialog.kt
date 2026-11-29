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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.ui.SourceTestUiState
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSourceDialog(
    sourceToEdit: LotoSource?,
    testState: SourceTestUiState = SourceTestUiState.Idle,
    onTestSource: (url: String, preset: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSave: (name: String, country: String, url: String, preset: String) -> Unit
) {
    val colors = lotoSemanticColors()
    var name by remember(sourceToEdit) { mutableStateOf(sourceToEdit?.name ?: "") }
    var country by remember(sourceToEdit) { mutableStateOf(sourceToEdit?.country ?: "") }
    var url by remember(sourceToEdit) { mutableStateOf(sourceToEdit?.url ?: "") }
    var selectedPreset by remember(sourceToEdit) {
        mutableStateOf(
            sourceToEdit?.parserPreset?.ifBlank { "AUTO" }
                ?: "AUTO"
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val presets = remember {
        listOf(
            "AUTO" to "Auto",
            "CSV" to "CSV",
            "HTML_TABLE" to "Tableau HTML",
            "TEXTE" to "Texte libre"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (sourceToEdit == null) "Ajouter une source de résultats" else "Modifier la source",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Par défaut, l'application utilise le fichier CSV embarqué (assets/niger_2years.csv). Vous pouvez ajouter un lien web (Google Sites, HTML, CSV) et le tester avant d'enregistrer.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la source", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Pays / Zone", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL de la source (https://...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = { Text("https://...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Format d'analyse :",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { (presetKey, label) ->
                        FilterChip(
                            selected = selectedPreset == presetKey,
                            onClick = { selectedPreset = presetKey },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        val effectivePreset = if (url.trim().startsWith("asset://")) "CSV" else selectedPreset
                        onTestSource(url.trim(), effectivePreset)
                    },
                    enabled = url.isNotBlank() && testState !is SourceTestUiState.Testing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("test_source_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (testState is SourceTestUiState.Testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Test en cours...",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(AppIcons.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tester la source",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (testState is SourceTestUiState.Completed) {
                    val result = testState.result
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (result.isSuccess) colors.successContainer else colors.errorContainer)
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = result.message,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (result.isSuccess) colors.successText else colors.errorTitle
                            )
                            if (result.isSuccess) {
                                Text(
                                    text = "Valides : ${result.validCount} • Doublons : ${result.duplicateCount} • Lignes ignorées : ${result.invalidCount}",
                                    fontSize = 11.sp,
                                    color = if (result.isSuccess) colors.successText else colors.errorBody
                                )
                                if (result.previewDraws.isNotEmpty()) {
                                    Text(
                                        text = "Aperçu (max 5 tirages) :",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.successText
                                    )
                                    result.previewDraws.take(5).forEach { draw ->
                                        Text(
                                            text = "• ${draw.dateString} : ${draw.getNumbersList().joinToString("-") { it.toString().padStart(2, '0') }}",
                                            fontSize = 11.sp,
                                            color = colors.successText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Annuler",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            val trimmedUrl = url.trim()
                            if (name.isBlank() || trimmedUrl.isBlank()) {
                                errorMessage = "Le nom et l'adresse de la source sont obligatoires."
                                return@Button
                            }
                            val effectivePreset = if (trimmedUrl.startsWith("asset://")) "CSV" else selectedPreset
                            onSave(name.trim(), country.trim(), trimmedUrl, effectivePreset)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (sourceToEdit == null) "Ajouter" else "Enregistrer",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = null
    )
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "AddSource 320dp 1.5x")
@Composable
private fun AddSourceDialogPreview() {
    MyApplicationTheme {
        AddSourceDialog(
            sourceToEdit = null,
            testState = SourceTestUiState.Idle,
            onTestSource = { _, _ -> },
            onDismiss = {},
            onSave = { _, _, _, _ -> }
        )
    }
}
