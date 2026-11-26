package com.example.export

import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class ResolutionPreset(val label: String, val shortEdge: Int, val longEdge: Int) {
    DEVICE("Device Native", 1080, 2400),
    FHD("Full HD (1080p)", 1080, 1920),
    QHD("QHD (1440p)", 1440, 2560),
    UHD_4K("4K UHD", 2160, 3840),
    UHD_8K("8K Ultra", 4320, 7680),
    CUSTOM("Custom", 1440, 2560)
}

enum class AspectRatioOption(val label: String, val ratioWidth: Int, val ratioHeight: Int) {
    PORTRAIT("Portrait (9:16)", 9, 16),
    LANDSCAPE("Landscape (16:9)", 16, 9),
    SQUARE("Square (1:1)", 1, 1),
    DEVICE("Device Ratio", 9, 20)
}

enum class ExportImageFormat(val label: String, val mimeType: String, val extension: String, val supportsQuality: Boolean, val supportsTransparency: Boolean) {
    PNG("PNG (Lossless)", "image/png", "png", false, true),
    JPEG("JPEG", "image/jpeg", "jpg", true, false),
    WEBP("WebP", "image/webp", "webp", true, true)
}

data class ExportConfig(
    val preset: ResolutionPreset = ResolutionPreset.QHD,
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT,
    val width: Int = 1440,
    val height: Int = 2560,
    val lockAspectRatio: Boolean = true,
    val format: ExportImageFormat = ExportImageFormat.PNG,
    val quality: Int = 92,
    val transparentBackground: Boolean = false,
    val filename: String = "seedscape_wallpaper"
)

data class MemoryCheckResult(
    val isSafe: Boolean,
    val estimatedMb: Int,
    val availableMb: Int,
    val fallbackWidth: Int,
    val fallbackHeight: Int,
    val warningMessage: String? = null
)

object ExportConfigCalculator {

    fun dimensionsForPreset(
        preset: ResolutionPreset,
        aspect: AspectRatioOption,
        deviceWidth: Int = 1080,
        deviceHeight: Int = 2400
    ): Pair<Int, Int> {
        if (preset == ResolutionPreset.DEVICE) {
            return when (aspect) {
                AspectRatioOption.PORTRAIT -> minOf(deviceWidth, deviceHeight) to maxOf(deviceWidth, deviceHeight)
                AspectRatioOption.LANDSCAPE -> maxOf(deviceWidth, deviceHeight) to minOf(deviceWidth, deviceHeight)
                AspectRatioOption.SQUARE -> minOf(deviceWidth, deviceHeight) to minOf(deviceWidth, deviceHeight)
                AspectRatioOption.DEVICE -> deviceWidth to deviceHeight
            }
        }
        val shortEdge = preset.shortEdge
        val longEdge = preset.longEdge
        return when (aspect) {
            AspectRatioOption.PORTRAIT -> shortEdge to longEdge
            AspectRatioOption.LANDSCAPE -> longEdge to shortEdge
            AspectRatioOption.SQUARE -> shortEdge to shortEdge
            AspectRatioOption.DEVICE -> {
                val ratio = deviceHeight.toFloat() / deviceWidth.coerceAtLeast(1).toFloat()
                shortEdge to (shortEdge * ratio).roundToInt().coerceIn(256, 8192)
            }
        }
    }

    fun adjustHeightForWidth(newWidth: Int, oldWidth: Int, oldHeight: Int): Int {
        val safeW = newWidth.coerceIn(128, 8192)
        if (oldWidth <= 0) return safeW
        val ratio = oldHeight.toDouble() / oldWidth.toDouble()
        return (safeW * ratio).roundToInt().coerceIn(128, 8192)
    }

    fun adjustWidthForHeight(newHeight: Int, oldWidth: Int, oldHeight: Int): Int {
        val safeH = newHeight.coerceIn(128, 8192)
        if (oldHeight <= 0) return safeH
        val ratio = oldWidth.toDouble() / oldHeight.toDouble()
        return (safeH * ratio).roundToInt().coerceIn(128, 8192)
    }

    fun sanitizeFilename(raw: String, fallback: String = "seedscape_wallpaper"): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return if (cleaned.isBlank()) fallback else cleaned.take(80)
    }

    /**
     * Checks estimated memory needed for Canvas + base64 + Bitmap decoding (approx 16 bytes/pixel peak)
     * against available heap and device RAM, returning a safe scaled fallback if risky.
     */
    fun evaluateMemorySafety(
        width: Int,
        height: Int,
        maxHeapMb: Int,
        availSystemRamMb: Int
    ): MemoryCheckResult {
        val pixels = width.toLong() * height.toLong()
        // Canvas RGBA (4B) + encoded bytes (~2B) + decoded Bitmap (4B) + safety headroom
        val estimatedMb = ((pixels * 12L) / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val safeBudgetMb = min((maxHeapMb * 0.65).toInt(), (availSystemRamMb * 0.45).toInt()).coerceAtLeast(48)

        val maxSafePixels = (safeBudgetMb.toLong() * 1024L * 1024L) / 12L
        if (pixels <= maxSafePixels && width <= 4320 && height <= 7680) {
            return MemoryCheckResult(
                isSafe = true,
                estimatedMb = estimatedMb,
                availableMb = safeBudgetMb,
                fallbackWidth = width,
                fallbackHeight = height
            )
        }

        val scale = sqrt(maxSafePixels.toDouble() / pixels.toDouble()).coerceIn(0.1, 0.95)
        val fbW = ((width * scale).roundToInt() / 8 * 8).coerceAtLeast(512)
        val fbH = ((height * scale).roundToInt() / 8 * 8).coerceAtLeast(512)
        return MemoryCheckResult(
            isSafe = false,
            estimatedMb = estimatedMb,
            availableMb = safeBudgetMb,
            fallbackWidth = fbW,
            fallbackHeight = fbH,
            warningMessage = "${width}×${height} needs ~${estimatedMb}MB (safe budget ~${safeBudgetMb}MB). Recommend ${fbW}×${fbH} for reliable rendering."
        )
    }
}
