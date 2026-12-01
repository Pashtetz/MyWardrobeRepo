package com.wardrobe.mywardrobe

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WardrobeDao {
    @Query("SELECT * FROM items ORDER BY season, name")
    fun getAllItemsFlow(): Flow<List<ItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ItemEntity>)

    @Query("UPDATE items SET status = :newStatus WHERE id = :itemId")
    suspend fun updateStatus(itemId: String, newStatus: String)

    @Query("DELETE FROM items WHERE id = :itemId")
    suspend fun deleteItem(itemId: String)

    @Query("SELECT COUNT(*) FROM items")
    suspend fun getCount(): Int
}