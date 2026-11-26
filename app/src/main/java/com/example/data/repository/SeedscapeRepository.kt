package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.db.CollectionEntity
import com.example.data.db.CustomScriptEntity
import com.example.data.db.FavoriteStyleEntity
import com.example.data.db.ParameterPresetEntity
import com.example.data.db.SavedWallpaperEntity
import com.example.data.db.SeedscapeDao
import com.example.engine.model.ParameterValue
import com.example.engine.model.RenderRequest
import com.example.engine.model.RenderResult
import com.example.engine.model.WallpaperScript
import com.example.engine.renderer.WallpaperRendererEngine
import com.example.engine.schema.ParameterSchemaParser
import com.example.engine.seed.SeedUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class SeedscapeRepository(
    private val appContext: Context,
    private val dao: SeedscapeDao,
    val renderer: WallpaperRendererEngine
) {
    companion object {
        private const val TAG = "SeedscapeRepo"
        private val BUILT_IN_ASSET_FILES = listOf(
            "scripts/minimalist_geometry.js",
            "scripts/abstract_fluid_gradients.js",
            "scripts/retro_vaporwave.js",
            "scripts/recursive_fractals.js",
            "scripts/isometric_geometry.js",
            "scripts/particle_flow_fields.js"
        )
    }

    private val thumbCacheDir: File by lazy {
        File(appContext.cacheDir, "thumbnails").apply { mkdirs() }
    }

    private val savedThumbDir: File by lazy {
        File(appContext.filesDir, "saved_thumbnails").apply { mkdirs() }
    }

    private val _builtInScripts = MutableStateFlow<List<WallpaperScript>>(emptyList())
    val builtInScripts: StateFlow<List<WallpaperScript>> = _builtInScripts.asStateFlow()

    private val parsedCustomCache = mutableMapOf<String, WallpaperScript>()
    private val _parsedCustomScripts = MutableStateFlow<List<WallpaperScript>>(emptyList())

    val allScripts: Flow<List<WallpaperScript>> =
        combine(_builtInScripts, _parsedCustomScripts) { builtIns, customs ->
            builtIns + customs
        }

    val favoriteScriptIds: Flow<List<String>> = dao.observeFavoriteScriptIds()
    val savedWallpapers: Flow<List<SavedWallpaperEntity>> = dao.observeSavedWallpapers()
    val allPresets: Flow<List<ParameterPresetEntity>> = dao.observeAllPresets()
    val collections: Flow<List<CollectionEntity>> = dao.observeCollections()
    val customScriptEntities: Flow<List<CustomScriptEntity>> = dao.observeCustomScripts()

    fun observePresetsForScript(scriptId: String): Flow<List<ParameterPresetEntity>> =
        dao.observePresetsForScript(scriptId)

    suspend fun loadBuiltInScripts() {
        // Phase 1: Instant basic metadata from assets so UI never waits
        val initialSources = withContext(Dispatchers.IO) {
            BUILT_IN_ASSET_FILES.mapNotNull { path ->
                runCatching {
                    appContext.assets.open(path).bufferedReader().use { it.readText() }
                }.onFailure { Log.e(TAG, "Failed to read built-in script $path", it) }.getOrNull()
            }
        }
        if (_builtInScripts.value.isEmpty()) {
            _builtInScripts.value = initialSources.map {
                ParameterSchemaParser.extractBasicMetadataFromSource(it, isBuiltIn = true)
            }
        }
        // Phase 2: Inspect through WebView JS runtime to obtain complete parameter schemas & presets
        val inspected = mutableListOf<WallpaperScript>()
        for (src in initialSources) {
            val res = renderer.inspectScript(src, isBuiltIn = true)
            if (res.ok && res.script != null) {
                inspected.add(res.script)
            } else {
                Log.w(TAG, "Built-in inspection fallback: ${res.error}")
                inspected.add(ParameterSchemaParser.extractBasicMetadataFromSource(src, isBuiltIn = true))
            }
        }
        _builtInScripts.value = inspected
    }

    suspend fun syncCustomScripts(entities: List<CustomScriptEntity>) {
        val result = mutableListOf<WallpaperScript>()
        for (entity in entities) {
            val cacheKey = "${entity.id}:${entity.updatedAt}"
            val cached = parsedCustomCache[cacheKey]
            if (cached != null) {
                result.add(cached)
            } else {
                val res = renderer.inspectScript(entity.sourceCode, isBuiltIn = false)
                val parsed = if (res.ok && res.script != null) {
                    res.script.copy(id = entity.id, isBuiltIn = false)
                } else {
                    ParameterSchemaParser.extractBasicMetadataFromSource(entity.sourceCode, isBuiltIn = false)
                        .copy(id = entity.id)
                }
                parsedCustomCache[cacheKey] = parsed
                result.add(parsed)
            }
        }
        _parsedCustomScripts.value = result
    }

    suspend fun saveCustomScript(sourceCode: String, existingId: String? = null): Result<WallpaperScript> {
        val inspect = renderer.inspectScript(sourceCode, isBuiltIn = false)
        if (!inspect.ok || inspect.script == null || !inspect.hasRender) {
            return Result.failure(IllegalArgumentException(inspect.error ?: "Script is missing a valid render() function."))
        }
        val script = inspect.script
        val finalId = existingId?.takeIf { it.isNotBlank() } ?: script.id.ifBlank { "custom-${System.currentTimeMillis()}" }
        val now = System.currentTimeMillis()
        dao.upsertCustomScript(
            CustomScriptEntity(
                id = finalId,
                version = script.version,
                name = script.name,
                author = script.author,
                description = script.description,
                category = script.category,
                tagsCsv = script.tags.joinToString(","),
                engine = script.engine.id,
                sourceCode = sourceCode,
                createdAt = now,
                updatedAt = now
            )
        )
        val saved = script.copy(id = finalId, isBuiltIn = false)
        return Result.success(saved)
    }

    suspend fun deleteCustomScript(id: String) {
        dao.deleteCustomScript(id)
    }

    suspend fun toggleFavorite(scriptId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) dao.removeFavorite(scriptId)
        else dao.addFavorite(FavoriteStyleEntity(scriptId = scriptId))
    }

    suspend fun saveWallpaper(
        title: String,
        script: WallpaperScript,
        seed: String,
        params: Map<String, ParameterValue>,
        previewBitmap: Bitmap?,
        collectionId: Long? = null
    ): Long {
        val paramsJson = ParameterSchemaParser.toCanonicalParamsJson(params)
        val thumbPath = withContext(Dispatchers.IO) {
            if (previewBitmap != null) {
                val file = File(savedThumbDir, "wp_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    previewBitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
                file.absolutePath
            } else ""
        }
        return dao.insertSavedWallpaper(
            SavedWallpaperEntity(
                title = title.ifBlank { "${script.name} · $seed" },
                scriptId = script.id,
                scriptVersion = script.version,
                seed = seed,
                paramsJson = paramsJson,
                thumbnailPath = thumbPath,
                collectionId = collectionId
            )
        )
    }

    suspend fun deleteSavedWallpaper(item: SavedWallpaperEntity) {
        dao.deleteSavedWallpaper(item.id)
        if (item.thumbnailPath.isNotBlank()) {
            withContext(Dispatchers.IO) { File(item.thumbnailPath).delete() }
        }
    }

    suspend fun assignWallpaperToCollection(wallpaperId: Long, collectionId: Long?) {
        dao.assignWallpaperToCollection(wallpaperId, collectionId)
    }

    suspend fun savePreset(
        name: String,
        script: WallpaperScript,
        seed: String,
        params: Map<String, ParameterValue>
    ): Long {
        return dao.insertPreset(
            ParameterPresetEntity(
                name = name.ifBlank { "${script.name} Preset" },
                scriptId = script.id,
                scriptVersion = script.version,
                seed = seed,
                paramsJson = ParameterSchemaParser.toCanonicalParamsJson(params)
            )
        )
    }

    suspend fun deletePreset(id: Long) = dao.deletePreset(id)

    suspend fun createCollection(name: String, description: String = ""): Long =
        dao.insertCollection(CollectionEntity(name = name.trim(), description = description.trim()))

    suspend fun deleteCollection(id: Long) = dao.deleteCollection(id)

    suspend fun getOrRenderThumbnail(script: WallpaperScript): Bitmap? {
        val defaultPreset = script.presets.firstOrNull()
        val seed = defaultPreset?.seed ?: "${script.id}-hero"
        val params = defaultPreset?.params ?: script.defaultParams()
        val key = SeedUtils.cacheKey(
            scriptId = script.id,
            scriptVersion = script.version,
            seed = seed,
            canonicalParamsJson = ParameterSchemaParser.toCanonicalParamsJson(params),
            width = 360,
            height = 540
        )
        val cacheFile = File(thumbCacheDir, "$key.png")
        val existing = withContext(Dispatchers.IO) {
            if (cacheFile.exists() && cacheFile.length() > 100) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            } else null
        }
        if (existing != null) return existing

        val res = renderer.render(
            RenderRequest(
                scriptId = script.id,
                sourceCode = script.sourceCode,
                width = 360,
                height = 540,
                seed = seed,
                params = params,
                format = "image/png",
                timeoutMs = 12_000L
            )
        )
        return when (res) {
            is RenderResult.Success -> {
                withContext(Dispatchers.IO) {
                    runCatching {
                        FileOutputStream(cacheFile).use { it.write(res.encodedBytes) }
                    }
                }
                res.bitmap
            }
            is RenderResult.Failure -> {
                Log.w(TAG, "Thumbnail render failed for ${script.id}: ${res.error}")
                null
            }
        }
    }

    suspend fun clearThumbnailCache(): Int = withContext(Dispatchers.IO) {
        val files = thumbCacheDir.listFiles().orEmpty()
        var count = 0
        for (f in files) {
            if (f.delete()) count++
        }
        count
    }

    suspend fun getAllScriptsSnapshot(): List<WallpaperScript> {
        if (_builtInScripts.value.isEmpty()) {
            loadBuiltInScripts()
        }
        val customs = dao.getAllCustomScriptsOnce()
        syncCustomScripts(customs)
        return _builtInScripts.value + _parsedCustomScripts.value
    }

    suspend fun getSavedWallpapersSnapshot(): List<SavedWallpaperEntity> = dao.getSavedWallpapersOnce()

    suspend fun getSavedWallpapersInCollectionSnapshot(collectionId: Long): List<SavedWallpaperEntity> =
        dao.getSavedWallpapersInCollectionOnce(collectionId)
}
