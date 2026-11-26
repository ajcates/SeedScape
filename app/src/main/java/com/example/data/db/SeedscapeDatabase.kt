package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CustomScriptEntity::class,
        SavedWallpaperEntity::class,
        ParameterPresetEntity::class,
        FavoriteStyleEntity::class,
        CollectionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SeedscapeDatabase : RoomDatabase() {
    abstract fun dao(): SeedscapeDao

    companion object {
        @Volatile
        private var INSTANCE: SeedscapeDatabase? = null

        fun getInstance(context: Context): SeedscapeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SeedscapeDatabase::class.java,
                    "seedscape.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
