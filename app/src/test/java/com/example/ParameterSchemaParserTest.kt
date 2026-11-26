package com.example

import com.example.engine.model.ParameterType
import com.example.engine.model.ParameterValue
import com.example.engine.schema.ParameterSchemaParser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParameterSchemaParserTest {

    @Test
    fun `parses diverse parameter types and round-trips canonical JSON`() {
        val metaJson = JSONObject(
            """
            {
              "id": "test-style",
              "version": "1.2.0",
              "name": "Test Style",
              "author": "QA",
              "category": "Geometry",
              "engine": "p5",
              "tags": ["test", "schema"],
              "parameters": [
                { "id": "density", "label": "Density", "type": "slider", "min": 1, "max": 50, "step": 1, "default": 20 },
                { "id": "heightRange", "label": "Heights", "type": "range", "min": 0.5, "max": 5.0, "default": [1.0, 3.5] },
                { "id": "enabled", "label": "Enabled", "type": "boolean", "default": true },
                { "id": "accent", "label": "Accent", "type": "color", "default": "#38bdf8" },
                { "id": "palette", "label": "Palette", "type": "palette", "default": ["#112233", "#445566"] },
                { "id": "gradient", "label": "Gradient", "type": "gradient", "default": [{"pos": 0.0, "color": "#000000"}, {"pos": 1.0, "color": "#ffffff"}] },
                { "id": "center", "label": "Center", "type": "position", "min": -1.0, "max": 1.0, "default": {"x": 0.25, "y": -0.5} },
                { "id": "mode", "label": "Mode", "type": "select", "options": ["julia", "mandelbrot"], "default": "julia" },
                { "id": "depth", "label": "Depth", "type": "integer", "min": 1, "max": 8, "default": 4, "visibleWhen": {"param": "mode", "equals": "mandelbrot"} }
              ]
            }
            """.trimIndent()
        )

        val script = ParameterSchemaParser.parseScriptFromMetadataJson(metaJson, "export default {}", isBuiltIn = false)
        assertEquals("test-style", script.id)
        assertEquals(9, script.parameters.size)

        val defaults = script.defaultParams()
        assertEquals(ParameterValue.NumberVal(20.0), defaults["density"])
        assertEquals(ParameterValue.RangeVal(1.0, 3.5), defaults["heightRange"])
        assertEquals(ParameterValue.BoolVal(true), defaults["enabled"])
        assertEquals(ParameterValue.ColorVal("#38BDF8"), defaults["accent"])
        assertEquals(ParameterValue.PositionVal(0.25, -0.5), defaults["center"])

        // Conditional visibility check
        val depthDef = script.parameters.first { it.id == "depth" }
        assertFalse(ParameterSchemaParser.isParameterVisible(depthDef, defaults))
        val mandelbrotValues = defaults + ("mode" to ParameterValue.StringVal("mandelbrot"))
        assertTrue(ParameterSchemaParser.isParameterVisible(depthDef, mandelbrotValues))

        // Canonical JSON round-trip
        val jsonStr = ParameterSchemaParser.toCanonicalParamsJson(mandelbrotValues)
        val parsedBack = ParameterSchemaParser.parseParamsJsonString(jsonStr, script.parameters)
        assertEquals(mandelbrotValues["density"], parsedBack["density"])
        assertEquals(mandelbrotValues["heightRange"], parsedBack["heightRange"])
        assertEquals(mandelbrotValues["center"], parsedBack["center"])
        assertEquals(mandelbrotValues["mode"], parsedBack["mode"])
    }

    @Test
    fun `clamps out-of-range values during validation`() {
        val def = ParameterSchemaParser.parseParameterDefinition(
            JSONObject("""{"id":"zoom","label":"Zoom","type":"slider","min":0.5,"max":5.0,"default":1.0}""")
        )!!
        assertEquals(ParameterType.SLIDER, def.type)
        val clampedHigh = ParameterSchemaParser.validateValue(def, ParameterValue.NumberVal(99.0))
        val clampedLow = ParameterSchemaParser.validateValue(def, ParameterValue.NumberVal(-4.0))
        assertEquals(ParameterValue.NumberVal(5.0), clampedHigh)
        assertEquals(ParameterValue.NumberVal(0.5), clampedLow)
    }

    @Test
    fun `parses presets array correctly`() {
        val arr = JSONArray("""[{"id":"count","label":"Count","type":"integer","min":1,"max":10,"default":3}]""")
        val params = ParameterSchemaParser.parseParameterList(arr)
        assertEquals(1, params.size)
        assertEquals(ParameterValue.NumberVal(3.0), params.first().defaultValue)
    }
}
