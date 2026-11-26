package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.schema.ParameterSchemaParser
import com.example.ui.components.params.DynamicParameterControl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.SeedscapeViewModel

private enum class SheetDetent { COLLAPSED, HALF, EXPANDED }

@Composable
fun StudioScreen(
    viewModel: SeedscapeViewModel,
    onBack: () -> Unit,
    onOpenInEditor: () -> Unit
) {
    val state by viewModel.studioState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteScriptIds.collectAsStateWithLifecycle()
    val savedPresets by viewModel.allPresets.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()

    val script = state.script
    val isFavorite = script != null && script.id in favorites
    val scriptSavedPresets = remember(savedPresets, script?.id) {
        savedPresets.filter { it.scriptId == script?.id }
    }

    var sheetDetent by remember { mutableStateOf(SheetDetent.HALF) }
    var selectedGroup by remember { mutableStateOf("All") }
    var showExportDialog by remember { mutableStateOf(false) }
    var showApplyDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    BackHandler {
        if (state.isFullScreen) {
            viewModel.toggleFullScreen()
        } else {
            onBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val totalHeight = maxHeight

        // 1. Full Edge-to-Edge Live Artwork Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(enabled = state.isFullScreen) { viewModel.toggleFullScreen() }
        ) {
            val bmp = state.previewBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = script?.name ?: "Generative wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerLowest,
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                )
                            )
                        )
                )
            }

            // Optional Simulated Android Home Screen Overlay
            AnimatedVisibility(
                visible = state.showHomeOverlay,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SimulatedHomeScreenOverlay()
            }

            // Subtle rendering status badge
            if (state.isRendering) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            "Rendering…",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }

            if (state.renderError != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Render error: ${state.renderError}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        // 2. Top Translucent Floating Chrome
        AnimatedVisibility(
            visible = !state.isFullScreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    testTag = "studio_back_button"
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = script?.name ?: "Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${script?.engine?.displayName.orEmpty()} · ${state.renderTimeMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
                StudioGlassIconButton(
                    icon = Icons.Rounded.Home,
                    contentDescription = "Toggle Android home screen overlay",
                    active = state.showHomeOverlay,
                    onClick = { viewModel.toggleHomeOverlay() },
                    testTag = "studio_home_overlay_button"
                )
                Spacer(Modifier.width(6.dp))
                StudioGlassIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Toggle favorite",
                    active = isFavorite,
                    onClick = { script?.let { viewModel.toggleFavorite(it.id) } },
                    testTag = "studio_favorite_button"
                )
                Spacer(Modifier.width(6.dp))
                StudioGlassIconButton(
                    icon = Icons.Rounded.Code,
                    contentDescription = "Inspect or duplicate in code editor",
                    onClick = {
                        script?.let {
                            viewModel.openScriptInEditor(it, asDuplicate = it.isBuiltIn)
                            onOpenInEditor()
                        }
                    },
                    testTag = "studio_edit_script_button"
                )
                Spacer(Modifier.width(6.dp))
                StudioGlassIconButton(
                    icon = Icons.Rounded.Fullscreen,
                    contentDescription = "Toggle full screen preview",
                    onClick = { viewModel.toggleFullScreen() },
                    testTag = "studio_fullscreen_button"
                )
            }
        }

        // Fullscreen exit pill
        AnimatedVisibility(
            visible = state.isFullScreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            StudioGlassIconButton(
                icon = Icons.Rounded.FullscreenExit,
                contentDescription = "Exit full screen",
                onClick = { viewModel.toggleFullScreen() },
                testTag = "studio_exit_fullscreen_button"
            )
        }

        // 3. Draggable 3-State Customization Bottom Sheet
        val targetSheetHeight = when (sheetDetent) {
            SheetDetent.COLLAPSED -> 124.dp
            SheetDetent.HALF -> totalHeight * 0.46f
            SheetDetent.EXPANDED -> totalHeight * 0.84f
        }
        val animatedSheetHeight by animateDpAsState(
            targetValue = targetSheetHeight,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 400f),
            label = "studio_sheet_height"
        )

        var dragAccumulator by remember { mutableFloatStateOf(0f) }

        AnimatedVisibility(
            visible = !state.isFullScreen && script != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 6.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animatedSheetHeight)
                    .navigationBarsPadding()
                    .testTag("studio_bottom_sheet")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Drag Handle + Detent Tap Cycler
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                sheetDetent = when (sheetDetent) {
                                    SheetDetent.COLLAPSED -> SheetDetent.HALF
                                    SheetDetent.HALF -> SheetDetent.EXPANDED
                                    SheetDetent.EXPANDED -> SheetDetent.COLLAPSED
                                }
                            }
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { dragAccumulator = 0f },
                                    onVerticalDrag = { _, dragAmount -> dragAccumulator += dragAmount },
                                    onDragEnd = {
                                        if (dragAccumulator < -45f) {
                                            sheetDetent = when (sheetDetent) {
                                                SheetDetent.COLLAPSED -> SheetDetent.HALF
                                                SheetDetent.HALF -> SheetDetent.EXPANDED
                                                SheetDetent.EXPANDED -> SheetDetent.EXPANDED
                                            }
                                        } else if (dragAccumulator > 45f) {
                                            sheetDetent = when (sheetDetent) {
                                                SheetDetent.EXPANDED -> SheetDetent.HALF
                                                SheetDetent.HALF -> SheetDetent.COLLAPSED
                                                SheetDetent.COLLAPSED -> SheetDetent.COLLAPSED
                                            }
                                        }
                                    }
                                )
                            }
                            .padding(vertical = 10.dp)
                            .testTag("studio_sheet_handle")
                    ) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.outline)
                        )
                    }

                    // Prominent Quick Action Row (always visible even when collapsed!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioActionPill(
                            icon = Icons.Rounded.Casino,
                            label = "Seed",
                            onClick = { viewModel.generateNewStudioSeed() },
                            testTag = "studio_new_seed_button"
                        )
                        StudioActionPill(
                            icon = Icons.Rounded.BookmarkAdd,
                            label = "Save",
                            onClick = { showSaveDialog = true },
                            testTag = "studio_save_button"
                        )
                        StudioActionPill(
                            icon = Icons.Rounded.RestartAlt,
                            label = "Reset",
                            onClick = { viewModel.resetStudioParams() },
                            testTag = "studio_reset_button"
                        )
                        StudioActionPill(
                            icon = Icons.Rounded.Download,
                            label = "Export",
                            onClick = { showExportDialog = true },
                            testTag = "studio_export_button"
                        )
                        StudioActionPill(
                            icon = Icons.Rounded.Wallpaper,
                            label = "Apply",
                            highlighted = true,
                            onClick = { showApplyDialog = true },
                            testTag = "studio_apply_button"
                        )
                    }

                    if (sheetDetent != SheetDetent.COLLAPSED && script != null) {
                        // Parameter Group Tabs
                        val groups = remember(script.parameters) {
                            listOf("All") + script.parameters.map { it.group }.distinct()
                        }
                        if (selectedGroup !in groups) selectedGroup = "All"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { grp ->
                                FilterChip(
                                    selected = selectedGroup == grp,
                                    onClick = { selectedGroup = grp },
                                    label = { Text(grp) }
                                )
                            }
                        }

                        // Scrollable Parameter Controls, Seed Bar, and Presets
                        val visibleParams = remember(script.parameters, state.params, selectedGroup) {
                            script.parameters.filter { def ->
                                (selectedGroup == "All" || def.group == selectedGroup) &&
                                    ParameterSchemaParser.isParameterVisible(def, state.params)
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            // Built-in & Saved Presets Strip
                            if (script.presets.isNotEmpty() || scriptSavedPresets.isNotEmpty()) {
                                item(key = "presets_strip") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            "Presets",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            script.presets.forEach { preset ->
                                                AssistChip(
                                                    onClick = { viewModel.applyBuiltInPreset(preset) },
                                                    label = { Text(preset.name) }
                                                )
                                            }
                                            scriptSavedPresets.forEach { saved ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { viewModel.applySavedPreset(saved) },
                                                    label = { Text("★ ${saved.name}") }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Deterministic Seed Card
                            item(key = "seed_card") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = state.seed,
                                            onValueChange = { viewModel.updateStudioSeed(it) },
                                            label = { Text("Deterministic Seed") },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("studio_seed_input")
                                        )
                                        IconButton(onClick = {
                                            clipboard.setText(AnnotatedString(state.seed))
                                            viewModel.emitMessage("Copied seed \"${state.seed}\"")
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy seed")
                                        }
                                        IconButton(onClick = { viewModel.generateNewStudioSeed() }) {
                                            Icon(Icons.Rounded.Casino, contentDescription = "Randomize seed")
                                        }
                                    }
                                }
                            }

                            // Dynamically Generated Native Compose Controls
                            items(visibleParams, key = { it.id }) { def ->
                                val currentVal = state.params[def.id] ?: def.defaultValue
                                DynamicParameterControl(
                                    definition = def,
                                    value = currentVal,
                                    onValueChange = { newVal ->
                                        viewModel.updateStudioParam(def.id, newVal)
                                    }
                                )
                            }

                            item { Spacer(Modifier.height(20.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog && script != null) {
        ExportWallpaperDialog(
            script = script,
            seed = state.seed,
            isExporting = state.isExporting,
            checkMemory = viewModel::checkExportMemory,
            onExport = { cfg, share -> viewModel.exportWallpaper(cfg, share) },
            onCancelExport = { viewModel.cancelExport() },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showApplyDialog && script != null) {
        ApplyWallpaperDialog(
            previewBitmap = state.previewBitmap,
            isApplying = state.isApplyingWallpaper,
            onApply = { target, crop ->
                viewModel.applyCurrentAsWallpaper(target, crop)
                showApplyDialog = false
            },
            onDismiss = { showApplyDialog = false }
        )
    }

    if (showSaveDialog && script != null) {
        SaveCreationDialog(
            defaultTitle = "${script.name} · ${state.seed}",
            collections = collections,
            onSaveWallpaper = { title, colId -> viewModel.saveCurrentToLibrary(title, colId) },
            onSavePreset = { name -> viewModel.saveCurrentAsPreset(name) },
            onDismiss = { showSaveDialog = false }
        )
    }
}

@Composable
private fun StudioGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun StudioActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}
