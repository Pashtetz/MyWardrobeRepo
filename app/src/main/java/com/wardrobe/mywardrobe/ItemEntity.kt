package com.wardrobe.mywardrobe

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val status: String,
    val lookName: String,
    val season: String,
    val weightGrams: Int,
    val tagsString: String, // Теги через запятую, чтобы не писать TypeConverter
    val isUserCreated: Boolean = false
)

fun ItemEntity.toUiItem(): UiItem = UiItem(
    id = id,
    name = name,
    status = status,
    lookName = lookName,
    season = season,
    weightGrams = weightGrams,
    tags = if (tagsString.isBlank()) emptyList() else tagsString.split(","),
    isLocal = isUserCreated
)

fun UiItem.toEntity(): ItemEntity = ItemEntity(
    id = id,
    name = name,
    status = status,
    lookName = lookName,
    season = season,
    weightGrams = weightGrams,
    tagsString = tags.joinToString(","),
    isUserCreated = isLocal
)