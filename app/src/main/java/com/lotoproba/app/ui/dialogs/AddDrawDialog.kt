package com.lotoproba.app.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lotoproba.app.ui.components.AppIcons
import com.lotoproba.app.ui.theme.MyApplicationTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDrawDialog(
    onDismiss: () -> Unit,
    onConfirm: (date: String, n1: Int, n2: Int, n3: Int, n4: Int, n5: Int, name: String) -> Boolean
) {
    val today = remember {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.format(Calendar.getInstance().time)
    }

    var dateText by remember { mutableStateOf(today) }
    var nameText by remember { mutableStateOf("Tirage Quotidien") }
    var n1Text by remember { mutableStateOf("") }
    var n2Text by remember { mutableStateOf("") }
    var n3Text by remember { mutableStateOf("") }
    var n4Text by remember { mutableStateOf("") }
    var n5Text by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.AddCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Nouveau tirage",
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
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date (YYYY-MM-DD)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Nom du tirage", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "5 numéros distincts (0 à 90) :",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Ligne 1 : 3 premiers champs (N1, N2, N3)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NumberDigitField(
                        value = n1Text,
                        label = "N1",
                        onValueChange = { n1Text = it },
                        modifier = Modifier.weight(1f)
                    )
                    NumberDigitField(
                        value = n2Text,
                        label = "N2",
                        onValueChange = { n2Text = it },
                        modifier = Modifier.weight(1f)
                    )
                    NumberDigitField(
                        value = n3Text,
                        label = "N3",
                        onValueChange = { n3Text = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Ligne 2 : 2 derniers champs (N4, N5)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NumberDigitField(
                        value = n4Text,
                        label = "N4",
                        onValueChange = { n4Text = it },
                        modifier = Modifier.weight(1f)
                    )
                    NumberDigitField(
                        value = n5Text,
                        label = "N5",
                        onValueChange = { n5Text = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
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
                            val nums = listOfNotNull(
                                n1Text.toIntOrNull(),
                                n2Text.toIntOrNull(),
                                n3Text.toIntOrNull(),
                                n4Text.toIntOrNull(),
                                n5Text.toIntOrNull()
                            )
                            if (nums.size != 5) {
                                errorMessage = "Veuillez saisir les 5 numéros."
                                return@Button
                            }
                            if (nums.any { it !in 0..90 }) {
                                errorMessage = "Chaque numéro doit être compris entre 0 et 90."
                                return@Button
                            }
                            if (nums.toSet().size != 5) {
                                errorMessage = "Les 5 numéros doivent être strictement distincts."
                                return@Button
                            }
                            val ok = onConfirm(
                                dateText.trim(),
                                nums[0],
                                nums[1],
                                nums[2],
                                nums[3],
                                nums[4],
                                nameText.trim()
                            )
                            if (ok) {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Enregistrer",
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

@Composable
private fun NumberDigitField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { candidate ->
            val digitsOnly = candidate.filter { it.isDigit() }
            if (digitsOnly.length <= 2) {
                onValueChange(digitsOnly)
            }
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        modifier = modifier.widthIn(min = 68.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.5f, name = "AddDraw 320dp 1.5x")
@Composable
private fun AddDrawDialogPreview() {
    MyApplicationTheme {
        AddDrawDialog(
            onDismiss = {},
            onConfirm = { _, _, _, _, _, _, _ -> true }
        )
    }
}
