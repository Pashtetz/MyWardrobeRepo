package com.wardrobe.mywardrobe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val limit by viewModel.defaultWeightLimit.collectAsState()
    val theme by viewModel.themeMode.collectAsState()
    val isFirstLaunch by viewModel.isFirstLaunch.collectAsState()

    var limitInput by remember(limit) { mutableStateOf(limit.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Лимит веса багажа", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Значение по умолчанию для нового чемодана",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = {
                        limitInput = it.filter { c -> c.isDigit() }.take(3)
                        limitInput.toIntOrNull()?.let(viewModel::updateWeightLimit)
                    },
                    label = { Text("кг") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Тема оформления", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = theme == ThemeMode.SYSTEM,
                        onClick = { viewModel.updateThemeMode(ThemeMode.SYSTEM) },
                        label = { Text("Системная") }
                    )
                    FilterChip(
                        selected = theme == ThemeMode.LIGHT,
                        onClick = { viewModel.updateThemeMode(ThemeMode.LIGHT) },
                        label = { Text("Светлая") }
                    )
                    FilterChip(
                        selected = theme == ThemeMode.DARK,
                        onClick = { viewModel.updateThemeMode(ThemeMode.DARK) },
                        label = { Text("Тёмная") }
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Хранилище настроек", style = MaterialTheme.typography.titleMedium)
                Text("Jetpack DataStore · Preferences", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Маркер первого запуска: ${if (isFirstLaunch) "да" else "нет"}",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = { viewModel.resetFirstLaunchFlag() }) {
                    Text("Сбросить маркер первого запуска")
                }
            }
        }
    }
}