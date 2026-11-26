package com.example

import com.example.engine.model.ParameterDefinition
import com.example.engine.model.ParameterType
import com.example.engine.model.ParameterValue
import com.example.engine.model.RenderEngine
import com.example.engine.model.VisibilityCondition
import com.example.engine.schema.ParameterSchemaParser
import com.example.engine.validation.ScriptValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BuiltInScriptsAndSchemaTest {

    @Test
    fun `all six built-in scripts parse metadata cleanly and pass ScriptValidator`() {
        val scriptsDir = listOf(
            File("src/main/assets/scripts"),
            File("app/src/main/assets/scripts")
        ).first { it.exists() }

        val expectedFiles = mapOf(
            "minimalist_geometry.js" to RenderEngine.CANVAS_2D,
            "abstract_fluid_gradients.js" to RenderEngine.CANVAS_2D,
            "retro_vaporwave.js" to RenderEngine.CANVAS_2D,
            "recursive_fractals.js" to RenderEngine.CANVAS_2D,
            "isometric_geometry.js" to RenderEngine.P5,
            "particle_flow_fields.js" to RenderEngine.P5
        )

        for ((filename, expectedEngine) in expectedFiles) {
            val file = File(scriptsDir, filename)
            assertTrue("Missing built-in script $filename", file.exists())
            val source = file.readText()
            val validation = ScriptValidator.validateSource(source)
            assertTrue("Script $filename failed validation: ${validation.errors}", validation.isValid)

            val meta = ParameterSchemaParser.extractBasicMetadataFromSource(source, isBuiltIn = true)
            assertEquals("Engine mismatch for $filename", expectedEngine, meta.engine)
            assertTrue("Missing name for $filename", meta.name.isNotBlank())
            assertTrue("Missing tags for $filename", meta.tags.isNotEmpty())
        }
    }

    @Test
    fun `conditional visibility and value validation rules behave accurately`() {
        val depthDef = ParameterDefinition(
            id = "recursiveDepth",
            label = "Depth",
            type = ParameterType.INTEGER,
            min = 2.0,
            max = 9.0,
            step = 1.0,
            defaultValue = ParameterValue.NumberVal(6.0),
            visibleWhen = VisibilityCondition(
                paramId = "fractalType",
                inValues = listOf("sacred_bloom", "fractal_tree")
            )
        )

        assertFalse(
            ParameterSchemaParser.isParameterVisible(
                depthDef,
                mapOf("fractalType" to ParameterValue.StringVal("julia"))
            )
        )
        assertTrue(
            ParameterSchemaParser.isParameterVisible(
                depthDef,
                mapOf("fractalType" to ParameterValue.StringVal("sacred_bloom"))
            )
        )

        // Integer rounding & clamping
        assertEquals(
            ParameterValue.NumberVal(9.0),
            ParameterSchemaParser.validateValue(depthDef, ParameterValue.NumberVal(14.7))
        )
        assertEquals(
            ParameterValue.NumberVal(2.0),
            ParameterSchemaParser.validateValue(depthDef, ParameterValue.NumberVal(-5.0))
        )

        // Hex color normalization
        assertEquals("#38BDF8", ParameterSchemaParser.normalizeHex("38bdf8", "#000000"))
        assertEquals("#000000", ParameterSchemaParser.normalizeHex("not-a-color", "#000000"))
    }
}
