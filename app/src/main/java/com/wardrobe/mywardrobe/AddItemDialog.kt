package com.wardrobe.mywardrobe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun AddItemDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, season: String, weight: Int, tags: List<String>, look: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var look by remember { mutableStateOf("Мои вещи") }
    var season by remember { mutableStateOf("Лето") }
    var weight by remember { mutableStateOf(300f) }
    var tags by remember { mutableStateOf(listOf("casual")) }

    val seasons = listOf("Зима", "Весна", "Лето", "Осень")
    val allTags = listOf("casual", "business", "sport", "beach", "mountains")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Своя вещь") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = look,
                    onValueChange = { look = it },
                    label = { Text("Образ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Сезон", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    seasons.forEach { s ->
                        FilterChip(
                            selected = season == s,
                            onClick = { season = s },
                            label = { Text(s, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Вес: ${weight.roundToInt()} г", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = weight,
                    onValueChange = { weight = it },
                    valueRange = 40f..3000f
                )

                Text("Теги", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allTags.take(3).forEach { t ->
                        FilterChip(
                            selected = tags.contains(t),
                            onClick = {
                                tags = if (tags.contains(t)) tags - t else tags + t
                            },
                            label = { Text(t, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allTags.drop(3).forEach { t ->
                        FilterChip(
                            selected = tags.contains(t),
                            onClick = {
                                tags = if (tags.contains(t)) tags - t else tags + t
                            },
                            label = { Text(t, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name, season, weight.roundToInt(), tags, look) }
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}