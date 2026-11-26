package com.example

import com.example.engine.model.ParameterDefinition
import com.example.engine.model.ParameterType
import com.example.engine.model.ParameterValue
import com.example.engine.templates.ScriptTemplates
import com.example.engine.validation.ScriptValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptValidatorTest {

    @Test
    fun `starter templates pass validation without errors`() {
        val canvasResult = ScriptValidator.validateSource(ScriptTemplates.canvas2dStarter)
        assertTrue("Canvas2D template should be valid: ${canvasResult.errors}", canvasResult.isValid)

        val p5Result = ScriptValidator.validateSource(ScriptTemplates.p5Starter)
        assertTrue("p5 template should be valid: ${p5Result.errors}", p5Result.isValid)
    }

    @Test
    fun `missing required metadata and render function are rejected`() {
        val badScript = """
            export default {
              engine: "canvas2d"
            };
        """.trimIndent()
        val result = ScriptValidator.validateSource(badScript)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.message.contains("'id'") })
        assertTrue(result.errors.any { it.message.contains("'name'") })
        assertTrue(result.errors.any { it.message.contains("render") })
    }

    @Test
    fun `forbidden network and bridge APIs are blocked`() {
        val maliciousScript = """
            export default {
              id: "bad-net",
              name: "Bad Net",
              engine: "canvas2d",
              render({ ctx }) {
                fetch("https://example.com");
                SeedscapeBridge.onRenderComplete("hack");
              }
            };
        """.trimIndent()
        val result = ScriptValidator.validateSource(maliciousScript)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.message.contains("fetch") })
        assertTrue(result.errors.any { it.message.contains("bridge", ignoreCase = true) })
    }

    @Test
    fun `Math random triggers determinism warning but remains valid`() {
        val script = """
            export default {
              id: "warn-rand",
              name: "Warn Rand",
              engine: "canvas2d",
              render({ ctx }) {
                const x = Math.random();
              }
            };
        """.trimIndent()
        val result = ScriptValidator.validateSource(script)
        assertTrue(result.isValid)
        assertTrue(result.warnings.any { it.message.contains("Math.random") })
    }

    @Test
    fun `unbalanced braces and duplicate parameter ids fail validation`() {
        val brokenBraces = """
            export default {
              id: "broken",
              name: "Broken",
              engine: "canvas2d",
              render({ ctx }) {
                if (true) {
              }
            };
        """.trimIndent()
        assertFalse(ScriptValidator.validateSource(brokenBraces).isValid)

        val dupParams = listOf(
            ParameterDefinition(id = "size", label = "Size", type = ParameterType.SLIDER, min = 1.0, max = 10.0, defaultValue = ParameterValue.NumberVal(5.0)),
            ParameterDefinition(id = "size", label = "Size 2", type = ParameterType.SLIDER, min = 20.0, max = 5.0, defaultValue = ParameterValue.NumberVal(5.0))
        )
        val paramResult = ScriptValidator.validateSource(ScriptTemplates.canvas2dStarter, dupParams)
        assertFalse(paramResult.isValid)
        assertTrue(paramResult.errors.any { it.message.contains("Duplicate parameter id") })
        assertTrue(paramResult.errors.any { it.message.contains("greater than max") })
    }
}
