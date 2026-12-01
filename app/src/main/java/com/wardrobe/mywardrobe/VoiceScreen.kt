package com.wardrobe.mywardrobe

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

@Composable
fun VoiceScreen(
    voiceViewModel: VoiceViewModel,
    wardrobeViewModel: WardrobeViewModel
) {
    val uiState by voiceViewModel.uiState.collectAsState()
    val isSpeaking by voiceViewModel.isSpeaking.collectAsState()
    val isTtsReady by voiceViewModel.isTtsReady.collectAsState()
    val ttsWarning by voiceViewModel.ttsWarning.collectAsState()
    val preferOffline by voiceViewModel.preferOffline.collectAsState()
    val weightLimitKg by voiceViewModel.weightLimitKg.collectAsState()

    val context = LocalContext.current
    var manualPhrase by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceViewModel.startVoiceInput()
        } else {
            val activity = context as? Activity
            val shouldShowRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(
                    it,
                    Manifest.permission.RECORD_AUDIO
                )
            } ?: true
            voiceViewModel.onPermissionDenied(permanentlyDenied = !shouldShowRationale)
        }
    }

    val isListening = uiState is VoiceUiState.Listening
    val isProcessing = uiState is VoiceUiState.Processing

    val resultToShow: VoiceWeightResult? = when (val s = uiState) {
        is VoiceUiState.Idle -> s.lastResult
        is VoiceUiState.Listening -> s.lastResult
        is VoiceUiState.Processing -> s.lastResult
        is VoiceUiState.Error -> s.lastResult
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Управление голосовым помощником
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Голосовой подсчёт веса",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Назовите вещи для поездки — например: «Две лёгкие футболки, джинсы классические и кроссовки».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Без интернета",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "Работает при скачанном русском голосовом пакете на телефоне",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferOffline,
                            onCheckedChange = { voiceViewModel.setPreferOffline(it) },
                            enabled = !isListening && !isProcessing
                        )
                    }

                    ttsWarning?.let { warning ->
                        Text(
                            text = warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            if (isListening) {
                                voiceViewModel.stopVoiceInput()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    voiceViewModel.startVoiceInput()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(
                            if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isListening -> "Остановить запись"
                                isProcessing -> "Считаю вес…"
                                else -> "Назвать вещи голосом"
                            }
                        )
                    }
                }
            }
        }

        // 2. Статус записи / ошибки
        item {
            VoiceStateBanner(
                state = uiState,
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            )
        }

        // 3. Результат подсчёта веса
        if (resultToShow != null) {
            item {
                val totalKg = resultToShow.totalWeightGrams.toFloat() / 1000f
                val limit = resultToShow.weightLimitKg.coerceAtLeast(1)
                val progress = (totalKg / limit).coerceIn(0f, 1f)
                val isOverweight = totalKg > limit

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Вы сказали: «${resultToShow.rawText}»",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Общий вес: ${resultToShow.totalWeightGrams} г (${"%.2f".format(totalKg)} кг)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Лимит: $weightLimitKg кг",
                                color = if (isOverweight) Color.Red else Color.Unspecified,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            color = if (isOverweight) Color.Red else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                            strokeCap = StrokeCap.Round
                        )

                        Text(
                            resultToShow.spokenSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (isSpeaking) voiceViewModel.stopSpeaking()
                                    else voiceViewModel.speakLastSummary()
                                },
                                enabled = isTtsReady,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (isSpeaking) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSpeaking) "Стоп" else "Озвучить")
                            }

                            Button(
                                onClick = {
                                    resultToShow.matchedItems.forEach { matched ->
                                        wardrobeViewModel.addItemToSuitcase(matched.item)
                                    }
                                    Toast.makeText(
                                        context,
                                        "Добавлено в чемодан: ${resultToShow.matchedItems.size}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                enabled = resultToShow.matchedItems.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Luggage, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("В чемодан")
                            }
                        }
                    }
                }
            }

            if (resultToShow.matchedItems.isNotEmpty()) {
                item {
                    Text(
                        "Найденные вещи (${resultToShow.matchedItems.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(resultToShow.matchedItems, key = { it.item.id }) { matched ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (matched.quantity > 1) "${matched.item.name} × ${matched.quantity}" else matched.item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${matched.item.season} • ${matched.item.weightGrams} г/шт.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Text(
                            text = "${matched.totalWeightGrams} г",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (resultToShow.unmatchedTokens.isNotEmpty()) {
                item {
                    Text(
                        "Не найдено в шкафу: ${resultToShow.unmatchedTokens.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 4. Ввод текстом
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Или введите список текстом",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualPhrase,
                            onValueChange = { manualPhrase = it },
                            placeholder = { Text("2 футболки, джинсы и кроссовки") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { voiceViewModel.processManualPhrase(manualPhrase) },
                            enabled = manualPhrase.isNotBlank()
                        ) {
                            Text("Ок")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceStateBanner(
    state: VoiceUiState,
    onOpenSettings: () -> Unit
) {
    when (state) {
        is VoiceUiState.Idle -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Нажмите кнопку микрофона, чтобы продиктовать список вещей.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is VoiceUiState.Listening -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        if (state.partialText.isBlank()) "Слушаю… Назовите вещи для поездки"
                        else "Распознаю: «${state.partialText}»",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        is VoiceUiState.Processing -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        "Подсчитываю вес…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        is VoiceUiState.Error -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Medium
                    )
                    if (state.canOpenSettings) {
                        OutlinedButton(onClick = onOpenSettings) {
                            Text("Открыть настройки разрешений")
                        }
                    }
                }
            }
        }
    }
}