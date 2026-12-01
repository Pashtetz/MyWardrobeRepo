package com.wardrobe.mywardrobe

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class SuitcaseExport(
    val formatVersion: Int = 1,
    val exportedAt: String = "",
    val tripType: String,
    val weatherCondition: String,
    val weightLimitKg: Int,
    val totalWeightGrams: Int,
    val items: List<ExportItem> = emptyList()
)

@Serializable
data class ExportItem(
    val id: String,
    val name: String,
    val lookName: String = "",
    val season: String,
    val weightGrams: Int = 300,
    val tags: List<String> = emptyList()
)

fun TripSuitcase.toExport(): SuitcaseExport = SuitcaseExport(
    exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()),
    tripType = tripType,
    weatherCondition = weatherCondition,
    weightLimitKg = weightLimitKg,
    totalWeightGrams = packedItems.sumOf { it.weightGrams },
    items = packedItems.map {
        ExportItem(it.id, it.name, it.lookName, it.season, it.weightGrams, it.tags)
    }
)

fun ExportItem.toUiItem(): UiItem = UiItem(
    id = id,
    name = name,
    status = "В поездке",
    lookName = lookName.ifBlank { "Импорт" },
    season = season,
    weightGrams = weightGrams,
    tags = tags,
    isLocal = true
)