package com.example.engine.schema

import com.example.engine.model.GradientStop
import com.example.engine.model.ParameterDefinition
import com.example.engine.model.ParameterOption
import com.example.engine.model.ParameterType
import com.example.engine.model.ParameterValue
import com.example.engine.model.RenderEngine
import com.example.engine.model.ScriptPreset
import com.example.engine.model.VisibilityCondition
import com.example.engine.model.WallpaperScript
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

object ParameterSchemaParser {

    private val hexRegex = Regex("^#([0-9A-Fa-f]{3}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

    fun parseScriptFromMetadataJson(
        metadataJson: JSONObject,
        sourceCode: String,
        isBuiltIn: Boolean
    ): WallpaperScript {
        val id = metadataJson.optString("id", "").ifBlank { "custom-${sourceCode.hashCode()}" }
        val version = metadataJson.optString("version", "1.0.0").ifBlank { "1.0.0" }
        val name = metadataJson.optString("name", "Untitled Style").ifBlank { "Untitled Style" }
        val author = metadataJson.optString("author", "Custom").ifBlank { "Custom" }
        val description = metadataJson.optString("description", "")
        val category = metadataJson.optString("category", "Abstract").ifBlank { "Abstract" }
        val engine = RenderEngine.fromId(metadataJson.optString("engine", "canvas2d"))
        val supportsTransparency = metadataJson.optBoolean("supportsTransparency", false)

        val tags = mutableListOf<String>()
        metadataJson.optJSONArray("tags")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optString(i).trim()
                if (t.isNotEmpty()) tags.add(t)
            }
        }

        val parameters = parseParameterList(metadataJson.optJSONArray("parameters"))
        val presets = parsePresets(metadataJson.optJSONArray("presets"), parameters)

        return WallpaperScript(
            id = id,
            version = version,
            name = name,
            author = author,
            description = description,
            category = category,
            tags = tags,
            engine = engine,
            supportsTransparency = supportsTransparency,
            parameters = parameters,
            presets = presets,
            sourceCode = sourceCode,
            isBuiltIn = isBuiltIn
        )
    }

    fun parseParameterList(array: JSONArray?): List<ParameterDefinition> {
        if (array == null) return emptyList()
        val result = mutableListOf<ParameterDefinition>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parseParameterDefinition(obj)?.let { result.add(it) }
        }
        return result
    }

    fun parseParameterDefinition(obj: JSONObject): ParameterDefinition? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null

        val type = ParameterType.fromId(obj.optString("type", "slider"))
        val label = obj.optString("label", id).ifBlank { id }
        val description = obj.optString("description", "")
        val group = obj.optString("group", "General").ifBlank { "General" }
        val min = if (obj.has("min")) obj.optDouble("min", 0.0) else defaultMin(type)
        val max = if (obj.has("max")) obj.optDouble("max", 100.0) else defaultMax(type)
        val step = if (obj.has("step")) obj.optDouble("step", 1.0) else defaultStep(type)
        val unit = obj.optString("unit", "")
        val maxLength = obj.optInt("maxLength", 64).coerceIn(1, 512)
        val regexPattern = obj.optString("pattern", "").ifBlank { null }

        val options = parseOptions(obj.optJSONArray("options"))
        val visibleWhen = parseVisibility(obj.optJSONObject("visibleWhen") ?: obj.optJSONObject("dependsOn"))
        val defaultValue = parseParameterValue(type, obj.opt("default"), min, max, options)

        return ParameterDefinition(
            id = id,
            label = label,
            description = description,
            type = type,
            group = group,
            min = min,
            max = max,
            step = if (step <= 0.0) 1.0 else step,
            unit = unit,
            options = options,
            defaultValue = defaultValue,
            visibleWhen = visibleWhen,
            regexPattern = regexPattern,
            maxLength = maxLength
        )
    }

    private fun defaultMin(type: ParameterType): Double = when (type) {
        ParameterType.ANGLE -> 0.0
        ParameterType.POSITION -> -1.0
        ParameterType.VECTOR -> -10.0
        else -> 0.0
    }

    private fun defaultMax(type: ParameterType): Double = when (type) {
        ParameterType.ANGLE -> 360.0
        ParameterType.POSITION -> 1.0
        ParameterType.VECTOR -> 10.0
        else -> 100.0
    }

    private fun defaultStep(type: ParameterType): Double = when (type) {
        ParameterType.INTEGER -> 1.0
        ParameterType.DECIMAL -> 0.1
        ParameterType.ANGLE -> 1.0
        else -> 1.0
    }

    private fun parseOptions(array: JSONArray?): List<ParameterOption> {
        if (array == null) return emptyList()
        val list = mutableListOf<ParameterOption>()
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            when (item) {
                is JSONObject -> {
                    val v = item.optString("value", "")
                    val l = item.optString("label", v).ifBlank { v }
                    if (v.isNotEmpty()) list.add(ParameterOption(v, l))
                }
                is String -> {
                    if (item.isNotBlank()) list.add(ParameterOption(item, item.replaceFirstChar { it.uppercase() }))
                }
            }
        }
        return list
    }

    private fun parseVisibility(obj: JSONObject?): VisibilityCondition? {
        if (obj == null) return null
        val paramId = obj.optString("param", obj.optString("parameter", "")).trim()
        if (paramId.isEmpty()) return null
        val equalsVal = if (obj.has("equals")) obj.opt("equals")?.toString() else null
        val notEqualsVal = if (obj.has("notEquals")) obj.opt("notEquals")?.toString() else null
        val inList = mutableListOf<String>()
        obj.optJSONArray("in")?.let { arr ->
            for (i in 0 until arr.length()) {
                inList.add(arr.opt(i)?.toString().orEmpty())
            }
        }
        return VisibilityCondition(
            paramId = paramId,
            equalsValue = equalsVal,
            notEqualsValue = notEqualsVal,
            inValues = inList
        )
    }

    fun parseParameterValue(
        type: ParameterType,
        raw: Any?,
        min: Double = 0.0,
        max: Double = 100.0,
        options: List<ParameterOption> = emptyList()
    ): ParameterValue {
        return when (type) {
            ParameterType.SLIDER, ParameterType.DECIMAL, ParameterType.ANGLE -> {
                val num = (raw as? Number)?.toDouble() ?: raw?.toString()?.toDoubleOrNull() ?: min
                ParameterValue.NumberVal(num.coerceIn(min, max))
            }
            ParameterType.INTEGER -> {
                val num = (raw as? Number)?.toDouble() ?: raw?.toString()?.toDoubleOrNull() ?: min
                ParameterValue.NumberVal(num.coerceIn(min, max).roundToInt().toDouble())
            }
            ParameterType.RANGE -> {
                if (raw is JSONArray && raw.length() >= 2) {
                    val a = raw.optDouble(0, min).coerceIn(min, max)
                    val b = raw.optDouble(1, max).coerceIn(min, max)
                    ParameterValue.RangeVal(minOf(a, b), maxOf(a, b))
                } else {
                    ParameterValue.RangeVal(min, max)
                }
            }
            ParameterType.BOOLEAN -> {
                val b = when (raw) {
                    is Boolean -> raw
                    is String -> raw.equals("true", ignoreCase = true)
                    is Number -> raw.toDouble() != 0.0
                    else -> false
                }
                ParameterValue.BoolVal(b)
            }
            ParameterType.COLOR -> {
                val hex = normalizeHex(raw?.toString(), "#6366F1")
                ParameterValue.ColorVal(hex)
            }
            ParameterType.PALETTE -> {
                val colors = mutableListOf<String>()
                if (raw is JSONArray) {
                    for (i in 0 until raw.length()) {
                        colors.add(normalizeHex(raw.optString(i), "#6366F1"))
                    }
                }
                if (colors.isEmpty()) {
                    colors.addAll(listOf("#6366F1", "#EC4899", "#06B6D4", "#F59E0B"))
                }
                ParameterValue.PaletteVal(colors)
            }
            ParameterType.GRADIENT -> {
                val stops = mutableListOf<GradientStop>()
                if (raw is JSONArray) {
                    for (i in 0 until raw.length()) {
                        val item = raw.opt(i)
                        if (item is JSONObject) {
                            val pos = item.optDouble("pos", i.toDouble() / maxOf(1, raw.length() - 1))
                                .toFloat().coerceIn(0f, 1f)
                            val col = normalizeHex(item.optString("color"), "#6366F1")
                            stops.add(GradientStop(pos, col))
                        } else if (item is String) {
                            val pos = i.toFloat() / maxOf(1, raw.length() - 1)
                            stops.add(GradientStop(pos, normalizeHex(item, "#6366F1")))
                        }
                    }
                }
                if (stops.size < 2) {
                    stops.clear()
                    stops.add(GradientStop(0f, "#0F172A"))
                    stops.add(GradientStop(1f, "#38BDF8"))
                }
                ParameterValue.GradientVal(stops.sortedBy { it.pos })
            }
            ParameterType.SELECT, ParameterType.SEGMENTED -> {
                val candidate = raw?.toString().orEmpty()
                val valid = if (options.isEmpty() || options.any { it.value == candidate }) {
                    candidate
                } else {
                    options.first().value
                }
                ParameterValue.StringVal(valid)
            }
            ParameterType.POSITION -> {
                if (raw is JSONObject) {
                    val x = raw.optDouble("x", 0.0).coerceIn(min, max)
                    val y = raw.optDouble("y", 0.0).coerceIn(min, max)
                    ParameterValue.PositionVal(x, y)
                } else {
                    ParameterValue.PositionVal(0.0, 0.0)
                }
            }
            ParameterType.VECTOR -> {
                if (raw is JSONObject) {
                    val x = raw.optDouble("x", 0.0).coerceIn(min, max)
                    val y = raw.optDouble("y", 0.0).coerceIn(min, max)
                    val z = if (raw.has("z")) raw.optDouble("z", 0.0).coerceIn(min, max) else null
                    ParameterValue.VectorVal(x, y, z)
                } else {
                    ParameterValue.VectorVal(0.0, 0.0, 0.0)
                }
            }
            ParameterType.TEXT, ParameterType.SEED -> {
                ParameterValue.StringVal(raw?.toString().orEmpty())
            }
        }
    }

    private fun parsePresets(array: JSONArray?, definitions: List<ParameterDefinition>): List<ScriptPreset> {
        if (array == null) return emptyList()
        val defMap = definitions.associateBy { it.id }
        val result = mutableListOf<ScriptPreset>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name", "Preset ${i + 1}")
            val seed = obj.optString("seed", "preset-$i")
            val paramsObj = obj.optJSONObject("params") ?: JSONObject()
            val values = parseParamMap(paramsObj, defMap)
            result.add(ScriptPreset(name = name, seed = seed, params = values))
        }
        return result
    }

    fun parseParamMap(
        json: JSONObject,
        definitions: Map<String, ParameterDefinition>
    ): Map<String, ParameterValue> {
        val out = mutableMapOf<String, ParameterValue>()
        for ((id, def) in definitions) {
            out[id] = if (json.has(id)) {
                parseParameterValue(def.type, json.opt(id), def.min, def.max, def.options)
            } else {
                def.defaultValue
            }
        }
        return out
    }

    fun parseParamsJsonString(
        paramsJson: String,
        definitions: List<ParameterDefinition>
    ): Map<String, ParameterValue> {
        val defMap = definitions.associateBy { it.id }
        return try {
            parseParamMap(JSONObject(paramsJson), defMap)
        } catch (_: Exception) {
            definitions.associate { it.id to it.defaultValue }
        }
    }

    fun toParamsJsonObject(values: Map<String, ParameterValue>): JSONObject {
        val obj = JSONObject()
        values.toSortedMap().forEach { (key, value) ->
            when (value) {
                is ParameterValue.NumberVal -> obj.put(key, value.value)
                is ParameterValue.RangeVal -> obj.put(key, JSONArray().apply {
                    put(value.start)
                    put(value.end)
                })
                is ParameterValue.BoolVal -> obj.put(key, value.value)
                is ParameterValue.ColorVal -> obj.put(key, value.hex)
                is ParameterValue.PaletteVal -> obj.put(key, JSONArray().apply {
                    value.colors.forEach { put(it) }
                })
                is ParameterValue.GradientVal -> obj.put(key, JSONArray().apply {
                    value.stops.forEach { stop ->
                        put(JSONObject().apply {
                            put("pos", stop.pos.toDouble())
                            put("color", stop.colorHex)
                        })
                    }
                })
                is ParameterValue.StringVal -> obj.put(key, value.value)
                is ParameterValue.PositionVal -> obj.put(key, JSONObject().apply {
                    put("x", value.x)
                    put("y", value.y)
                })
                is ParameterValue.VectorVal -> obj.put(key, JSONObject().apply {
                    put("x", value.x)
                    put("y", value.y)
                    value.z?.let { put("z", it) }
                })
            }
        }
        return obj
    }

    fun toCanonicalParamsJson(values: Map<String, ParameterValue>): String =
        toParamsJsonObject(values).toString()

    fun isParameterVisible(
        definition: ParameterDefinition,
        currentValues: Map<String, ParameterValue>
    ): Boolean {
        val cond = definition.visibleWhen ?: return true
        val target = currentValues[cond.paramId] ?: return true
        val targetStr = when (target) {
            is ParameterValue.StringVal -> target.value
            is ParameterValue.BoolVal -> target.value.toString()
            is ParameterValue.NumberVal -> target.value.toString()
            is ParameterValue.ColorVal -> target.hex
            else -> target.toString()
        }
        if (cond.equalsValue != null && targetStr != cond.equalsValue) return false
        if (cond.notEqualsValue != null && targetStr == cond.notEqualsValue) return false
        if (cond.inValues.isNotEmpty() && targetStr !in cond.inValues) return false
        return true
    }

    fun validateValue(definition: ParameterDefinition, value: ParameterValue): ParameterValue {
        return when (value) {
            is ParameterValue.NumberVal -> {
                val clamped = value.value.coerceIn(definition.min, definition.max)
                if (definition.type == ParameterType.INTEGER) {
                    ParameterValue.NumberVal(clamped.roundToInt().toDouble())
                } else {
                    ParameterValue.NumberVal(clamped)
                }
            }
            is ParameterValue.RangeVal -> {
                val a = value.start.coerceIn(definition.min, definition.max)
                val b = value.end.coerceIn(definition.min, definition.max)
                ParameterValue.RangeVal(minOf(a, b), maxOf(a, b))
            }
            is ParameterValue.ColorVal -> ParameterValue.ColorVal(normalizeHex(value.hex, "#6366F1"))
            is ParameterValue.StringVal -> {
                val trimmed = value.value.take(definition.maxLength)
                ParameterValue.StringVal(trimmed)
            }
            is ParameterValue.PositionVal -> ParameterValue.PositionVal(
                x = value.x.coerceIn(definition.min, definition.max),
                y = value.y.coerceIn(definition.min, definition.max)
            )
            is ParameterValue.VectorVal -> ParameterValue.VectorVal(
                x = value.x.coerceIn(definition.min, definition.max),
                y = value.y.coerceIn(definition.min, definition.max),
                z = value.z?.coerceIn(definition.min, definition.max)
            )
            else -> value
        }
    }

    fun normalizeHex(raw: String?, fallback: String): String {
        val candidate = raw?.trim().orEmpty()
        if (hexRegex.matches(candidate)) return candidate.uppercase()
        if (candidate.length == 6 && hexRegex.matches("#$candidate")) return "#${candidate.uppercase()}"
        return fallback.uppercase()
    }

    /**
     * Fast regex-based metadata pre-parser so scripts can populate UI metadata synchronously
     * on JVM tests or cold boot before the WebView engine finishes warming up.
     */
    fun extractBasicMetadataFromSource(sourceCode: String, isBuiltIn: Boolean): WallpaperScript {
        fun matchString(key: String, fallback: String): String {
            val regex = Regex("""\b$key\s*:\s*["'`]([^"'`]+)["'`]""")
            return regex.find(sourceCode)?.groupValues?.getOrNull(1)?.trim() ?: fallback
        }
        val id = matchString("id", "script-${sourceCode.hashCode()}")
        val version = matchString("version", "1.0.0")
        val name = matchString("name", "Untitled Style")
        val author = matchString("author", "Custom")
        val description = matchString("description", "")
        val category = matchString("category", "Abstract")
        val engine = RenderEngine.fromId(matchString("engine", "canvas2d"))
        val supportsTransparency = Regex("""\bsupportsTransparency\s*:\s*true\b""").containsMatchIn(sourceCode)

        val tagsMatch = Regex("""\btags\s*:\s*\[([^\]]*)]""").find(sourceCode)
        val tags = tagsMatch?.groupValues?.getOrNull(1)
            ?.split(",")
            ?.map { it.trim().trim('"', '\'', '`') }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        return WallpaperScript(
            id = id,
            version = version,
            name = name,
            author = author,
            description = description,
            category = category,
            tags = tags,
            engine = engine,
            supportsTransparency = supportsTransparency,
            parameters = emptyList(),
            presets = emptyList(),
            sourceCode = sourceCode,
            isBuiltIn = isBuiltIn
        )
    }
}
