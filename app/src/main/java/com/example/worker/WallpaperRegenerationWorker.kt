package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.db.SeedscapeDatabase
import com.example.data.prefs.AutoRegenMode
import com.example.data.prefs.SettingsPreferences
import com.example.data.repository.SeedscapeRepository
import com.example.engine.model.RenderRequest
import com.example.engine.model.RenderResult
import com.example.engine.renderer.WallpaperRendererEngine
import com.example.engine.schema.ParameterSchemaParser
import com.example.engine.seed.SeedUtils
import com.example.export.WallpaperSetterManager
import com.example.export.WallpaperTarget
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class WallpaperRegenerationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "WallpaperRegenWorker"
    }

    override suspend fun doWork(): Result {
        return try {
            val prefs = SettingsPreferences(applicationContext)
            val settings = prefs.settingsFlow.first()
            val db = SeedscapeDatabase.getInstance(applicationContext)
            val renderer = WallpaperRendererEngine(applicationContext)
            val repo = SeedscapeRepository(applicationContext, db.dao(), renderer)
            val setter = WallpaperSetterManager(applicationContext)

            val scripts = repo.getAllScriptsSnapshot()
            if (scripts.isEmpty()) return Result.success()

            val dm = applicationContext.resources.displayMetrics
            val targetW = dm.widthPixels.coerceIn(720, 1440)
            val targetH = dm.heightPixels.coerceIn(1280, 2880)

            val chosenRender: RenderRequest = when (settings.autoRegenMode) {
                AutoRegenMode.NEW_SEED_STYLE -> {
                    val script = scripts.find { it.id == settings.autoRegenTargetScriptId } ?: scripts.first()
                    val newSeed = SeedUtils.generateRandomSeed()
                    RenderRequest(
                        scriptId = script.id,
                        sourceCode = script.sourceCode,
                        width = targetW,
                        height = targetH,
                        seed = newSeed,
                        params = script.presets.firstOrNull()?.params ?: script.defaultParams(),
                        timeoutMs = 30_000L
                    )
                }
                AutoRegenMode.ROTATE_SAVED -> {
                    val saved = repo.getSavedWallpapersSnapshot()
                    if (saved.isNotEmpty()) {
                        val pick = saved[Random.nextInt(saved.size)]
                        val script = scripts.find { it.id == pick.scriptId } ?: scripts.first()
                        val params = ParameterSchemaParser.parseParamsJsonString(pick.paramsJson, script.parameters)
                        RenderRequest(
                            scriptId = script.id,
                            sourceCode = script.sourceCode,
                            width = targetW,
                            height = targetH,
                            seed = pick.seed,
                            params = params,
                            timeoutMs = 30_000L
                        )
                    } else {
                        val script = scripts[Random.nextInt(scripts.size)]
                        RenderRequest(
                            scriptId = script.id,
                            sourceCode = script.sourceCode,
                            width = targetW,
                            height = targetH,
                            seed = SeedUtils.generateRandomSeed(),
                            params = script.defaultParams(),
                            timeoutMs = 30_000L
                        )
                    }
                }
                AutoRegenMode.RANDOM_COLLECTION -> {
                    val items = if (settings.autoRegenTargetCollectionId > 0) {
                        repo.getSavedWallpapersInCollectionSnapshot(settings.autoRegenTargetCollectionId)
                    } else {
                        repo.getSavedWallpapersSnapshot()
                    }
                    if (items.isNotEmpty()) {
                        val pick = items[Random.nextInt(items.size)]
                        val script = scripts.find { it.id == pick.scriptId } ?: scripts.first()
                        val params = ParameterSchemaParser.parseParamsJsonString(pick.paramsJson, script.parameters)
                        RenderRequest(
                            scriptId = script.id,
                            sourceCode = script.sourceCode,
                            width = targetW,
                            height = targetH,
                            seed = pick.seed,
                            params = params,
                            timeoutMs = 30_000L
                        )
                    } else {
                        val script = scripts[Random.nextInt(scripts.size)]
                        RenderRequest(
                            scriptId = script.id,
                            sourceCode = script.sourceCode,
                            width = targetW,
                            height = targetH,
                            seed = SeedUtils.generateRandomSeed(),
                            params = script.defaultParams(),
                            timeoutMs = 30_000L
                        )
                    }
                }
            }

            when (val res = renderer.render(chosenRender)) {
                is RenderResult.Success -> {
                    val target = runCatching { WallpaperTarget.valueOf(settings.autoRegenTargetScreen) }
                        .getOrDefault(WallpaperTarget.HOME)
                    val applied = setter.applyWallpaper(res.bitmap, target)
                    res.bitmap.recycle()
                    if (applied.isSuccess) {
                        prefs.markAutoRegenRun(System.currentTimeMillis())
                        Log.i(TAG, "Auto-regenerated wallpaper using ${chosenRender.scriptId} (${chosenRender.seed})")
                        Result.success()
                    } else {
                        Log.e(TAG, "Failed to apply wallpaper", applied.exceptionOrNull())
                        Result.retry()
                    }
                }
                is RenderResult.Failure -> {
                    Log.e(TAG, "Background render failed: ${res.error}")
                    Result.retry()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "WallpaperRegenerationWorker error", e)
            Result.retry()
        }
    }
}

object WallpaperScheduleManager {
    private const val UNIQUE_WORK_NAME = "seedscape_auto_wallpaper_regen"

    fun syncSchedule(context: Context, enabled: Boolean, intervalHours: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val hours = intervalHours.coerceAtLeast(1).toLong()
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<WallpaperRegenerationWorker>(hours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateRun(context: Context) {
        val request = OneTimeWorkRequestBuilder<WallpaperRegenerationWorker>().build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
