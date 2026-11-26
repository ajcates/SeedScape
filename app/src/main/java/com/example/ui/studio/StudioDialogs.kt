package com.example.ui.studio

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.CollectionEntity
import com.example.engine.model.WallpaperScript
import com.example.export.AspectRatioOption
import com.example.export.ExportConfig
import com.example.export.ExportConfigCalculator
import com.example.export.ExportImageFormat
import com.example.export.MemoryCheckResult
import com.example.export.NormalizedCrop
import com.example.export.ResolutionPreset
import com.example.export.WallpaperTarget
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportWallpaperDialog(
    script: WallpaperScript,
    seed: String,
    isExporting: Boolean,
    checkMemory: (Int, Int) -> MemoryCheckResult,
    onExport: (ExportConfig, Boolean) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dm = remember { context.resources.displayMetrics }
    val devW = dm.widthPixels.coerceIn(720, 2160)
    val devH = dm.heightPixels.coerceIn(1280, 3840)

    var config by remember(script.id, seed) {
        val (w, h) = ExportConfigCalculator.dimensionsForPreset(
            ResolutionPreset.QHD, AspectRatioOption.PORTRAIT, devW, devH
        )
        mutableStateOf(
            ExportConfig(
                preset = ResolutionPreset.QHD,
                aspectRatio = AspectRatioOption.PORTRAIT,
                width = w,
                height = h,
                filename = ExportConfigCalculator.sanitizeFilename("${script.id}_$seed")
            )
        )
    }

    val memCheck = remember(config.width, config.height) {
        checkMemory(config.width, config.height)
    }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        title = { Text("Export High-Res Artwork") },
        text = {
            if (isExporting) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Rendering ${config.width} × ${config.height} (${config.format.label})…",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Re-rendering procedurally from seed \"$seed\" at full resolution.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onCancelExport, modifier = Modifier.testTag("cancel_export_button")) {
                        Text("Cancel Render")
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Resolution Preset", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResolutionPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = config.preset == preset,
                                onClick = {
                                    if (preset == ResolutionPreset.CUSTOM) {
                                        config = config.copy(preset = preset)
                                    } else {
                                        val (w, h) = ExportConfigCalculator.dimensionsForPreset(
                                            preset, config.aspectRatio, devW, devH
                                        )
                                        config = config.copy(preset = preset, width = w, height = h)
                                    }
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioOption.entries.forEach { ratio ->
                            FilterChip(
                                selected = config.aspectRatio == ratio,
                                onClick = {
                                    val (w, h) = ExportConfigCalculator.dimensionsForPreset(
                                        if (config.preset == ResolutionPreset.CUSTOM) ResolutionPreset.QHD else config.preset,
                                        ratio, devW, devH
                                    )
                                    config = config.copy(aspectRatio = ratio, width = w, height = h)
                                },
                                label = { Text(ratio.label) }
                            )
                        }
                    }

                    // Dimensions + Aspect Lock
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = config.width.toString(),
                            onValueChange = { raw ->
                                raw.toIntOrNull()?.let { w ->
                                    val clampedW = w.coerceIn(128, 8192)
                                    val nextH = if (config.lockAspectRatio) {
                                        ExportConfigCalculator.adjustHeightForWidth(clampedW, config.width, config.height)
                                    } else config.height
                                    config = config.copy(preset = ResolutionPreset.CUSTOM, width = clampedW, height = nextH)
                                }
                            },
                            label = { Text("Width") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { config = config.copy(lockAspectRatio = !config.lockAspectRatio) }) {
                            Icon(
                                if (config.lockAspectRatio) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Toggle aspect ratio lock"
                            )
                        }
                        OutlinedTextField(
                            value = config.height.toString(),
                            onValueChange = { raw ->
                                raw.toIntOrNull()?.let { h ->
                                    val clampedH = h.coerceIn(128, 8192)
                                    val nextW = if (config.lockAspectRatio) {
                                        ExportConfigCalculator.adjustWidthForHeight(clampedH, config.width, config.height)
                                    } else config.width
                                    config = config.copy(preset = ResolutionPreset.CUSTOM, width = nextW, height = clampedH)
                                }
                            },
                            label = { Text("Height") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!memCheck.isSafe) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        "Memory Guardrail",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    memCheck.warningMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                TextButton(onClick = {
                                    config = config.copy(
                                        preset = ResolutionPreset.CUSTOM,
                                        width = memCheck.fallbackWidth,
                                        height = memCheck.fallbackHeight
                                    )
                                }) {
                                    Text("Use Safe ${memCheck.fallbackWidth}×${memCheck.fallbackHeight}")
                                }
                            }
                        }
                    }

                    Text("Format", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ExportImageFormat.entries.forEachIndexed { idx, fmt ->
                            SegmentedButton(
                                selected = config.format == fmt,
                                onClick = { config = config.copy(format = fmt) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ExportImageFormat.entries.size),
                                label = { Text(fmt.name) }
                            )
                        }
                    }

                    if (config.format.supportsQuality) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Quality ${config.quality}%", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.width(12.dp))
                            Slider(
                                value = config.quality.toFloat(),
                                onValueChange = { config = config.copy(quality = it.roundToInt()) },
                                valueRange = 50f..100f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (script.supportsTransparency && config.format.supportsTransparency) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Transparent Background", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = config.transparentBackground,
                                onCheckedChange = { config = config.copy(transparentBackground = it) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = config.filename,
                        onValueChange = { config = config.copy(filename = it) },
                        label = { Text("Filename") },
                        suffix = { Text(".${config.format.extension}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = {
            if (!isExporting) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                    TextButton(
                        onClick = { onExport(config, true) },
                        modifier = Modifier.testTag("export_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            if (!isExporting) {
                Button(
                    onClick = { onExport(config, false) },
                    modifier = Modifier.testTag("export_save_button")
                ) {
                    Text("Save to Gallery")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplyWallpaperDialog(
    previewBitmap: Bitmap?,
    isApplying: Boolean,
    onApply: (WallpaperTarget, NormalizedCrop) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTarget by remember { mutableStateOf(WallpaperTarget.HOME) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var previewIcons by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        title = { Text("Set Device Wallpaper") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Pinch or drag to crop framing before applying at native resolution.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                zoom = (zoom * gestureZoom).coerceIn(1f, 2.5f)
                                val maxOffset = (zoom - 1f) * 180f
                                panX = (panX + pan.x).coerceIn(-maxOffset, maxOffset)
                                panY = (panY + pan.y).coerceIn(-maxOffset, maxOffset)
                            }
                        }
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Wallpaper crop preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = panX
                                    translationY = panY
                                }
                        )
                    }
                    if (previewIcons) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "09:41",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color.Black.copy(alpha = 0.35f))
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Preview Clock & Dock", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = previewIcons, onCheckedChange = { previewIcons = it })
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    WallpaperTarget.entries.forEachIndexed { idx, target ->
                        SegmentedButton(
                            selected = selectedTarget == target,
                            onClick = { selectedTarget = target },
                            shape = SegmentedButtonDefaults.itemShape(idx, WallpaperTarget.entries.size),
                            label = { Text(target.label, maxLines = 1) }
                        )
                    }
                }

                if (isApplying) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Rendering native wallpaper…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isApplying) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                enabled = !isApplying,
                onClick = {
                    val halfSpan = 0.5f / zoom
                    val cx = (0.5f - (panX / 600f)).coerceIn(halfSpan, 1f - halfSpan)
                    val cy = (0.5f - (panY / 900f)).coerceIn(halfSpan, 1f - halfSpan)
                    onApply(
                        selectedTarget,
                        NormalizedCrop(
                            left = (cx - halfSpan).coerceIn(0f, 1f),
                            top = (cy - halfSpan).coerceIn(0f, 1f),
                            right = (cx + halfSpan).coerceIn(0f, 1f),
                            bottom = (cy + halfSpan).coerceIn(0f, 1f)
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_apply_wallpaper_button")
            ) {
                Text("Apply")
            }
        }
    )
}

@Composable
fun SaveCreationDialog(
    defaultTitle: String,
    collections: List<CollectionEntity>,
    onSaveWallpaper: (String, Long?) -> Unit,
    onSavePreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(defaultTitle) }
    var selectedCollectionId by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Creation or Preset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (collections.isNotEmpty()) {
                    Text("Optional Collection", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCollectionId == null,
                            onClick = { selectedCollectionId = null },
                            label = { Text("None") }
                        )
                        collections.forEach { col ->
                            FilterChip(
                                selected = selectedCollectionId == col.id,
                                onClick = { selectedCollectionId = col.id },
                                label = { Text(col.name) }
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSavePreset(title); onDismiss() },
                    modifier = Modifier.testTag("dialog_save_preset_button")
                ) {
                    Text("Save Preset")
                }
                Button(
                    onClick = { onSaveWallpaper(title, selectedCollectionId); onDismiss() },
                    modifier = Modifier.testTag("dialog_save_wallpaper_button")
                ) {
                    Text("Save Wallpaper")
                }
            }
        }
    )
}
