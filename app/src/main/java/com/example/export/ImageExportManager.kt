package com.example.export

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.engine.model.ParameterValue
import com.example.engine.model.RenderRequest
import com.example.engine.model.RenderResult
import com.example.engine.model.WallpaperScript
import com.example.engine.renderer.WallpaperRendererEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface ExportOutcome {
    data class SavedToGallery(val uri: Uri, val displayName: String, val width: Int, val height: Int, val renderMs: Long) : ExportOutcome
    data class ReadyToShare(val uri: Uri, val mimeType: String, val displayName: String) : ExportOutcome
    data class Error(val message: String) : ExportOutcome
}

class ImageExportManager(
    private val context: Context,
    private val renderer: WallpaperRendererEngine
) {

    fun checkMemory(width: Int, height: Int): MemoryCheckResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availSysMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(256)
        val maxHeapMb = (Runtime.getRuntime().maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(128)
        return ExportConfigCalculator.evaluateMemorySafety(width, height, maxHeapMb, availSysMb)
    }

    suspend fun renderAndSaveToGallery(
        script: WallpaperScript,
        seed: String,
        params: Map<String, ParameterValue>,
        config: ExportConfig
    ): ExportOutcome {
        val renderResult = renderHighRes(script, seed, params, config)
        return when (renderResult) {
            is RenderResult.Failure -> ExportOutcome.Error(renderResult.error)
            is RenderResult.Success -> {
                try {
                    val fileName = "${ExportConfigCalculator.sanitizeFilename(config.filename)}.${config.format.extension}"
                    val uri = saveBitmapToMediaStore(renderResult.bitmap, fileName, config.format, config.quality)
                    renderResult.bitmap.recycle()
                    if (uri != null) {
                        ExportOutcome.SavedToGallery(uri, fileName, config.width, config.height, renderResult.renderMs)
                    } else {
                        ExportOutcome.Error("Could not create MediaStore entry for export.")
                    }
                } catch (e: Exception) {
                    ExportOutcome.Error(e.localizedMessage ?: "Failed to save wallpaper to gallery.")
                }
            }
        }
    }

    suspend fun renderForShare(
        script: WallpaperScript,
        seed: String,
        params: Map<String, ParameterValue>,
        config: ExportConfig
    ): ExportOutcome {
        val renderResult = renderHighRes(script, seed, params, config)
        return when (renderResult) {
            is RenderResult.Failure -> ExportOutcome.Error(renderResult.error)
            is RenderResult.Success -> {
                try {
                    val fileName = "${ExportConfigCalculator.sanitizeFilename(config.filename)}.${config.format.extension}"
                    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val outFile = File(exportDir, fileName)
                    withContext(Dispatchers.IO) {
                        FileOutputStream(outFile).use { stream ->
                            compressBitmap(renderResult.bitmap, config.format, config.quality, stream)
                        }
                    }
                    renderResult.bitmap.recycle()
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        outFile
                    )
                    ExportOutcome.ReadyToShare(uri, config.format.mimeType, fileName)
                } catch (e: Exception) {
                    ExportOutcome.Error(e.localizedMessage ?: "Failed to prepare wallpaper for sharing.")
                }
            }
        }
    }

    fun launchShareSheet(uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Wallpaper").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private suspend fun renderHighRes(
        script: WallpaperScript,
        seed: String,
        params: Map<String, ParameterValue>,
        config: ExportConfig
    ): RenderResult {
        val transparent = config.transparentBackground && script.supportsTransparency && config.format.supportsTransparency
        return renderer.render(
            RenderRequest(
                scriptId = script.id,
                sourceCode = script.sourceCode,
                width = config.width,
                height = config.height,
                seed = seed,
                params = params,
                format = if (transparent) "image/png" else config.format.mimeType,
                quality = config.quality / 100f,
                transparent = transparent,
                timeoutMs = 45_000L
            )
        )
    }

    private suspend fun saveBitmapToMediaStore(
        bitmap: Bitmap,
        displayName: String,
        format: ExportImageFormat,
        quality: Int
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Seedscape")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(collection, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                compressBitmap(bitmap, format, quality, stream)
            } ?: return@withContext null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private fun compressBitmap(
        bitmap: Bitmap,
        format: ExportImageFormat,
        quality: Int,
        out: java.io.OutputStream
    ) {
        val compressFormat = when (format) {
            ExportImageFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        bitmap.compress(compressFormat, quality.coerceIn(10, 100), out)
    }
}
