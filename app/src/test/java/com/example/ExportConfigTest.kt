package com.example

import com.example.export.AspectRatioOption
import com.example.export.ExportConfigCalculator
import com.example.export.ResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportConfigTest {

    @Test
    fun `resolution presets compute expected portrait, landscape, and square dimensions`() {
        assertEquals(2160 to 3840, ExportConfigCalculator.dimensionsForPreset(ResolutionPreset.UHD_4K, AspectRatioOption.PORTRAIT))
        assertEquals(3840 to 2160, ExportConfigCalculator.dimensionsForPreset(ResolutionPreset.UHD_4K, AspectRatioOption.LANDSCAPE))
        assertEquals(2160 to 2160, ExportConfigCalculator.dimensionsForPreset(ResolutionPreset.UHD_4K, AspectRatioOption.SQUARE))
        assertEquals(1080 to 2400, ExportConfigCalculator.dimensionsForPreset(ResolutionPreset.DEVICE, AspectRatioOption.DEVICE, 1080, 2400))
    }

    @Test
    fun `aspect ratio locking preserves proportions when editing width or height`() {
        val newH = ExportConfigCalculator.adjustHeightForWidth(newWidth = 2160, oldWidth = 1080, oldHeight = 1920)
        assertEquals(3840, newH)

        val newW = ExportConfigCalculator.adjustWidthForHeight(newHeight = 1000, oldWidth = 1600, oldHeight = 800)
        assertEquals(2000, newW)
    }

    @Test
    fun `filename sanitization removes unsafe characters`() {
        assertEquals("Retro_Vaporwave_4K", ExportConfigCalculator.sanitizeFilename("Retro / Vaporwave: 4K!"))
        assertEquals("fallback_name", ExportConfigCalculator.sanitizeFilename("   ///   ", "fallback_name"))
    }

    @Test
    fun `memory guardrail flags excessive 8K render on constrained device and proposes safe fallback`() {
        val lowMemCheck = ExportConfigCalculator.evaluateMemorySafety(
            width = 4320,
            height = 7680,
            maxHeapMb = 256,
            availSystemRamMb = 512
        )
        assertFalse(lowMemCheck.isSafe)
        assertTrue(lowMemCheck.fallbackWidth < 4320)
        assertTrue(lowMemCheck.fallbackHeight < 7680)

        val normalFhdCheck = ExportConfigCalculator.evaluateMemorySafety(
            width = 1080,
            height = 1920,
            maxHeapMb = 512,
            availSystemRamMb = 2048
        )
        assertTrue(normalFhdCheck.isSafe)
        assertEquals(1080, normalFhdCheck.fallbackWidth)
        assertEquals(1920, normalFhdCheck.fallbackHeight)
    }
}
