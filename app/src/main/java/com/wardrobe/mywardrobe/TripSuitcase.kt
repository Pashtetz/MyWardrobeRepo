package com.wardrobe.mywardrobe

data class TripSuitcase(
    val tripType: String = "Пляж",
    val weatherCondition: String = "Лето",
    val weightLimitKg: Int = 10,
    val packedItems: List<UiItem> = emptyList()
)
