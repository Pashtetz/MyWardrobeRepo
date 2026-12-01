package com.wardrobe.mywardrobe

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiOutfitDao {
    @Query("SELECT * FROM ai_outfit_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): AiOutfitCacheEntity?

    @Query("SELECT * FROM ai_outfit_cache ORDER BY createdAt DESC")
    fun getAllFlow(): Flow<List<AiOutfitCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AiOutfitCacheEntity)

    @Query("DELETE FROM ai_outfit_cache")
    suspend fun clearAll()
}