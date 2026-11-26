package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SeedscapeDao {

    // Custom Scripts
    @Query("SELECT * FROM custom_scripts ORDER BY updatedAt DESC")
    fun observeCustomScripts(): Flow<List<CustomScriptEntity>>

    @Query("SELECT * FROM custom_scripts")
    suspend fun getAllCustomScriptsOnce(): List<CustomScriptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomScript(script: CustomScriptEntity)

    @Query("DELETE FROM custom_scripts WHERE id = :id")
    suspend fun deleteCustomScript(id: String)

    // Saved Wallpapers
    @Query("SELECT * FROM saved_wallpapers ORDER BY createdAt DESC")
    fun observeSavedWallpapers(): Flow<List<SavedWallpaperEntity>>

    @Query("SELECT * FROM saved_wallpapers ORDER BY createdAt DESC")
    suspend fun getSavedWallpapersOnce(): List<SavedWallpaperEntity>

    @Query("SELECT * FROM saved_wallpapers WHERE collectionId = :collectionId ORDER BY createdAt DESC")
    suspend fun getSavedWallpapersInCollectionOnce(collectionId: Long): List<SavedWallpaperEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedWallpaper(item: SavedWallpaperEntity): Long

    @Query("UPDATE saved_wallpapers SET collectionId = :collectionId WHERE id = :wallpaperId")
    suspend fun assignWallpaperToCollection(wallpaperId: Long, collectionId: Long?)

    @Query("DELETE FROM saved_wallpapers WHERE id = :id")
    suspend fun deleteSavedWallpaper(id: Long)

    // Parameter Presets
    @Query("SELECT * FROM parameter_presets ORDER BY createdAt DESC")
    fun observeAllPresets(): Flow<List<ParameterPresetEntity>>

    @Query("SELECT * FROM parameter_presets WHERE scriptId = :scriptId ORDER BY createdAt DESC")
    fun observePresetsForScript(scriptId: String): Flow<List<ParameterPresetEntity>>

    @Query("SELECT * FROM parameter_presets WHERE id = :id")
    suspend fun getPresetById(id: Long): ParameterPresetEntity?

    @Query("SELECT * FROM parameter_presets ORDER BY createdAt DESC")
    suspend fun getAllPresetsOnce(): List<ParameterPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: ParameterPresetEntity): Long

    @Query("DELETE FROM parameter_presets WHERE id = :id")
    suspend fun deletePreset(id: Long)

    // Favorites
    @Query("SELECT scriptId FROM favorite_styles ORDER BY createdAt DESC")
    fun observeFavoriteScriptIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteStyleEntity)

    @Query("DELETE FROM favorite_styles WHERE scriptId = :scriptId")
    suspend fun removeFavorite(scriptId: String)

    // Collections
    @Query("SELECT * FROM collections ORDER BY createdAt DESC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity): Long

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: Long)
}
