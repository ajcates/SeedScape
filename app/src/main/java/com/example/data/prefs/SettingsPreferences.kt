package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "seedscape_settings")

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark Studio"),
    LIGHT("Light Gallery")
}

enum class PreviewQuality(val label: String, val shortEdgePx: Int) {
    FAST("Fast (420px)", 420),
    BALANCED("Balanced (600px)", 600),
    CRISP("Crisp (840px)", 840)
}

enum class AutoRegenMode(val label: String, val description: String) {
    NEW_SEED_STYLE("New Seed from Style/Preset", "Generates a fresh variation each interval"),
    ROTATE_SAVED("Rotate Saved Wallpapers", "Cycles through your saved library creations"),
    RANDOM_COLLECTION("Random from Collection", "Picks a random wallpaper from a chosen collection")
}

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val previewQuality: PreviewQuality = PreviewQuality.BALANCED,
    val debounceMs: Int = 200,
    val autoRegenEnabled: Boolean = false,
    val autoRegenMode: AutoRegenMode = AutoRegenMode.NEW_SEED_STYLE,
    val autoRegenIntervalHours: Int = 12,
    val autoRegenTargetScriptId: String = "minimalist-geometry",
    val autoRegenTargetCollectionId: Long = -1L,
    val autoRegenTargetScreen: String = "HOME",
    val lastAutoRegenTimestamp: Long = 0L
)

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val PREVIEW_QUALITY = stringPreferencesKey("preview_quality")
        val DEBOUNCE_MS = intPreferencesKey("debounce_ms")
        val AUTO_REGEN_ENABLED = booleanPreferencesKey("auto_regen_enabled")
        val AUTO_REGEN_MODE = stringPreferencesKey("auto_regen_mode")
        val AUTO_REGEN_HOURS = intPreferencesKey("auto_regen_hours")
        val AUTO_REGEN_SCRIPT_ID = stringPreferencesKey("auto_regen_script_id")
        val AUTO_REGEN_COLLECTION_ID = longPreferencesKey("auto_regen_collection_id")
        val AUTO_REGEN_SCREEN = stringPreferencesKey("auto_regen_screen")
        val LAST_AUTO_REGEN_TS = longPreferencesKey("last_auto_regen_ts")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = runCatching {
                AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK.name)
            }.getOrDefault(AppThemeMode.DARK),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            previewQuality = runCatching {
                PreviewQuality.valueOf(prefs[Keys.PREVIEW_QUALITY] ?: PreviewQuality.BALANCED.name)
            }.getOrDefault(PreviewQuality.BALANCED),
            debounceMs = prefs[Keys.DEBOUNCE_MS] ?: 200,
            autoRegenEnabled = prefs[Keys.AUTO_REGEN_ENABLED] ?: false,
            autoRegenMode = runCatching {
                AutoRegenMode.valueOf(prefs[Keys.AUTO_REGEN_MODE] ?: AutoRegenMode.NEW_SEED_STYLE.name)
            }.getOrDefault(AutoRegenMode.NEW_SEED_STYLE),
            autoRegenIntervalHours = prefs[Keys.AUTO_REGEN_HOURS] ?: 12,
            autoRegenTargetScriptId = prefs[Keys.AUTO_REGEN_SCRIPT_ID] ?: "minimalist-geometry",
            autoRegenTargetCollectionId = prefs[Keys.AUTO_REGEN_COLLECTION_ID] ?: -1L,
            autoRegenTargetScreen = prefs[Keys.AUTO_REGEN_SCREEN] ?: "HOME",
            lastAutoRegenTimestamp = prefs[Keys.LAST_AUTO_REGEN_TS] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setPreviewQuality(quality: PreviewQuality) {
        context.dataStore.edit { it[Keys.PREVIEW_QUALITY] = quality.name }
    }

    suspend fun setDebounceMs(ms: Int) {
        context.dataStore.edit { it[Keys.DEBOUNCE_MS] = ms.coerceIn(50, 800) }
    }

    suspend fun updateAutoRegen(
        enabled: Boolean,
        mode: AutoRegenMode,
        intervalHours: Int,
        targetScriptId: String,
        targetCollectionId: Long,
        targetScreen: String
    ) {
        context.dataStore.edit {
            it[Keys.AUTO_REGEN_ENABLED] = enabled
            it[Keys.AUTO_REGEN_MODE] = mode.name
            it[Keys.AUTO_REGEN_HOURS] = intervalHours.coerceIn(1, 168)
            it[Keys.AUTO_REGEN_SCRIPT_ID] = targetScriptId
            it[Keys.AUTO_REGEN_COLLECTION_ID] = targetCollectionId
            it[Keys.AUTO_REGEN_SCREEN] = targetScreen
        }
    }

    suspend fun markAutoRegenRun(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_AUTO_REGEN_TS] = timestampMs }
    }
}
