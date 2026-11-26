package com.example.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.prefs.AppThemeMode
import com.example.data.prefs.AutoRegenMode
import com.example.data.prefs.PreviewQuality
import com.example.export.WallpaperTarget
import com.example.ui.scripts.ApiReferenceDialog
import com.example.ui.viewmodel.SeedscapeViewModel
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SeedscapeViewModel) {
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val scripts by viewModel.allScripts.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    var showApiDocs by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Appearance, rendering engine, and scheduled rotation",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Appearance
            item(key = "appearance") {
                SettingsSectionCard(icon = Icons.Rounded.Palette, title = "Appearance") {
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AppThemeMode.entries.size),
                                label = { Text(mode.label, maxLines = 1) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Material You Dynamic Colors", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Match interface accents to your current system wallpaper",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.dynamicColor,
                                onCheckedChange = { viewModel.setDynamicColor(it) },
                                modifier = Modifier.testTag("settings_dynamic_color_switch")
                            )
                        }
                    }
                }
            }

            // 2. Rendering Performance
            item(key = "performance") {
                SettingsSectionCard(icon = Icons.Rounded.Speed, title = "Rendering Engine") {
                    Text("Interactive Preview Quality", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PreviewQuality.entries.forEachIndexed { idx, q ->
                            SegmentedButton(
                                selected = settings.previewQuality == q,
                                onClick = { viewModel.setPreviewQuality(q) },
                                shape = SegmentedButtonDefaults.itemShape(idx, PreviewQuality.entries.size),
                                label = { Text(q.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text(
                        "Exports always re-render from scratch at full requested resolution.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Parameter Debounce", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.debounceMs} ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.debounceMs.toFloat(),
                        onValueChange = { viewModel.setDebounceMs(it.roundToInt()) },
                        valueRange = 50f..600f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = { viewModel.clearThumbnailCache() },
                        modifier = Modifier.fillMaxWidth().testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Thumbnail Cache")
                    }
                }
            }

            // 3. Automatic Wallpaper Regeneration (WorkManager)
            item(key = "auto_regen") {
                var customHoursText by remember(settings.autoRegenIntervalHours) {
                    mutableStateOf(settings.autoRegenIntervalHours.toString())
                }

                SettingsSectionCard(icon = Icons.Rounded.AutoMode, title = "Automatic Wallpaper Rotation") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scheduled Regeneration", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Powered by Android WorkManager with battery-friendly execution",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoRegenEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateAutoRegenSchedule(
                                    enabled = enabled,
                                    mode = settings.autoRegenMode,
                                    intervalHours = settings.autoRegenIntervalHours,
                                    targetScriptId = settings.autoRegenTargetScriptId,
                                    targetCollectionId = settings.autoRegenTargetCollectionId,
                                    targetScreen = settings.autoRegenTargetScreen
                                )
                            },
                            modifier = Modifier.testTag("settings_auto_regen_switch")
                        )
                    }

                    Text("Rotation Mode", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutoRegenMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.autoRegenMode == mode,
                                onClick = {
                                    viewModel.updateAutoRegenSchedule(
                                        enabled = settings.autoRegenEnabled,
                                        mode = mode,
                                        intervalHours = settings.autoRegenIntervalHours,
                                        targetScriptId = settings.autoRegenTargetScriptId,
                                        targetCollectionId = settings.autoRegenTargetCollectionId,
                                        targetScreen = settings.autoRegenTargetScreen
                                    )
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    if (settings.autoRegenMode == AutoRegenMode.NEW_SEED_STYLE && scripts.isNotEmpty()) {
                        Text("Source Style", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            scripts.forEach { sc ->
                                FilterChip(
                                    selected = settings.autoRegenTargetScriptId == sc.id,
                                    onClick = {
                                        viewModel.updateAutoRegenSchedule(
                                            enabled = settings.autoRegenEnabled,
                                            mode = settings.autoRegenMode,
                                            intervalHours = settings.autoRegenIntervalHours,
                                            targetScriptId = sc.id,
                                            targetCollectionId = settings.autoRegenTargetCollectionId,
                                            targetScreen = settings.autoRegenTargetScreen
                                        )
                                    },
                                    label = { Text(sc.name) }
                                )
                            }
                        }
                    }

                    if (settings.autoRegenMode == AutoRegenMode.RANDOM_COLLECTION && collections.isNotEmpty()) {
                        Text("Source Collection", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            collections.forEach { col ->
                                FilterChip(
                                    selected = settings.autoRegenTargetCollectionId == col.id,
                                    onClick = {
                                        viewModel.updateAutoRegenSchedule(
                                            enabled = settings.autoRegenEnabled,
                                            mode = settings.autoRegenMode,
                                            intervalHours = settings.autoRegenIntervalHours,
                                            targetScriptId = settings.autoRegenTargetScriptId,
                                            targetCollectionId = col.id,
                                            targetScreen = settings.autoRegenTargetScreen
                                        )
                                    },
                                    label = { Text(col.name) }
                                )
                            }
                        }
                    }

                    Text("Interval", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1 to "1h", 6 to "6h", 12 to "12h", 24 to "Daily").forEach { (hrs, label) ->
                            FilterChip(
                                selected = settings.autoRegenIntervalHours == hrs,
                                onClick = {
                                    customHoursText = hrs.toString()
                                    viewModel.updateAutoRegenSchedule(
                                        enabled = settings.autoRegenEnabled,
                                        mode = settings.autoRegenMode,
                                        intervalHours = hrs,
                                        targetScriptId = settings.autoRegenTargetScriptId,
                                        targetCollectionId = settings.autoRegenTargetCollectionId,
                                        targetScreen = settings.autoRegenTargetScreen
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customHoursText,
                        onValueChange = { raw ->
                            customHoursText = raw
                            raw.toIntOrNull()?.let { hrs ->
                                if (hrs in 1..168) {
                                    viewModel.updateAutoRegenSchedule(
                                        enabled = settings.autoRegenEnabled,
                                        mode = settings.autoRegenMode,
                                        intervalHours = hrs,
                                        targetScriptId = settings.autoRegenTargetScriptId,
                                        targetCollectionId = settings.autoRegenTargetCollectionId,
                                        targetScreen = settings.autoRegenTargetScreen
                                    )
                                }
                            }
                        },
                        label = { Text("Custom Interval (hours, 1–168)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Apply Target", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WallpaperTarget.entries.forEachIndexed { idx, t ->
                            SegmentedButton(
                                selected = settings.autoRegenTargetScreen == t.name,
                                onClick = {
                                    viewModel.updateAutoRegenSchedule(
                                        enabled = settings.autoRegenEnabled,
                                        mode = settings.autoRegenMode,
                                        intervalHours = settings.autoRegenIntervalHours,
                                        targetScriptId = settings.autoRegenTargetScriptId,
                                        targetCollectionId = settings.autoRegenTargetCollectionId,
                                        targetScreen = t.name
                                    )
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, WallpaperTarget.entries.size),
                                label = { Text(t.label, maxLines = 1) }
                            )
                        }
                    }

                    if (settings.lastAutoRegenTimestamp > 0L) {
                        val formatted = remember(settings.lastAutoRegenTimestamp) {
                            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                .format(Date(settings.lastAutoRegenTimestamp))
                        }
                        Text(
                            "Last auto-update: $formatted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Button(
                        onClick = { viewModel.triggerAutoRegenNow() },
                        modifier = Modifier.fillMaxWidth().testTag("settings_run_regen_now_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Regeneration Now")
                    }
                }
            }

            // 4. Documentation & About
            item(key = "docs") {
                SettingsSectionCard(icon = Icons.Rounded.MenuBook, title = "Plugin Engine & API Docs") {
                    Text(
                        "Seedscape executes JavaScript Canvas 2D and locally bundled p5.js scripts completely offline inside an isolated WebView sandbox with network blocking. AI script generation is powered by Gemini via Firebase AI Logic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showApiDocs = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View Script Plugin API Reference")
                    }
                }
            }
        }
    }

    if (showApiDocs) {
        ApiReferenceDialog(onDismiss = { showApiDocs = false })
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}
