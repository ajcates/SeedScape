package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiScriptOutcome
import com.example.ai.GeminiScriptGenerator
import com.example.data.db.CollectionEntity
import com.example.data.db.ParameterPresetEntity
import com.example.data.db.SavedWallpaperEntity
import com.example.data.db.SeedscapeDatabase
import com.example.data.prefs.AppThemeMode
import com.example.data.prefs.AutoRegenMode
import com.example.data.prefs.PreviewQuality
import com.example.data.prefs.SettingsPreferences
import com.example.data.prefs.UserSettings
import com.example.data.repository.SeedscapeRepository
import com.example.engine.model.ConsoleLogEntry
import com.example.engine.model.ParameterValue
import com.example.engine.model.RenderEngine
import com.example.engine.model.RenderRequest
import com.example.engine.model.RenderResult
import com.example.engine.model.ScriptPreset
import com.example.engine.model.WallpaperScript
import com.example.engine.renderer.WallpaperRendererEngine
import com.example.engine.schema.ParameterSchemaParser
import com.example.engine.seed.SeedUtils
import com.example.engine.templates.ScriptTemplates
import com.example.engine.validation.ScriptValidationResult
import com.example.engine.validation.ScriptValidator
import com.example.export.ExportConfig
import com.example.export.ExportOutcome
import com.example.export.ImageExportManager
import com.example.export.MemoryCheckResult
import com.example.export.NormalizedCrop
import com.example.export.WallpaperSetterManager
import com.example.export.WallpaperTarget
import com.example.worker.WallpaperScheduleManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudioUiState(
    val script: WallpaperScript? = null,
    val seed: String = SeedUtils.generateRandomSeed(),
    val params: Map<String, ParameterValue> = emptyMap(),
    val previewBitmap: Bitmap? = null,
    val isRendering: Boolean = false,
    val renderTimeMs: Long = 0L,
    val renderError: String? = null,
    val logs: List<ConsoleLogEntry> = emptyList(),
    val showHomeOverlay: Boolean = false,
    val isFullScreen: Boolean = false,
    val isExporting: Boolean = false,
    val isApplyingWallpaper: Boolean = false
)

data class ScriptEditorUiState(
    val editingScriptId: String? = null,
    val sourceCode: String = ScriptTemplates.canvas2dStarter,
    val seed: String = "editor-preview-42",
    val validation: ScriptValidationResult = ScriptValidator.validateSource(ScriptTemplates.canvas2dStarter),
    val inspectedScript: WallpaperScript? = null,
    val previewBitmap: Bitmap? = null,
    val isRunning: Boolean = false,
    val renderTimeMs: Long = 0L,
    val runtimeError: String? = null,
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val isAiGenerating: Boolean = false,
    val aiStatusMessage: String? = null,
    val aiError: String? = null
)

class SeedscapeViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "SeedscapeVM"
    }

    private val database = SeedscapeDatabase.getInstance(application)
    val rendererEngine = WallpaperRendererEngine(application)
    val repository = SeedscapeRepository(application, database.dao(), rendererEngine)
    val settingsPrefs = SettingsPreferences(application)
    val exportManager = ImageExportManager(application, rendererEngine)
    val wallpaperSetter = WallpaperSetterManager(application)
    private val geminiGenerator = GeminiScriptGenerator()

    val userSettings: StateFlow<UserSettings> = settingsPrefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val allScripts: StateFlow<List<WallpaperScript>> = repository.allScripts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteScriptIds: StateFlow<List<String>> = repository.favoriteScriptIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedWallpapers: StateFlow<List<SavedWallpaperEntity>> = repository.savedWallpapers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allPresets: StateFlow<List<ParameterPresetEntity>> = repository.allPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val collections: StateFlow<List<CollectionEntity>> = repository.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _thumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val thumbnails: StateFlow<Map<String, Bitmap>> = _thumbnails.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _editorState = MutableStateFlow(ScriptEditorUiState())
    val editorState: StateFlow<ScriptEditorUiState> = _editorState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var studioRenderJob: Job? = null
    private var exportJob: Job? = null
    private val inFlightThumbnails = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.loadBuiltInScripts()
        }
        viewModelScope.launch {
            repository.customScriptEntities.collectLatest { entities ->
                repository.syncCustomScripts(entities)
            }
        }
        viewModelScope.launch {
            allScripts.collectLatest { scripts ->
                // Refresh currently open Studio script if parameters finished hydrating
                val current = _studioState.value.script
                if (current != null) {
                    val updated = scripts.find { it.id == current.id }
                    if (updated != null && updated.parameters.size != current.parameters.size) {
                        val merged = updated.defaultParams().toMutableMap()
                        merged.putAll(_studioState.value.params)
                        _studioState.update { it.copy(script = updated, params = merged) }
                    }
                }
            }
        }
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun requestThumbnail(script: WallpaperScript) {
        val key = "${script.id}:${script.version}"
        if (_thumbnails.value.containsKey(script.id) || !inFlightThumbnails.add(key)) return
        viewModelScope.launch {
            try {
                val bmp = repository.getOrRenderThumbnail(script)
                if (bmp != null) {
                    _thumbnails.update { it + (script.id to bmp) }
                }
            } finally {
                inFlightThumbnails.remove(key)
            }
        }
    }

    fun toggleFavorite(scriptId: String) {
        viewModelScope.launch {
            val isFav = scriptId in favoriteScriptIds.value
            repository.toggleFavorite(scriptId, isFav)
        }
    }

    // ==================== Customization Studio ====================

    fun openStyleInStudio(
        script: WallpaperScript,
        initialSeed: String? = null,
        initialParamsJson: String? = null
    ) {
        val defaultPreset = script.presets.firstOrNull()
        val seed = initialSeed ?: defaultPreset?.seed ?: SeedUtils.generateRandomSeed()
        val params = when {
            !initialParamsJson.isNullOrBlank() ->
                ParameterSchemaParser.parseParamsJsonString(initialParamsJson, script.parameters)
            defaultPreset != null -> defaultPreset.params
            else -> script.defaultParams()
        }
        _studioState.value = StudioUiState(
            script = script,
            seed = seed,
            params = params,
            previewBitmap = _thumbnails.value[script.id],
            isRendering = true
        )
        scheduleStudioRender(immediate = true)
    }

    fun openSavedWallpaperInStudio(item: SavedWallpaperEntity): Boolean {
        val script = allScripts.value.find { it.id == item.scriptId } ?: return false
        openStyleInStudio(script, initialSeed = item.seed, initialParamsJson = item.paramsJson)
        return true
    }

    fun openPresetInStudio(preset: ParameterPresetEntity): Boolean {
        val script = allScripts.value.find { it.id == preset.scriptId } ?: return false
        openStyleInStudio(script, initialSeed = preset.seed, initialParamsJson = preset.paramsJson)
        return true
    }

    fun updateStudioParam(paramId: String, value: ParameterValue) {
        val current = _studioState.value
        val def = current.script?.parameters?.find { it.id == paramId }
        val validated = if (def != null) ParameterSchemaParser.validateValue(def, value) else value
        _studioState.update { it.copy(params = it.params + (paramId to validated)) }
        scheduleStudioRender(immediate = false)
    }

    fun updateStudioSeed(newSeed: String) {
        _studioState.update { it.copy(seed = newSeed) }
        scheduleStudioRender(immediate = false)
    }

    fun generateNewStudioSeed() {
        _studioState.update { it.copy(seed = SeedUtils.generateRandomSeed()) }
        scheduleStudioRender(immediate = true)
    }

    fun applyBuiltInPreset(preset: ScriptPreset) {
        _studioState.update { it.copy(seed = preset.seed, params = preset.params) }
        scheduleStudioRender(immediate = true)
    }

    fun applySavedPreset(preset: ParameterPresetEntity) {
        val script = _studioState.value.script ?: return
        val parsed = ParameterSchemaParser.parseParamsJsonString(preset.paramsJson, script.parameters)
        _studioState.update { it.copy(seed = preset.seed, params = parsed) }
        scheduleStudioRender(immediate = true)
    }

    fun resetStudioParams() {
        val script = _studioState.value.script ?: return
        _studioState.update { it.copy(params = script.defaultParams()) }
        scheduleStudioRender(immediate = true)
    }

    fun toggleHomeOverlay() {
        _studioState.update { it.copy(showHomeOverlay = !it.showHomeOverlay) }
    }

    fun toggleFullScreen() {
        _studioState.update { it.copy(isFullScreen = !it.isFullScreen) }
    }

    private fun scheduleStudioRender(immediate: Boolean) {
        studioRenderJob?.cancel()
        studioRenderJob = viewModelScope.launch {
            val settings = userSettings.value
            if (!immediate) {
                delay(settings.debounceMs.toLong())
            }
            val state = _studioState.value
            val script = state.script ?: return@launch
            _studioState.update { it.copy(isRendering = true, renderError = null) }

            val shortEdge = settings.previewQuality.shortEdgePx
            val previewW = shortEdge
            val previewH = (shortEdge * 16) / 9

            when (val res = rendererEngine.render(
                RenderRequest(
                    scriptId = script.id,
                    sourceCode = script.sourceCode,
                    width = previewW,
                    height = previewH,
                    seed = state.seed,
                    params = state.params,
                    timeoutMs = 15_000L
                )
            )) {
                is RenderResult.Success -> {
                    _studioState.update {
                        it.copy(
                            previewBitmap = res.bitmap,
                            isRendering = false,
                            renderTimeMs = res.renderMs,
                            renderError = null,
                            logs = res.logs
                        )
                    }
                }
                is RenderResult.Failure -> {
                    _studioState.update {
                        it.copy(
                            isRendering = false,
                            renderError = res.error,
                            logs = res.logs
                        )
                    }
                }
            }
        }
    }

    fun saveCurrentToLibrary(title: String, collectionId: Long? = null) {
        val state = _studioState.value
        val script = state.script ?: return
        viewModelScope.launch {
            repository.saveWallpaper(
                title = title,
                script = script,
                seed = state.seed,
                params = state.params,
                previewBitmap = state.previewBitmap,
                collectionId = collectionId
            )
            emitMessage("Saved to Library")
        }
    }

    fun saveCurrentAsPreset(name: String) {
        val state = _studioState.value
        val script = state.script ?: return
        viewModelScope.launch {
            repository.savePreset(
                name = name,
                script = script,
                seed = state.seed,
                params = state.params
            )
            emitMessage("Preset \"$name\" saved")
        }
    }

    // ==================== Export & Wallpaper Apply ====================

    fun checkExportMemory(width: Int, height: Int): MemoryCheckResult =
        exportManager.checkMemory(width, height)

    fun exportWallpaper(config: ExportConfig, shareAfter: Boolean) {
        val state = _studioState.value
        val script = state.script ?: return
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _studioState.update { it.copy(isExporting = true) }
            try {
                val outcome = if (shareAfter) {
                    exportManager.renderForShare(script, state.seed, state.params, config)
                } else {
                    exportManager.renderAndSaveToGallery(script, state.seed, state.params, config)
                }
                when (outcome) {
                    is ExportOutcome.SavedToGallery ->
                        emitMessage("Saved ${outcome.displayName} (${outcome.width}×${outcome.height}) to Pictures/Seedscape")
                    is ExportOutcome.ReadyToShare -> {
                        exportManager.launchShareSheet(outcome.uri, outcome.mimeType, outcome.displayName)
                    }
                    is ExportOutcome.Error ->
                        emitMessage("Export failed: ${outcome.message}")
                }
            } catch (e: CancellationException) {
                emitMessage("Export cancelled")
                throw e
            } finally {
                _studioState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _studioState.update { it.copy(isExporting = false) }
    }

    fun applyCurrentAsWallpaper(target: WallpaperTarget, crop: NormalizedCrop) {
        val state = _studioState.value
        val script = state.script ?: return
        viewModelScope.launch {
            _studioState.update { it.copy(isApplyingWallpaper = true) }
            try {
                val dm = getApplication<Application>().resources.displayMetrics
                val w = dm.widthPixels.coerceIn(720, 2160)
                val h = dm.heightPixels.coerceIn(1280, 3840)
                when (val render = rendererEngine.render(
                    RenderRequest(
                        scriptId = script.id,
                        sourceCode = script.sourceCode,
                        width = w,
                        height = h,
                        seed = state.seed,
                        params = state.params,
                        timeoutMs = 30_000L
                    )
                )) {
                    is RenderResult.Success -> {
                        val applied = wallpaperSetter.applyWallpaper(render.bitmap, target, crop)
                        render.bitmap.recycle()
                        if (applied.isSuccess) {
                            emitMessage("Wallpaper applied to ${target.label}")
                        } else {
                            emitMessage("Failed to apply wallpaper: ${applied.exceptionOrNull()?.localizedMessage}")
                        }
                    }
                    is RenderResult.Failure -> {
                        emitMessage("Render failed: ${render.error}")
                    }
                }
            } finally {
                _studioState.update { it.copy(isApplyingWallpaper = false) }
            }
        }
    }

    // ==================== Library Operations ====================

    fun deleteSavedWallpaper(item: SavedWallpaperEntity) {
        viewModelScope.launch {
            repository.deleteSavedWallpaper(item)
            emitMessage("Deleted saved wallpaper")
        }
    }

    fun assignWallpaperCollection(wallpaperId: Long, collectionId: Long?) {
        viewModelScope.launch {
            repository.assignWallpaperToCollection(wallpaperId, collectionId)
            emitMessage("Updated collection")
        }
    }

    fun deletePreset(id: Long) {
        viewModelScope.launch {
            repository.deletePreset(id)
            emitMessage("Deleted preset")
        }
    }

    fun createCollection(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCollection(name, description)
            emitMessage("Collection \"$name\" created")
        }
    }

    fun deleteCollection(id: Long) {
        viewModelScope.launch {
            repository.deleteCollection(id)
            emitMessage("Collection removed")
        }
    }

    // ==================== Script Editor & Gemini AI ====================

    fun openNewScriptInEditor(engine: RenderEngine) {
        val starter = if (engine == RenderEngine.P5) ScriptTemplates.p5Starter else ScriptTemplates.canvas2dStarter
        _editorState.value = ScriptEditorUiState(
            editingScriptId = null,
            sourceCode = starter,
            seed = SeedUtils.generateRandomSeed(),
            validation = ScriptValidator.validateSource(starter)
        )
        runEditorPreview()
    }

    fun openScriptInEditor(script: WallpaperScript, asDuplicate: Boolean = false) {
        val code = if (asDuplicate) {
            val newId = "${script.id}-copy-${(100..999).random()}"
            script.sourceCode
                .replaceFirst(Regex("""id\s*:\s*["'`][^"'`]+["'`]"""), """id: "$newId"""")
                .replaceFirst(Regex("""name\s*:\s*["'`]([^"'`]+)["'`]"""), """name: "$1 Copy"""")
        } else {
            script.sourceCode
        }
        _editorState.value = ScriptEditorUiState(
            editingScriptId = if (asDuplicate || script.isBuiltIn) null else script.id,
            sourceCode = code,
            seed = script.presets.firstOrNull()?.seed ?: SeedUtils.generateRandomSeed(),
            validation = ScriptValidator.validateSource(code)
        )
        runEditorPreview()
    }

    fun loadImportedScriptIntoEditor(sourceCode: String) {
        _editorState.value = ScriptEditorUiState(
            editingScriptId = null,
            sourceCode = sourceCode,
            seed = SeedUtils.generateRandomSeed(),
            validation = ScriptValidator.validateSource(sourceCode)
        )
        runEditorPreview()
    }

    fun updateEditorCode(newCode: String) {
        _editorState.update {
            it.copy(
                sourceCode = newCode,
                validation = ScriptValidator.validateSource(newCode)
            )
        }
    }

    fun runEditorPreview() {
        val state = _editorState.value
        val staticValidation = ScriptValidator.validateSource(state.sourceCode)
        if (!staticValidation.isValid) {
            _editorState.update {
                it.copy(
                    validation = staticValidation,
                    runtimeError = staticValidation.errors.firstOrNull()?.message
                )
            }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isRunning = true, runtimeError = null) }
            val inspect = rendererEngine.inspectScript(state.sourceCode, isBuiltIn = false)
            if (!inspect.ok || inspect.script == null) {
                _editorState.update {
                    it.copy(
                        isRunning = false,
                        runtimeError = inspect.error ?: "Invalid script structure.",
                        consoleLogs = inspect.logs
                    )
                }
                return@launch
            }
            val parsedScript = inspect.script
            val fullValidation = ScriptValidator.validateSource(state.sourceCode, parsedScript.parameters)
            val res = rendererEngine.render(
                RenderRequest(
                    scriptId = parsedScript.id,
                    sourceCode = state.sourceCode,
                    width = 480,
                    height = 800,
                    seed = state.seed,
                    params = parsedScript.defaultParams(),
                    timeoutMs = 10_000L
                )
            )
            when (res) {
                is RenderResult.Success -> {
                    _editorState.update {
                        it.copy(
                            validation = fullValidation,
                            inspectedScript = parsedScript,
                            previewBitmap = res.bitmap,
                            isRunning = false,
                            renderTimeMs = res.renderMs,
                            runtimeError = null,
                            consoleLogs = inspect.logs + res.logs
                        )
                    }
                }
                is RenderResult.Failure -> {
                    _editorState.update {
                        it.copy(
                            validation = fullValidation,
                            inspectedScript = parsedScript,
                            isRunning = false,
                            runtimeError = res.error,
                            consoleLogs = inspect.logs + res.logs
                        )
                    }
                }
            }
        }
    }

    fun saveEditorScript(onSaved: (WallpaperScript) -> Unit = {}) {
        val state = _editorState.value
        val validation = ScriptValidator.validateSource(state.sourceCode)
        if (!validation.isValid) {
            emitMessage("Fix script errors before installing.")
            return
        }
        viewModelScope.launch {
            val result = repository.saveCustomScript(state.sourceCode, state.editingScriptId)
            result.onSuccess { saved ->
                _editorState.update { it.copy(editingScriptId = saved.id, inspectedScript = saved) }
                emitMessage("Installed \"${saved.name}\"")
                onSaved(saved)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to install script")
            }
        }
    }

    fun deleteCustomScript(id: String) {
        viewModelScope.launch {
            repository.deleteCustomScript(id)
            emitMessage("Custom script deleted")
        }
    }

    fun generateScriptWithAi(prompt: String, preferredEngine: RenderEngine) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _editorState.update {
                it.copy(
                    isAiGenerating = true,
                    aiError = null,
                    aiStatusMessage = "Generating ${preferredEngine.displayName} script with Gemini…"
                )
            }
            when (val outcome = geminiGenerator.generateNewScript(prompt, preferredEngine)) {
                is AiScriptOutcome.Success -> {
                    val code = outcome.payload.sourceCode
                    _editorState.update {
                        it.copy(
                            editingScriptId = null,
                            sourceCode = code,
                            seed = outcome.payload.recommendedSeed,
                            validation = ScriptValidator.validateSource(code),
                            isAiGenerating = false,
                            aiStatusMessage = outcome.payload.summary,
                            aiError = null
                        )
                    }
                    runEditorPreview()
                }
                is AiScriptOutcome.Error -> {
                    Log.e(TAG, "AI script generation error: ${outcome.message}")
                    _editorState.update {
                        it.copy(
                            isAiGenerating = false,
                            aiStatusMessage = null,
                            aiError = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun refineCurrentEditorScriptWithAi(instruction: String) {
        if (instruction.isBlank()) return
        val currentCode = _editorState.value.sourceCode
        viewModelScope.launch {
            _editorState.update {
                it.copy(
                    isAiGenerating = true,
                    aiError = null,
                    aiStatusMessage = "Refining script with Gemini…"
                )
            }
            when (val outcome = geminiGenerator.refineScript(currentCode, instruction)) {
                is AiScriptOutcome.Success -> {
                    val code = outcome.payload.sourceCode
                    _editorState.update {
                        it.copy(
                            sourceCode = code,
                            validation = ScriptValidator.validateSource(code),
                            isAiGenerating = false,
                            aiStatusMessage = outcome.payload.summary,
                            aiError = null
                        )
                    }
                    runEditorPreview()
                }
                is AiScriptOutcome.Error -> {
                    _editorState.update {
                        it.copy(
                            isAiGenerating = false,
                            aiStatusMessage = null,
                            aiError = outcome.message
                        )
                    }
                }
            }
        }
    }

    // ==================== Settings & WorkManager ====================

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsPrefs.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsPrefs.setDynamicColor(enabled) }
    }

    fun setPreviewQuality(quality: PreviewQuality) {
        viewModelScope.launch { settingsPrefs.setPreviewQuality(quality) }
    }

    fun setDebounceMs(ms: Int) {
        viewModelScope.launch { settingsPrefs.setDebounceMs(ms) }
    }

    fun updateAutoRegenSchedule(
        enabled: Boolean,
        mode: AutoRegenMode,
        intervalHours: Int,
        targetScriptId: String,
        targetCollectionId: Long,
        targetScreen: String
    ) {
        viewModelScope.launch {
            settingsPrefs.updateAutoRegen(
                enabled, mode, intervalHours, targetScriptId, targetCollectionId, targetScreen
            )
            WallpaperScheduleManager.syncSchedule(getApplication(), enabled, intervalHours)
            emitMessage(
                if (enabled) "Auto-regeneration scheduled every ${intervalHours}h"
                else "Auto-regeneration disabled"
            )
        }
    }

    fun triggerAutoRegenNow() {
        WallpaperScheduleManager.triggerImmediateRun(getApplication())
        emitMessage("Queued background wallpaper regeneration")
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            val removed = repository.clearThumbnailCache()
            _thumbnails.value = emptyMap()
            emitMessage("Cleared $removed cached thumbnails")
        }
    }
}
