package com.example.ui.components.params

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.model.GradientStop
import com.example.engine.model.ParameterDefinition
import com.example.engine.model.ParameterValue
import com.example.engine.schema.ParameterSchemaParser
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CuratedSwatches = listOf(
    "#0A0C12", "#1E293B", "#F4F1EA", "#FFFFFF",
    "#FF5E5B", "#FF2A85", "#F72585", "#FB7185",
    "#FFBE0B", "#F25C05", "#FFD166", "#E07A5F",
    "#00CECB", "#00F5D4", "#38BDF8", "#0EA5E9",
    "#6366F1", "#818CF8", "#9B5DE5", "#3A0CA3",
    "#2EC4B6", "#6BCB77", "#81B29A", "#1D3557"
)

private val CuratedPalettes = listOf(
    "Neon" to listOf("#00F5D4", "#00BBF9", "#9B5DE5", "#F15BB5", "#FEE440"),
    "Bauhaus" to listOf("#FF5E5B", "#FFBE0B", "#00CECB", "#F7F4EA", "#2D3142"),
    "Ember" to listOf("#12090C", "#7A1629", "#F25C05", "#FFD166", "#FFF3B0"),
    "Nordic" to listOf("#0F172A", "#334155", "#38BDF8", "#94A3B8", "#F8FAFC"),
    "Botanical" to listOf("#0B2027", "#40798C", "#70A9A1", "#CFD7C7", "#F6F1D1")
)

fun parseComposeColor(hex: String, fallback: Color = Color(0xFF6366F1)): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(fallback)

@Composable
fun ColorParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val hex = (value as? ParameterValue.ColorVal)?.hex ?: "#6366F1"
    var showPicker by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
            .testTag("color_${def.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(def.label, style = MaterialTheme.typography.titleSmall)
            Text(
                hex,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(parseComposeColor(hex))
                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
    }

    if (showPicker) {
        ColorPickerDialog(
            title = def.label,
            initialHex = hex,
            onDismiss = { showPicker = false },
            onSelect = { chosen ->
                onValueChange(ParameterValue.ColorVal(chosen))
                showPicker = false
            }
        )
    }
}

@Composable
fun PaletteParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val colors = (value as? ParameterValue.PaletteVal)?.colors ?: listOf("#6366F1", "#EC4899", "#06B6D4")
    var editingIndex by remember { mutableIntStateOf(-1) }

    ParameterHeader(def.label, def.description, "${colors.size} colors")
    Spacer(Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEachIndexed { idx, hex ->
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(parseComposeColor(hex))
                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { editingIndex = idx }
                    .testTag("palette_${def.id}_swatch_$idx")
            )
        }
        if (colors.size < 8) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable {
                        val updated = colors + CuratedSwatches[(colors.size * 3) % CuratedSwatches.size]
                        onValueChange(ParameterValue.PaletteVal(updated))
                    }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add color to palette", modifier = Modifier.size(20.dp))
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CuratedPalettes.forEach { (presetName, presetColors) ->
            AssistChip(
                onClick = { onValueChange(ParameterValue.PaletteVal(presetColors)) },
                label = { Text(presetName, style = MaterialTheme.typography.labelMedium) }
            )
        }
    }

    if (editingIndex in colors.indices) {
        ColorPickerDialog(
            title = "${def.label} #${editingIndex + 1}",
            initialHex = colors[editingIndex],
            canDelete = colors.size > 2,
            onDelete = {
                val updated = colors.toMutableList().apply { removeAt(editingIndex) }
                onValueChange(ParameterValue.PaletteVal(updated))
                editingIndex = -1
            },
            onDismiss = { editingIndex = -1 },
            onSelect = { chosen ->
                val updated = colors.toMutableList().apply { set(editingIndex, chosen) }
                onValueChange(ParameterValue.PaletteVal(updated))
                editingIndex = -1
            }
        )
    }
}

@Composable
fun GradientParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val stops = (value as? ParameterValue.GradientVal)?.stops
        ?: listOf(GradientStop(0f, "#0F172A"), GradientStop(1f, "#38BDF8"))
    var selectedIdx by remember { mutableIntStateOf(0) }
    var showColorDialog by remember { mutableStateOf(false) }

    val safeIdx = selectedIdx.coerceIn(0, (stops.size - 1).coerceAtLeast(0))
    val activeStop = stops.getOrNull(safeIdx)

    ParameterHeader(def.label, def.description, "${stops.size} stops")
    Spacer(Modifier.height(10.dp))

    // Live gradient bar preview
    val brushStops = remember(stops) {
        stops.sortedBy { it.pos }.map { it.pos to parseComposeColor(it.colorHex) }.toTypedArray()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.horizontalGradient(*brushStops))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .testTag("gradient_bar_${def.id}")
    )

    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        stops.forEachIndexed { idx, stop ->
            val selected = idx == safeIdx
            Box(
                modifier = Modifier
                    .size(if (selected) 36.dp else 30.dp)
                    .clip(CircleShape)
                    .background(parseComposeColor(stop.colorHex))
                    .border(
                        width = if (selected) 3.dp else 1.5.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable {
                        if (selected) showColorDialog = true else selectedIdx = idx
                    }
            )
        }
        Spacer(Modifier.weight(1f))
        if (stops.size < 6) {
            IconButton(onClick = {
                val midPos = 0.5f
                val updated = (stops + GradientStop(midPos, "#38BDF8")).sortedBy { it.pos }
                onValueChange(ParameterValue.GradientVal(updated))
                selectedIdx = updated.indexOfFirst { it.pos == midPos }.coerceAtLeast(0)
            }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add gradient stop")
            }
        }
        if (stops.size > 2) {
            IconButton(onClick = {
                val updated = stops.toMutableList().apply { removeAt(safeIdx) }
                onValueChange(ParameterValue.GradientVal(updated))
                selectedIdx = 0
            }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove gradient stop")
            }
        }
    }

    if (activeStop != null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Stop ${(activeStop.pos * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(68.dp)
            )
            Slider(
                value = activeStop.pos,
                onValueChange = { newPos ->
                    val updated = stops.toMutableList().apply {
                        set(safeIdx, activeStop.copy(pos = newPos.coerceIn(0f, 1f)))
                    }.sortedBy { it.pos }
                    onValueChange(ParameterValue.GradientVal(updated))
                },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { showColorDialog = true }) {
                Text("Color")
            }
        }
    }

    if (showColorDialog && activeStop != null) {
        ColorPickerDialog(
            title = "Gradient Stop Color",
            initialHex = activeStop.colorHex,
            onDismiss = { showColorDialog = false },
            onSelect = { hex ->
                val updated = stops.toMutableList().apply { set(safeIdx, activeStop.copy(colorHex = hex)) }
                onValueChange(ParameterValue.GradientVal(updated))
                showColorDialog = false
            }
        )
    }
}

@Composable
fun AngleParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val deg = ((value as? ParameterValue.NumberVal)?.value ?: 0.0).toFloat()
    val primary = MaterialTheme.colorScheme.primary
    val surfaceTrack = MaterialTheme.colorScheme.surfaceContainerHighest
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    ParameterHeader(def.label, def.description, "${deg.roundToInt()}°")
    Spacer(Modifier.height(10.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val angle = computeAngleDeg(offset, size.width / 2f, size.height / 2f)
                        onValueChange(ParameterValue.NumberVal(angle.toDouble()))
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val angle = computeAngleDeg(change.position, size.width / 2f, size.height / 2f)
                        onValueChange(ParameterValue.NumberVal(angle.toDouble()))
                    }
                }
                .testTag("angle_dial_${def.id}")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 6.dp.toPx()
                drawCircle(color = surfaceTrack, radius = radius, center = center, style = Stroke(width = 4.dp.toPx()))
                val rad = (deg - 90f) * (PI / 180.0)
                val knob = Offset(
                    x = center.x + (cos(rad) * radius).toFloat(),
                    y = center.y + (sin(rad) * radius).toFloat()
                )
                drawLine(color = primary, start = center, end = knob, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color = primary, radius = 7.dp.toPx(), center = knob)
                drawCircle(color = onPrimary, radius = 2.5.dp.toPx(), center = knob)
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Slider(
                value = deg.coerceIn(0f, 360f),
                onValueChange = { onValueChange(ParameterValue.NumberVal(it.roundToInt().toDouble())) },
                valueRange = 0f..360f,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                listOf(0, 45, 90, 180, 270).forEach { snap ->
                    AssistChip(
                        onClick = { onValueChange(ParameterValue.NumberVal(snap.toDouble())) },
                        label = { Text("${snap}°", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}

private fun computeAngleDeg(pt: Offset, cx: Float, cy: Float): Float {
    val rad = atan2(pt.y - cy, pt.x - cx)
    val deg = (rad * 180.0 / PI).toFloat() + 90f
    return ((deg % 360f) + 360f) % 360f
}

@Composable
fun PositionParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val pos = (value as? ParameterValue.PositionVal) ?: ParameterValue.PositionVal(0.0, 0.0)
    val min = def.min
    val max = def.max.coerceAtLeast(min + 0.01)
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline

    ParameterHeader(
        def.label,
        def.description,
        "X ${String.format("%.2f", pos.x)} · Y ${String.format("%.2f", pos.y)}"
    )
    Spacer(Modifier.height(10.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(124.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(1.dp, outline, RoundedCornerShape(14.dp))
                .pointerInput(min, max) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width).coerceIn(0f, 1f)
                        val ny = (offset.y / size.height).coerceIn(0f, 1f)
                        onValueChange(ParameterValue.PositionVal(min + nx * (max - min), min + ny * (max - min)))
                    }
                }
                .pointerInput(min, max) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                        val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                        onValueChange(ParameterValue.PositionVal(min + nx * (max - min), min + ny * (max - min)))
                    }
                }
                .testTag("position_pad_${def.id}")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Crosshair grid
                drawLine(outline.copy(alpha = 0.45f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height))
                drawLine(outline.copy(alpha = 0.45f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f))

                val px = (((pos.x - min) / (max - min)).toFloat().coerceIn(0f, 1f)) * size.width
                val py = (((pos.y - min) / (max - min)).toFloat().coerceIn(0f, 1f)) * size.height
                drawCircle(primary.copy(alpha = 0.25f), radius = 16.dp.toPx(), center = Offset(px, py))
                drawCircle(primary, radius = 6.dp.toPx(), center = Offset(px, py))
            }
        }

        IconButton(onClick = { onValueChange(ParameterValue.PositionVal((min + max) / 2.0, (min + max) / 2.0)) }) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = "Center position")
        }
    }
}

@Composable
fun VectorParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val vec = (value as? ParameterValue.VectorVal) ?: ParameterValue.VectorVal(0.0, 0.0, null)
    ParameterHeader(def.label, def.description)
    Spacer(Modifier.height(8.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        VectorField("X", vec.x, Modifier.weight(1f)) { nx ->
            onValueChange(vec.copy(x = nx.coerceIn(def.min, def.max)))
        }
        VectorField("Y", vec.y, Modifier.weight(1f)) { ny ->
            onValueChange(vec.copy(y = ny.coerceIn(def.min, def.max)))
        }
        if (vec.z != null) {
            VectorField("Z", vec.z, Modifier.weight(1f)) { nz ->
                onValueChange(vec.copy(z = nz.coerceIn(def.min, def.max)))
            }
        }
    }
}

@Composable
private fun VectorField(
    axis: String,
    value: Double,
    modifier: Modifier,
    onChange: (Double) -> Unit
) {
    var text by remember(value) { mutableStateOf(String.format("%.2f", value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            raw.toDoubleOrNull()?.let(onChange)
        },
        label = { Text(axis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    title: String,
    initialHex: String,
    canDelete: Boolean = false,
    onDelete: () -> Unit = {},
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val initialColor = remember(initialHex) {
        runCatching { AndroidColor.parseColor(initialHex) }.getOrDefault(AndroidColor.rgb(99, 102, 241))
    }
    var r by remember { mutableFloatStateOf(AndroidColor.red(initialColor).toFloat()) }
    var g by remember { mutableFloatStateOf(AndroidColor.green(initialColor).toFloat()) }
    var b by remember { mutableFloatStateOf(AndroidColor.blue(initialColor).toFloat()) }
    var hexInput by remember { mutableStateOf(initialHex.uppercase()) }

    fun syncHex() {
        hexInput = String.format("#%02X%02X%02X", r.roundToInt(), g.roundToInt(), b.roundToInt())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(r.roundToInt(), g.roundToInt(), b.roundToInt()))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                )

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.uppercase().take(7)
                        if (hexInput.length == 7 && hexInput.startsWith("#")) {
                            runCatching { AndroidColor.parseColor(hexInput) }.onSuccess { parsed ->
                                r = AndroidColor.red(parsed).toFloat()
                                g = AndroidColor.green(parsed).toFloat()
                                b = AndroidColor.blue(parsed).toFloat()
                            }
                        }
                    },
                    label = { Text("Hex Color") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth()
                )

                RgbSliderRow("R", r, Color(0xFFEF4444)) { r = it; syncHex() }
                RgbSliderRow("G", g, Color(0xFF22C55E)) { g = it; syncHex() }
                RgbSliderRow("B", b, Color(0xFF3B82F6)) { b = it; syncHex() }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CuratedSwatches.forEach { sw ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseComposeColor(sw))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    val c = AndroidColor.parseColor(sw)
                                    r = AndroidColor.red(c).toFloat()
                                    g = AndroidColor.green(c).toFloat()
                                    b = AndroidColor.blue(c).toFloat()
                                    hexInput = sw
                                }
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (canDelete) {
                    TextButton(onClick = onDelete) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val valid = ParameterSchemaParser.normalizeHex(hexInput, initialHex)
                onSelect(valid)
            }) {
                Text("Apply")
            }
        }
    )
}

@Composable
private fun RgbSliderRow(label: String, value: Float, tint: Color, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, modifier = Modifier.width(20.dp))
        Slider(value = value, onValueChange = onChange, valueRange = 0f..255f, modifier = Modifier.weight(1f))
        Text(
            value.roundToInt().toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            modifier = Modifier.width(30.dp)
        )
    }
}
