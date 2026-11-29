package com.lotoproba.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.model.LotoSource
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.components.BallVariant
import com.lotoproba.app.ui.components.LotoBall
import com.lotoproba.app.ui.theme.MyApplicationTheme
import com.lotoproba.app.ui.theme.lotoSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawsScreen(
    sources: List<LotoSource>,
    selectedSourceId: String,
    draws: List<LotoDraw>,
    isRefreshing: Boolean,
    lastSyncText: String,
    onSelectSource: (String) -> Unit,
    onRefreshWeb: () -> Unit,
    onOpenManualImport: () -> Unit,
    onOpenAddDraw: () -> Unit,
    onOpenAddSource: () -> Unit,
    onEditCurrentSource: (LotoSource) -> Unit,
    onExportCsv: () -> String,
    onDeleteDraw: (LotoDraw) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = lotoSemanticColors()
    val currentSource = sources.find { it.id == selectedSourceId }

    var filterNumberText by remember { mutableStateOf("") }
    val filterNumber = filterNumberText.toIntOrNull()

    val filteredDraws = remember(draws, filterNumber) {
        if (filterNumber != null && filterNumber in 0..90) {
            draws.filter { it.containsNumber(filterNumber) }
        } else {
            draws
        }
    }

    var showSourceDropdown by remember { mutableStateOf(false) }
    var isToolsSectionExpanded by remember { mutableStateOf(false) }
    var isSearchSectionExpanded by remember { mutableStateOf(false) }
    val latestDraw = draws.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("draws_lazy_column"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Dernier tirage enregistré
        if (latestDraw != null) {
            item(key = "latest_draw_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = "DERNIER RÉSULTAT",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "• ${currentSource?.country ?: "Niger"}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val text =
                                        "${latestDraw.dateString} : ${latestDraw.getNumbersList().joinToString(" - ")}"
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Dernier Tirage", text))
                                    Toast.makeText(context, "Tirage copié.", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_latest_draw_button"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    AppIcons.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Copier le dernier tirage",
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = latestDraw.dateString,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            latestDraw.getNumbersList().forEach { num ->
                                LotoBall(
                                    number = num,
                                    size = 48.dp,
                                    variant = BallVariant.GOLD,
                                    isSelected = true
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onRefreshWeb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("refresh_draws_button"),
                            shape = RoundedCornerShape(10.dp),
                            enabled = !isRefreshing
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Mise à jour en cours...",
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (currentSource?.url?.startsWith("asset://") == true) {
                                        "Vérifier le CSV local intégré"
                                    } else {
                                        "Actualiser depuis la source"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Source active & dernière synchronisation
        item(key = "active_source_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showSourceDropdown = true }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("source_selector_dropdown")
                            ) {
                                Icon(
                                    AppIcons.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = currentSource?.name ?: "Choisir une source",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(" ▾", fontSize = 13.sp)
                            }

                            DropdownMenu(
                                expanded = showSourceDropdown,
                                onDismissRequest = { showSourceDropdown = false }
                            ) {
                                sources.forEach { source ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = source.name,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${source.country} • ${source.url}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectSource(source.id)
                                            showSourceDropdown = false
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "+ Ajouter une source web...",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        showSourceDropdown = false
                                        onOpenAddSource()
                                    }
                                )
                            }
                        }

                        if (currentSource != null) {
                            OutlinedButton(
                                onClick = { onEditCurrentSource(currentSource) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Configurer",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Dernier tirage importé : ${latestDraw?.dateString ?: "Aucun tirage importé"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("draws_latest_imported_date_text")
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    val urlLabel = if (currentSource?.url?.startsWith("asset://") == true) {
                        "CSV intégré : assets/niger_2years.csv"
                    } else {
                        "Lien : ${currentSource?.url ?: "Non configuré"}"
                    }
                    Text(
                        text = urlLabel,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    val sourceStatus = currentSource?.lastUpdateStatus.orEmpty()
                    val hasSyncError = sourceStatus.contains("Échec", ignoreCase = true) ||
                        sourceStatus.contains("Hors ligne", ignoreCase = true) ||
                        sourceStatus.contains("Page non reconnue", ignoreCase = true) ||
                        lastSyncText.contains("Échec", ignoreCase = true)
                    val isHealthyStatus = !hasSyncError && (
                        sourceStatus.contains("succès", ignoreCase = true) ||
                            sourceStatus.contains("jour", ignoreCase = true) ||
                            sourceStatus.contains("intégrées", ignoreCase = true) ||
                            sourceStatus.contains("chargé", ignoreCase = true) ||
                            sourceStatus.contains("importé", ignoreCase = true)
                        )
                    Text(
                        text = "Statut : ${currentSource?.lastUpdateStatus ?: "Synchronisé"}",
                        fontSize = 11.sp,
                        color = when {
                            hasSyncError -> MaterialTheme.colorScheme.error
                            isHealthyStatus -> colors.successAccent
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = lastSyncText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("draws_last_sync_text")
                    )

                    if (hasSyncError) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("draws_sync_error_banner"),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Erreur de synchronisation",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Synchronisation échouée",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val errorDetail = sourceStatus.takeIf {
                                        it.contains("Échec", ignoreCase = true) ||
                                            it.contains("Hors ligne", ignoreCase = true) ||
                                            it.contains("Page non reconnue", ignoreCase = true)
                                    } ?: lastSyncText
                                    Text(
                                        text = "$errorDetail — Les données locales restent disponibles.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (latestDraw == null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRefreshWeb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isRefreshing
                        ) {
                            Text(
                                text = "Charger les tirages de cette source",
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Outils rapides (FlowRow adaptatif — aucune hauteur fixe, maxLines = 2)
        item(key = "tools_section_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isToolsSectionExpanded = !isToolsSectionExpanded }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("toggle_inline_tools_section"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                AppIcons.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Outils rapides",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isToolsSectionExpanded) "Replier" else "Déplier",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isToolsSectionExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                                contentDescription = if (isToolsSectionExpanded) "Replier les outils" else "Déplier les outils",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    AnimatedVisibility(visible = isToolsSectionExpanded) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 2
                        ) {
                            FilledTonalButton(
                                onClick = onOpenManualImport,
                                modifier = Modifier
                                    .widthIn(min = 132.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("inline_import_csv_button"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(AppIcons.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Importer CSV",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val csv = onExportCsv()
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("LotoProba Export", csv))
                                    Toast.makeText(
                                        context,
                                        "${draws.size} tirages copiés au format CSV.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                modifier = Modifier
                                    .widthIn(min = 132.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("inline_export_csv_button"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Exporter CSV",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenAddDraw,
                                modifier = Modifier
                                    .widthIn(min = 132.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("inline_add_draw_button"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ajouter tirage",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenAddSource,
                                modifier = Modifier
                                    .widthIn(min = 132.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("inline_add_source_button"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(AppIcons.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ajouter un lien",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Section repliable : Filtre par numéro
        item(key = "filter_section_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isSearchSectionExpanded = !isSearchSectionExpanded }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("toggle_inline_filter_section"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (filterNumber != null) {
                                    "Filtré par n°$filterNumber (${filteredDraws.size} tirages)"
                                } else {
                                    "Filtrer l'historique par numéro (0–90)"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = if (isSearchSectionExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                            contentDescription = "Déplier le filtre",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = isSearchSectionExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedTextField(
                                value = filterNumberText,
                                onValueChange = { value ->
                                    val digits = value.filter { it.isDigit() }
                                    if (digits.length <= 2) filterNumberText = digits
                                },
                                label = { Text("Numéro (0-90)", fontSize = 11.sp, maxLines = 1) },
                                placeholder = { Text("Ex: 17", fontSize = 11.sp) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("filter_number_input"),
                                singleLine = true,
                                trailingIcon = {
                                    if (filterNumberText.isNotEmpty()) {
                                        IconButton(
                                            onClick = { filterNumberText = "" },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = "Effacer le filtre")
                                        }
                                    }
                                }
                            )

                            if (filterNumberText.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${filteredDraws.size} trouvé(s)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Compteur de tirages
        item(key = "draws_count_header") {
            Text(
                text = "${filteredDraws.size} tirage(s) sur ${draws.size} (Base Room locale)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // 6. Liste des tirages
        if (filteredDraws.isEmpty()) {
            item(key = "empty_draws_state") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            AppIcons.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (filterNumber != null) {
                                "Aucun tirage contenant le numéro $filterNumber"
                            } else {
                                "Aucun tirage enregistré pour cette source"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredDraws,
                key = { "${it.sourceId}_${it.dateString}_${it.id}" }
            ) { draw ->
                DrawItemCard(
                    draw = draw,
                    highlightNumber = filterNumber,
                    onDelete = { onDeleteDraw(draw) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawItemCard(
    draw: LotoDraw,
    highlightNumber: Int?,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = draw.dateString,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = draw.drawName,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    draw.getNumbersList().forEach { num ->
                        val isHighlighted = highlightNumber != null && highlightNumber == num
                        LotoBall(
                            number = num,
                            size = 38.dp,
                            variant = if (isHighlighted) BallVariant.GOLD else BallVariant.DEFAULT,
                            isSelected = isHighlighted
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Supprimer le tirage du ${draw.dateString}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "Draws 320dp 1.5x")
@Preview(showBackground = true, widthDp = 360, name = "Draws 360dp")
@Preview(showBackground = true, widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Draws 411dp Sombre")
@Composable
private fun DrawsScreenPreview() {
    MyApplicationTheme {
        DrawsScreen(
            sources = listOf(
                LotoSource("niger_loto", "Niger Loto (CSV intégré)", "Niger", "asset://niger_2years.csv", "CSV")
            ),
            selectedSourceId = "niger_loto",
            draws = listOf(
                LotoDraw(1, "niger_loto", "2026-11-28", "Tirage Principal", 5, 19, 42, 68, 89),
                LotoDraw(2, "niger_loto", "2026-11-27", "Tirage Principal", 2, 14, 33, 57, 81)
            ),
            isRefreshing = false,
            lastSyncText = "Dernière synchro : 29/11/2026 à 08:00 — À jour",
            onSelectSource = {},
            onRefreshWeb = {},
            onOpenManualImport = {},
            onOpenAddDraw = {},
            onOpenAddSource = {},
            onEditCurrentSource = {},
            onExportCsv = { "" },
            onDeleteDraw = {}
        )
    }
}
