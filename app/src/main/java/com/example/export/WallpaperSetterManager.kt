package com.example.export

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class WallpaperTarget(val label: String) {
    HOME("Home Screen"),
    LOCK("Lock Screen"),
    BOTH("Home & Lock")
}

data class NormalizedCrop(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

class WallpaperSetterManager(private val context: Context) {

    suspend fun applyWallpaper(
        bitmap: Bitmap,
        target: WallpaperTarget = WallpaperTarget.HOME,
        crop: NormalizedCrop = NormalizedCrop()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            val l = (crop.left.coerceIn(0f, 0.9f) * bitmap.width).roundToInt()
            val t = (crop.top.coerceIn(0f, 0.9f) * bitmap.height).roundToInt()
            val r = (crop.right.coerceIn(crop.left + 0.1f, 1f) * bitmap.width).roundToInt()
            val b = (crop.bottom.coerceIn(crop.top + 0.1f, 1f) * bitmap.height).roundToInt()
            val cropRect = Rect(l, t, r.coerceAtLeast(l + 1), b.coerceAtLeast(t + 1))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val flags = when (target) {
                    WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                    WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                    WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                wm.setBitmap(bitmap, cropRect, true, flags)
            } else {
                val cropped = Bitmap.createBitmap(
                    bitmap,
                    cropRect.left,
                    cropRect.top,
                    cropRect.width().coerceAtMost(bitmap.width - cropRect.left),
                    cropRect.height().coerceAtMost(bitmap.height - cropRect.top)
                )
                wm.setBitmap(cropped)
                if (cropped !== bitmap) cropped.recycle()
            }
            Unit
        }
    }
}
