package com.wardrobe.mywardrobe

import kotlinx.serialization.Serializable

@Serializable
data class ItemDto(
    val id: String,
    val name: String,
    val lookName: String = "",
    val season: String,
    val weightGrams: Int = 300,
    val tags: List<String> = emptyList()
)

fun ItemDto.toUiItem(): UiItem = UiItem(
    id = id,
    name = name,
    status = "В шкафу",
    lookName = lookName.ifBlank { "Без образа" },
    season = season,
    weightGrams = weightGrams,
    tags = tags,
    isLocal = false
)