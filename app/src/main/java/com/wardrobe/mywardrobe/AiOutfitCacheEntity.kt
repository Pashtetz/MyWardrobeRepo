package com.wardrobe.mywardrobe

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_outfit_cache")
data class AiOutfitCacheEntity(
    @PrimaryKey val cacheKey: String,
    val tripType: String,
    val season: String,
    val days: Int,
    val temperature: String,
    val useWardrobe: Boolean,
    val prompt: String,
    val responseText: String,
    val createdAt: Long = System.currentTimeMillis()
)