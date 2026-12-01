package com.wardrobe.mywardrobe

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun SuitcaseScreen(viewModel: WardrobeViewModel) {
    val suitcase by viewModel.suitcaseState.collectAsState()
    val allItems by viewModel.wardrobeItems.collectAsState()

    var selectedType by remember { mutableStateOf("Пляж") }
    var selectedSeason by remember { mutableStateOf("Лето") }
    var limitInput by remember(suitcase.weightLimitKg) { mutableStateOf(suitcase.weightLimitKg.toString()) }

    val tripTypes = listOf("Пляж", "Бизнес", "Горы", "Спорт")
    val seasons = listOf("Зима", "Весна", "Лето", "Осень")

    val totalWeightKg = suitcase.packedItems.sumOf { it.weightGrams }.toFloat() / 1000f
    val progress = if (suitcase.weightLimitKg > 0) (totalWeightKg / suitcase.weightLimitKg).coerceAtMost(1.0f) else 0f
    val isOverweight = suitcase.weightLimitKg > 0 && totalWeightKg > suitcase.weightLimitKg

    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val export = SuitcaseFileHelper.readExport(context, uri)
            if (export != null) {
                viewModel.importSuitcase(export)
                Toast.makeText(context, "Импортировано: ${export.items.size}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Не удалось прочитать файл", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("1. Тип поездки:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        tripTypes.forEach { type ->
                            FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(type) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("2. Пора года:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        seasons.forEach { season ->
                            FilterChip(selected = selectedSeason == season, onClick = { selectedSeason = season }, label = { Text(season) })
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.autoPackSuitcase(selectedType, selectedSeason) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Сгенерировать 5 вещей ✨") }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Багаж: $selectedType • $selectedSeason",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = limitInput,
                            onValueChange = {
                                limitInput = it.filter { c -> c.isDigit() }.take(3)
                                it.toIntOrNull()?.let { num -> viewModel.changeWeightLimit(num) }
                            },
                            label = { Text("Лимит, кг") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(100.dp),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = "Текущий вес: %.2f кг".format(totalWeightKg), fontWeight = FontWeight.Medium)
                        Text(
                            text = "Макс: ${suitcase.weightLimitKg} кг",
                            color = if (isOverweight) Color.Red else Color.Unspecified,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        color = if (isOverweight) Color.Red else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { SuitcaseFileHelper.exportAndShare(context, suitcase) },
                    enabled = suitcase.packedItems.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) { Text("Поделиться 📤") }

                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                ) { Text("Импорт 📥") }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Внутри чемодана (${suitcase.packedItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (suitcase.packedItems.isNotEmpty()) {
                    Button(
                        onClick = { viewModel.clearAllSuitcase() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Очистить всё 🗑️", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }

        if (suitcase.packedItems.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    Text("Чемодан пуст.", color = Color.Gray)
                }
            }
        } else {
            items(suitcase.packedItems, key = { "packed_${it.id}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(text = "${item.weightGrams} г", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    IconButton(onClick = { viewModel.removeItemFromSuitcase(item) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(text = "Добавить из гардероба:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        val availableItems = allItems.filter { it.status == "В шкафу" }
        if (availableItems.isEmpty()) {
            item { Text("Все вещи заняты или в стирке.", color = Color.Gray, modifier = Modifier.padding(8.dp)) }
        } else {
            items(availableItems, key = { "avail_${it.id}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = item.name, style = MaterialTheme.typography.bodyLarge)
                        Text(text = "${item.season} • ${item.weightGrams} г", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    IconButton(onClick = { viewModel.addItemToSuitcase(item) }) {
                        Icon(Icons.Default.Add, contentDescription = "Добавить", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}