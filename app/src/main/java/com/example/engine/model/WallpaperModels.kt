package com.example.engine.model

import android.graphics.Bitmap

enum class RenderEngine(val id: String, val displayName: String) {
    CANVAS_2D("canvas2d", "Canvas 2D"),
    P5("p5", "p5.js");

    companion object {
        fun fromId(raw: String?): RenderEngine =
            when (raw?.trim()?.lowercase()) {
                "p5", "p5js", "p5.js" -> P5
                else -> CANVAS_2D
            }
    }
}

enum class ParameterType(val id: String) {
    SLIDER("slider"),
    RANGE("range"),
    INTEGER("integer"),
    DECIMAL("decimal"),
    BOOLEAN("boolean"),
    COLOR("color"),
    PALETTE("palette"),
    GRADIENT("gradient"),
    SELECT("select"),
    SEGMENTED("segmented"),
    ANGLE("angle"),
    POSITION("position"),
    VECTOR("vector"),
    TEXT("text"),
    SEED("seed");

    companion object {
        fun fromId(raw: String?): ParameterType =
            when (raw?.trim()?.lowercase()) {
                "slider", "number" -> SLIDER
                "range", "rangeslider" -> RANGE
                "int", "integer" -> INTEGER
                "decimal", "float", "double" -> DECIMAL
                "bool", "boolean", "switch", "toggle" -> BOOLEAN
                "color", "colour" -> COLOR
                "palette", "colors" -> PALETTE
                "gradient" -> GRADIENT
                "select", "dropdown", "enum" -> SELECT
                "segmented", "segmented_control" -> SEGMENTED
                "angle", "rotation" -> ANGLE
                "position", "point", "pos2d" -> POSITION
                "vector", "vec2", "vec3" -> VECTOR
                "text", "string" -> TEXT
                "seed" -> SEED
                else -> SLIDER
            }
    }
}

data class ParameterOption(
    val value: String,
    val label: String
)

data class VisibilityCondition(
    val paramId: String,
    val equalsValue: String? = null,
    val notEqualsValue: String? = null,
    val inValues: List<String> = emptyList()
)

data class GradientStop(
    val pos: Float,
    val colorHex: String
)

sealed interface ParameterValue {
    data class NumberVal(val value: Double) : ParameterValue
    data class RangeVal(val start: Double, val end: Double) : ParameterValue
    data class BoolVal(val value: Boolean) : ParameterValue
    data class ColorVal(val hex: String) : ParameterValue
    data class PaletteVal(val colors: List<String>) : ParameterValue
    data class GradientVal(val stops: List<GradientStop>) : ParameterValue
    data class StringVal(val value: String) : ParameterValue
    data class PositionVal(val x: Double, val y: Double) : ParameterValue
    data class VectorVal(val x: Double, val y: Double, val z: Double? = null) : ParameterValue
}

data class ParameterDefinition(
    val id: String,
    val label: String,
    val description: String = "",
    val type: ParameterType,
    val group: String = "General",
    val min: Double = 0.0,
    val max: Double = 100.0,
    val step: Double = 1.0,
    val unit: String = "",
    val options: List<ParameterOption> = emptyList(),
    val defaultValue: ParameterValue,
    val visibleWhen: VisibilityCondition? = null,
    val regexPattern: String? = null,
    val maxLength: Int = 64
)

data class ScriptPreset(
    val name: String,
    val seed: String,
    val params: Map<String, ParameterValue>
)

data class WallpaperScript(
    val id: String,
    val version: String,
    val name: String,
    val author: String,
    val description: String,
    val category: String,
    val tags: List<String>,
    val engine: RenderEngine,
    val supportsTransparency: Boolean = false,
    val parameters: List<ParameterDefinition> = emptyList(),
    val presets: List<ScriptPreset> = emptyList(),
    val sourceCode: String,
    val isBuiltIn: Boolean = false
) {
    fun defaultParams(): Map<String, ParameterValue> =
        parameters.associate { it.id to it.defaultValue }
}

data class ConsoleLogEntry(
    val level: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RenderRequest(
    val scriptId: String,
    val sourceCode: String,
    val width: Int,
    val height: Int,
    val seed: String,
    val params: Map<String, ParameterValue>,
    val format: String = "image/png",
    val quality: Float = 0.92f,
    val transparent: Boolean = false,
    val timeoutMs: Long = 15_000L
)

sealed interface RenderResult {
    data class Success(
        val bitmap: Bitmap,
        val encodedBytes: ByteArray,
        val mimeType: String,
        val renderMs: Long,
        val logs: List<ConsoleLogEntry>
    ) : RenderResult

    data class Failure(
        val error: String,
        val stack: String = "",
        val logs: List<ConsoleLogEntry> = emptyList()
    ) : RenderResult
}
