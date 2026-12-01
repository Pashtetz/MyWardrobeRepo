package com.wardrobe.mywardrobe

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun AiStylistScreen(viewModel: AiStylistViewModel) {
    val modelLoadState by viewModel.modelLoadState.collectAsState()
    val generationState by viewModel.generationState.collectAsState()
    val compatibility by viewModel.compatibility.collectAsState()
    val savedModelUri by viewModel.savedModelUri.collectAsState()
    val cachedOutfits by viewModel.cachedOutfits.collectAsState()

    val tripTypes = listOf("Пляж", "Бизнес", "Горы", "Спорт")
    val seasons = listOf("Зима", "Весна", "Лето", "Осень")

    var selectedTrip by remember { mutableStateOf("Пляж") }
    var selectedSeason by remember { mutableStateOf("Лето") }
    var days by remember { mutableFloatStateOf(5f) }
    var temperature by remember { mutableStateOf("+28°C") }
    var useWardrobe by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.onModelFileSelected(uri)
        }
    }

    val isGenerating = generationState is AiGenerationState.Loading
    val isModelLoading = modelLoadState is ModelLoadState.Loading ||
            modelLoadState is ModelLoadState.CheckingCompatibility

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Статус локальной модели и проверка совместимости
        item {
            ModelStatusCard(
                compatibility = compatibility,
                modelLoadState = modelLoadState,
                hasSavedUri = !savedModelUri.isNullOrBlank(),
                onPickModel = { modelPickerLauncher.launch(arrayOf("*/*")) },
                onReloadModel = { viewModel.reloadSavedModel() }
            )
        }

        // 2. Параметры генерации образа (Вариант 8)
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "AI-Стилист: параметры поездки",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text("Тип поездки", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tripTypes.forEach { trip ->
                            FilterChip(
                                selected = selectedTrip == trip,
                                onClick = { selectedTrip = trip },
                                label = { Text(trip) }
                            )
                        }
                    }

                    Text("Погода / сезон", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        seasons.forEach { season ->
                            FilterChip(
                                selected = selectedSeason == season,
                                onClick = {
                                    selectedSeason = season
                                    temperature = when (season) {
                                        "Зима" -> "-8°C"
                                        "Весна" -> "+14°C"
                                        "Лето" -> "+28°C"
                                        else -> "+10°C"
                                    }
                                },
                                label = { Text(season) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Дней: ${days.roundToInt()}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = days,
                                onValueChange = { days = it },
                                valueRange = 1f..14f,
                                steps = 12
                            )
                        }
                        OutlinedTextField(
                            value = temperature,
                            onValueChange = { temperature = it.take(8) },
                            label = { Text("Темп.") },
                            singleLine = true,
                            modifier = Modifier.width(105.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Учитывать вещи из моего шкафа",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = useWardrobe,
                            onCheckedChange = { useWardrobe = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isGenerating) {
                            Button(
                                onClick = { viewModel.stopGeneration() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Остановить генерацию")
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.generateOutfit(
                                        tripType = selectedTrip,
                                        season = selectedSeason,
                                        days = days.roundToInt(),
                                        temperature = temperature,
                                        useWardrobe = useWardrobe,
                                        forceRefresh = false
                                    )
                                },
                                enabled = !isModelLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Подобрать образ")
                            }

                            if (generationState is AiGenerationState.Success &&
                                (generationState as AiGenerationState.Success).isFromCache
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.generateOutfit(
                                            tripType = selectedTrip,
                                            season = selectedSeason,
                                            days = days.roundToInt(),
                                            temperature = temperature,
                                            useWardrobe = useWardrobe,
                                            forceRefresh = true
                                        )
                                    },
                                    enabled = !isModelLoading
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Без кэша")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Результат генерации (Loading / Success / Error + Fallback)
        item {
            GenerationResultCard(state = generationState)
        }

        // 4. Кэш сохранённых образов (Room)
        if (cachedOutfits.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "История образов (Кэш БД · ${cachedOutfits.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { viewModel.clearCache() }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Очистить")
                    }
                }
            }

            items(cachedOutfits, key = { it.cacheKey }) { cached ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectCachedOutfit(cached) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "${cached.tripType} • ${cached.season} • ${cached.days} дн. (${cached.temperature})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            cached.responseText.take(120).replace("\n", " ") +
                                    if (cached.responseText.length > 120) "…" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelStatusCard(
    compatibility: DeviceCompatibility,
    modelLoadState: ModelLoadState,
    hasSavedUri: Boolean,
    onPickModel: () -> Unit,
    onReloadModel: () -> Unit
) {
    val containerColor = when (modelLoadState) {
        is ModelLoadState.Loaded -> MaterialTheme.colorScheme.primaryContainer
        is ModelLoadState.Incompatible, is ModelLoadState.Error -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "On-Device LLM (Qwen-2.5-1.5B GGUF)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Устройство: ${compatibility.primaryAbi} • RAM ${"%.1f".format(compatibility.totalRamGb)} ГБ (свободно ${"%.1f".format(compatibility.availRamGb)} ГБ)",
                style = MaterialTheme.typography.bodySmall
            )

            compatibility.warningMessage?.let { warning ->
                Text(
                    warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            when (modelLoadState) {
                ModelLoadState.NotLoaded ->
                    Text("Модель не выбрана. Выберите .gguf файл с устройства (работает полностью офлайн).")
                ModelLoadState.CheckingCompatibility ->
                    Text("Проверка совместимости устройства…")
                is ModelLoadState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Загрузка ${modelLoadState.modelName} в память…")
                    }
                }
                is ModelLoadState.Loaded ->
                    Text(
                        "Готова к работе: ${modelLoadState.modelName} (ctx #${modelLoadState.contextId})",
                        fontWeight = FontWeight.Medium
                    )
                is ModelLoadState.Incompatible ->
                    Text("Устройство несовместимо: ${modelLoadState.reason}")
                is ModelLoadState.Error ->
                    Text("Ошибка загрузки: ${modelLoadState.message}")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPickModel,
                    enabled = compatibility.isSupported && modelLoadState !is ModelLoadState.Loading
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Выбрать .gguf")
                }

                if (hasSavedUri && modelLoadState !is ModelLoadState.Loaded &&
                    modelLoadState !is ModelLoadState.Loading && compatibility.isSupported
                ) {
                    OutlinedButton(onClick = onReloadModel) {
                        Text("Загрузить сохранённую")
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerationResultCard(state: AiGenerationState) {
    when (state) {
        AiGenerationState.Idle -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Выберите параметры поездки и нажмите «Подобрать образ». " +
                            "Если модель не загружена, сработает резервный подбор по вашему гардеробу.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is AiGenerationState.Loading -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        if (state.partialText.isBlank()) "Локальная модель формирует образ…"
                        else state.partialText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        is AiGenerationState.Success -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (state.isFromCache) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (state.isFromCache) "Из кэша Room БД"
                            else "Сгенерировано локально (On-Device)",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(text = state.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is AiGenerationState.Error -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "LLM недоступна: ${state.message}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                    state.fallbackText?.let { fallback ->
                        HorizontalDivider()
                        Text(text = fallback, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}