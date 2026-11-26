package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_scripts")
data class CustomScriptEntity(
    @PrimaryKey val id: String,
    val version: String,
    val name: String,
    val author: String,
    val description: String,
    val category: String,
    val tagsCsv: String,
    val engine: String,
    val sourceCode: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_wallpapers")
data class SavedWallpaperEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val scriptId: String,
    val scriptVersion: String,
    val seed: String,
    val paramsJson: String,
    val thumbnailPath: String,
    val collectionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "parameter_presets")
data class ParameterPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val scriptId: String,
    val scriptVersion: String,
    val seed: String,
    val paramsJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_styles")
data class FavoriteStyleEntity(
    @PrimaryKey val scriptId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
