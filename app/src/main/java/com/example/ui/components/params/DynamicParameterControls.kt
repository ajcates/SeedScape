package com.example.ui.components.params

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.model.ParameterDefinition
import com.example.engine.model.ParameterType
import com.example.engine.model.ParameterValue
import com.example.engine.seed.SeedUtils
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun DynamicParameterControl(
    definition: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("param_control_${definition.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            when (definition.type) {
                ParameterType.SLIDER -> SliderParameterControl(definition, value, onValueChange)
                ParameterType.RANGE -> RangeParameterControl(definition, value, onValueChange)
                ParameterType.INTEGER, ParameterType.DECIMAL -> NumericInputControl(definition, value, onValueChange)
                ParameterType.BOOLEAN -> BooleanParameterControl(definition, value, onValueChange)
                ParameterType.COLOR -> ColorParameterControl(definition, value, onValueChange)
                ParameterType.PALETTE -> PaletteParameterControl(definition, value, onValueChange)
                ParameterType.GRADIENT -> GradientParameterControl(definition, value, onValueChange)
                ParameterType.SELECT -> SelectParameterControl(definition, value, onValueChange)
                ParameterType.SEGMENTED -> SegmentedParameterControl(definition, value, onValueChange)
                ParameterType.ANGLE -> AngleParameterControl(definition, value, onValueChange)
                ParameterType.POSITION -> PositionParameterControl(definition, value, onValueChange)
                ParameterType.VECTOR -> VectorParameterControl(definition, value, onValueChange)
                ParameterType.TEXT -> TextParameterControl(definition, value, onValueChange)
                ParameterType.SEED -> SeedParameterControl(definition, value, onValueChange)
            }
        }
    }
}

@Composable
internal fun ParameterHeader(
    label: String,
    description: String,
    readout: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!readout.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = readout,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    if (description.isNotBlank()) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

internal fun formatNumeric(value: Double, step: Double, unit: String = ""): String {
    val text = if (step >= 1.0 && value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else if (step >= 0.1) {
        String.format("%.1f", value)
    } else {
        String.format("%.2f", value)
    }
    return if (unit.isNotBlank()) "$text $unit" else text
}

@Composable
private fun SliderParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val current = (value as? ParameterValue.NumberVal)?.value ?: def.min
    val minF = def.min.toFloat()
    val maxF = def.max.toFloat().coerceAtLeast(minF + 0.001f)
    val stepsCount = remember(def.min, def.max, def.step) {
        if (def.step > 0.0) {
            val raw = ((def.max - def.min) / def.step).roundToInt() - 1
            if (raw in 1..40) raw else 0
        } else 0
    }

    ParameterHeader(def.label, def.description, formatNumeric(current, def.step, def.unit))
    Slider(
        value = current.toFloat().coerceIn(minF, maxF),
        onValueChange = { raw ->
            val snapped = if (def.step > 0.0) {
                (Math.round((raw - def.min) / def.step) * def.step + def.min).coerceIn(def.min, def.max)
            } else raw.toDouble()
            onValueChange(ParameterValue.NumberVal(snapped))
        },
        valueRange = minF..maxF,
        steps = stepsCount,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slider_${def.id}")
    )
}

@Composable
private fun RangeParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val current = (value as? ParameterValue.RangeVal) ?: ParameterValue.RangeVal(def.min, def.max)
    val minF = def.min.toFloat()
    val maxF = def.max.toFloat().coerceAtLeast(minF + 0.001f)
    val startF = current.start.toFloat().coerceIn(minF, maxF)
    val endF = current.end.toFloat().coerceIn(startF, maxF)

    val readout = "${formatNumeric(current.start, def.step)} – ${formatNumeric(current.end, def.step, def.unit)}"
    ParameterHeader(def.label, def.description, readout)
    RangeSlider(
        value = startF..endF,
        onValueChange = { range ->
            onValueChange(ParameterValue.RangeVal(range.start.toDouble(), range.endInclusive.toDouble()))
        },
        valueRange = minF..maxF,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("range_${def.id}")
    )
}

@Composable
private fun NumericInputControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val current = (value as? ParameterValue.NumberVal)?.value ?: def.min
    var text by remember(current) { mutableStateOf(formatNumeric(current, def.step)) }
    val isInt = def.type == ParameterType.INTEGER

    ParameterHeader(def.label, def.description, def.unit.ifBlank { null })
    Spacer(Modifier.height(8.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        FilledTonalIconButton(
            onClick = {
                val next = (current - def.step).coerceIn(def.min, def.max)
                onValueChange(ParameterValue.NumberVal(if (isInt) next.roundToInt().toDouble() else next))
            }
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease ${def.label}")
        }

        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                text = input
                input.toDoubleOrNull()?.let { parsed ->
                    val clamped = parsed.coerceIn(def.min, def.max)
                    onValueChange(ParameterValue.NumberVal(if (isInt) clamped.roundToInt().toDouble() else clamped))
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isInt) KeyboardType.Number else KeyboardType.Decimal
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("numeric_${def.id}")
        )

        FilledTonalIconButton(
            onClick = {
                val next = (current + def.step).coerceIn(def.min, def.max)
                onValueChange(ParameterValue.NumberVal(if (isInt) next.roundToInt().toDouble() else next))
            }
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase ${def.label}")
        }
    }
}

@Composable
private fun BooleanParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val checked = (value as? ParameterValue.BoolVal)?.value ?: false
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = def.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (def.description.isNotBlank()) {
                Text(
                    text = def.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onValueChange(ParameterValue.BoolVal(it)) },
            modifier = Modifier.testTag("switch_${def.id}")
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val selectedVal = (value as? ParameterValue.StringVal)?.value ?: def.options.firstOrNull()?.value.orEmpty()
    val selectedLabel = def.options.find { it.value == selectedVal }?.label ?: selectedVal
    var expanded by remember { mutableStateOf(false) }

    ParameterHeader(def.label, def.description)
    Spacer(Modifier.height(8.dp))
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag("select_${def.id}")
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            def.options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onValueChange(ParameterValue.StringVal(option.value))
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SegmentedParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val selectedVal = (value as? ParameterValue.StringVal)?.value ?: def.options.firstOrNull()?.value.orEmpty()
    ParameterHeader(def.label, def.description)
    Spacer(Modifier.height(8.dp))
    if (def.options.isEmpty()) return

    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("segmented_${def.id}")
    ) {
        def.options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option.value == selectedVal,
                onClick = { onValueChange(ParameterValue.StringVal(option.value)) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = def.options.size),
                label = {
                    Text(
                        text = option.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}

@Composable
private fun TextParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val current = (value as? ParameterValue.StringVal)?.value.orEmpty()
    ParameterHeader(def.label, def.description)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = current,
        onValueChange = { onValueChange(ParameterValue.StringVal(it.take(def.maxLength))) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("text_${def.id}")
    )
}

@Composable
private fun SeedParameterControl(
    def: ParameterDefinition,
    value: ParameterValue,
    onValueChange: (ParameterValue) -> Unit
) {
    val current = (value as? ParameterValue.StringVal)?.value.orEmpty()
    val clipboard = LocalClipboardManager.current

    ParameterHeader(def.label, def.description)
    Spacer(Modifier.height(8.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = current,
            onValueChange = { onValueChange(ParameterValue.StringVal(it.take(40))) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            modifier = Modifier
                .weight(1f)
                .testTag("seed_${def.id}")
        )
        FilledTonalIconButton(onClick = { clipboard.setText(AnnotatedString(current)) }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy seed")
        }
        FilledTonalIconButton(onClick = { onValueChange(ParameterValue.StringVal(SeedUtils.generateRandomSeed())) }) {
            Icon(Icons.Rounded.Casino, contentDescription = "Randomize seed")
        }
    }
}
