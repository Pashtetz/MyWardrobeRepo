package com.wardrobe.mywardrobe

data class UiItem(
    val id: String,
    val name: String,
    val status: String,
    val lookName: String,
    val season: String,
    val weightGrams: Int = 300,
    val tags: List<String> = emptyList(),
    val isLocal: Boolean = false // true для вещей, созданных пользователем
)