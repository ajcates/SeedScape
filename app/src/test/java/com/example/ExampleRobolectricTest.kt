package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.validation.ScriptValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Seedscape", appName)
    }

    @Test
    fun `all six built-in wallpaper scripts exist in assets and pass validation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val builtIns = listOf(
            "scripts/minimalist_geometry.js",
            "scripts/abstract_fluid_gradients.js",
            "scripts/retro_vaporwave.js",
            "scripts/recursive_fractals.js",
            "scripts/isometric_geometry.js",
            "scripts/particle_flow_fields.js"
        )
        for (path in builtIns) {
            val source = context.assets.open(path).bufferedReader().use { it.readText() }
            val result = ScriptValidator.validateSource(source)
            assertTrue("Built-in script $path failed validation: ${result.errors}", result.isValid)
        }
    }
}
