package com.wardrobe.mywardrobe

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ItemEntity::class, AiOutfitCacheEntity::class],
    version = 2,
    exportSchema = false
)
abstract class WardrobeDatabase : RoomDatabase() {
    abstract fun wardrobeDao(): WardrobeDao
    abstract fun aiOutfitDao(): AiOutfitDao

    companion object {
        @Volatile
        private var INSTANCE: WardrobeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_outfit_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `tripType` TEXT NOT NULL,
                        `season` TEXT NOT NULL,
                        `days` INTEGER NOT NULL,
                        `temperature` TEXT NOT NULL,
                        `useWardrobe` INTEGER NOT NULL,
                        `prompt` TEXT NOT NULL,
                        `responseText` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): WardrobeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    WardrobeDatabase::class.java,
                    "wardrobe_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}