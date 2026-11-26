package com.example.engine.renderer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.engine.model.ConsoleLogEntry
import com.example.engine.model.RenderRequest
import com.example.engine.model.RenderResult
import com.example.engine.model.WallpaperScript
import com.example.engine.schema.ParameterSchemaParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ScriptInspectionResult(
    val ok: Boolean,
    val script: WallpaperScript? = null,
    val hasRender: Boolean = false,
    val error: String? = null,
    val logs: List<ConsoleLogEntry> = emptyList()
)

/**
 * Isolated WebView JavaScript rendering engine.
 * - Serves only locally bundled assets under https://appassets.androidplatform.net/assets/renderer/
 * - Blocks every external network request (returns 403)
 * - Disables file & content URI access
 * - Reassembles chunked base64 output so 4K/8K exports never overflow Binder limits
 * - Recovers gracefully from timeouts or faulty user scripts
 */
class WallpaperRendererEngine(private val appContext: Context) {

    companion object {
        private const val TAG = "WallpaperRenderer"
        private const val ASSET_HOST = "appassets.androidplatform.net"
        private const val RENDERER_URL = "https://$ASSET_HOST/assets/renderer/index.html"
    }

    private val renderMutex = Mutex()
    @Volatile private var webView: WebView? = null
    @Volatile private var readyDeferred: CompletableDeferred<Unit> = CompletableDeferred()

    private class PendingRender(
        val deferred: CompletableDeferred<RawRenderPayload>,
        var width: Int = 0,
        var height: Int = 0,
        var mimeType: String = "image/png",
        var totalChunks: Int = 1,
        var renderMs: Long = 0,
        var logs: List<ConsoleLogEntry> = emptyList(),
        val chunks: MutableMap<Int, String> = ConcurrentHashMap()
    )

    private sealed interface RawRenderPayload {
        data class Ok(
            val base64: String,
            val mimeType: String,
            val renderMs: Long,
            val logs: List<ConsoleLogEntry>
        ) : RawRenderPayload

        data class Err(
            val error: String,
            val stack: String,
            val logs: List<ConsoleLogEntry>
        ) : RawRenderPayload
    }

    private val pendingRenders = ConcurrentHashMap<String, PendingRender>()
    private val pendingInspections = ConcurrentHashMap<String, CompletableDeferred<String>>()

    private suspend fun ensureInitialized() {
        if (webView != null && readyDeferred.isCompleted) return
        withContext(Dispatchers.Main) {
            if (webView == null) {
                readyDeferred = CompletableDeferred()
                webView = createIsolatedWebView()
                webView?.loadUrl(RENDERER_URL)
            }
        }
        try {
            withTimeout(10_000L) {
                readyDeferred.await()
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Renderer WebView init timed out, recreating", e)
            resetWebView()
            throw IllegalStateException("Renderer engine timed out during startup.")
        }
    }

    private suspend fun resetWebView() {
        withContext(Dispatchers.Main) {
            try {
                webView?.stopLoading()
                webView?.removeJavascriptInterface("SeedscapeBridge")
                webView?.destroy()
            } catch (e: Exception) {
                Log.w(TAG, "Error destroying WebView", e)
            }
            webView = null
            readyDeferred = CompletableDeferred()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createIsolatedWebView(): WebView {
        return WebView(appContext).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                databaseEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                blockNetworkLoads = false // We enforce strict host whitelist in shouldInterceptRequest
                cacheMode = WebSettings.LOAD_NO_CACHE
                mediaPlaybackRequiresUserGesture = true
            }
            addJavascriptInterface(JsBridge(), "SeedscapeBridge")
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (consoleMessage != null) {
                        Log.d(TAG, "JS[${consoleMessage.messageLevel()}]: ${consoleMessage.message()}")
                    }
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val uri = request?.url ?: return forbiddenResponse()
                    return interceptLocalAsset(uri)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = true
            }
        }
    }

    private fun interceptLocalAsset(uri: Uri): WebResourceResponse {
        if (uri.scheme != "https" || uri.host != ASSET_HOST) {
            return forbiddenResponse()
        }
        val path = uri.path?.removePrefix("/assets/") ?: return forbiddenResponse()
        // Restrict strictly to renderer/ assets and block path traversal
        if (!path.startsWith("renderer/") || path.contains("..")) {
            return forbiddenResponse()
        }
        return try {
            val stream = appContext.assets.open(path)
            val mime = when {
                path.endsWith(".html") -> "text/html"
                path.endsWith(".js") -> "application/javascript"
                path.endsWith(".css") -> "text/css"
                else -> "application/octet-stream"
            }
            WebResourceResponse(mime, "UTF-8", stream).apply {
                responseHeaders = mapOf("Access-Control-Allow-Origin" to "https://$ASSET_HOST")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Missing renderer asset: $path", e)
            forbiddenResponse()
        }
    }

    private fun forbiddenResponse(): WebResourceResponse =
        WebResourceResponse(
            "text/plain",
            "UTF-8",
            403,
            "Forbidden",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )

    suspend fun inspectScript(sourceCode: String, isBuiltIn: Boolean = false): ScriptInspectionResult {
        return renderMutex.withLock {
            val requestId = UUID.randomUUID().toString()
            val deferred = CompletableDeferred<String>()
            pendingInspections[requestId] = deferred
            try {
                ensureInitialized()
                val jsArgId = JSONObject.quote(requestId)
                val jsArgSrc = JSONObject.quote(sourceCode)
                withContext(Dispatchers.Main) {
                    webView?.evaluateJavascript("window.__seedscapeInspect($jsArgId, $jsArgSrc);", null)
                }
                val raw = withTimeout(6_000L) { deferred.await() }
                withContext(Dispatchers.Default) {
                    val json = JSONObject(raw)
                    val logs = parseLogs(json.optJSONArray("logs"))
                    if (json.optBoolean("ok", false)) {
                        val meta = json.getJSONObject("metadata")
                        val script = ParameterSchemaParser.parseScriptFromMetadataJson(meta, sourceCode, isBuiltIn)
                        ScriptInspectionResult(
                            ok = true,
                            script = script,
                            hasRender = json.optBoolean("hasRender", false),
                            logs = logs
                        )
                    } else {
                        ScriptInspectionResult(
                            ok = false,
                            error = json.optString("error", "Unknown inspection error"),
                            logs = logs
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                resetWebView()
                ScriptInspectionResult(ok = false, error = "Script inspection timed out.")
            } catch (e: Exception) {
                Log.e(TAG, "Inspection error", e)
                ScriptInspectionResult(ok = false, error = e.localizedMessage ?: "Script inspection failed.")
            } finally {
                pendingInspections.remove(requestId)
            }
        }
    }

    suspend fun render(request: RenderRequest): RenderResult {
        return renderMutex.withLock {
            val requestId = UUID.randomUUID().toString()
            val deferred = CompletableDeferred<RawRenderPayload>()
            val pending = PendingRender(deferred)
            pendingRenders[requestId] = pending

            try {
                ensureInitialized()
                val payload = JSONObject().apply {
                    put("requestId", requestId)
                    put("sourceCode", request.sourceCode)
                    put("width", request.width)
                    put("height", request.height)
                    put("seed", request.seed)
                    put("params", ParameterSchemaParser.toParamsJsonObject(request.params))
                    put("format", request.format)
                    put("quality", request.quality.toDouble())
                    put("transparent", request.transparent)
                }.toString()

                val quotedPayload = JSONObject.quote(payload)
                withContext(Dispatchers.Main) {
                    webView?.evaluateJavascript("window.__seedscapeRender($quotedPayload);", null)
                }

                val rawResult = withTimeout(request.timeoutMs) { deferred.await() }
                withContext(Dispatchers.Default) {
                    when (rawResult) {
                        is RawRenderPayload.Ok -> {
                            val bytes = Base64.decode(rawResult.base64, Base64.DEFAULT)
                            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bitmap != null) {
                                RenderResult.Success(
                                    bitmap = bitmap,
                                    encodedBytes = bytes,
                                    mimeType = rawResult.mimeType,
                                    renderMs = rawResult.renderMs,
                                    logs = rawResult.logs
                                )
                            } else {
                                RenderResult.Failure("Failed to decode rendered image bytes.", logs = rawResult.logs)
                            }
                        }
                        is RawRenderPayload.Err -> {
                            RenderResult.Failure(
                                error = rawResult.error,
                                stack = rawResult.stack,
                                logs = rawResult.logs
                            )
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Render timed out after ${request.timeoutMs}ms for ${request.scriptId}")
                resetWebView()
                RenderResult.Failure("Render timed out (${request.timeoutMs / 1000}s limit). Reduce complexity or check loops.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                Log.e(TAG, "OOM during render ${request.width}x${request.height}", e)
                resetWebView()
                RenderResult.Failure("Insufficient memory for ${request.width}×${request.height}. Try a lower resolution.")
            } catch (e: Exception) {
                Log.e(TAG, "Render error", e)
                RenderResult.Failure(e.localizedMessage ?: "Unexpected rendering error.")
            } finally {
                pendingRenders.remove(requestId)
            }
        }
    }

    private fun parseLogs(arr: JSONArray?): List<ConsoleLogEntry> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ConsoleLogEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                ConsoleLogEntry(
                    level = obj.optString("level", "INFO"),
                    message = obj.optString("message", "")
                )
            )
        }
        return list
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onRendererReady(@Suppress("UNUSED_PARAMETER") status: String) {
            readyDeferred.complete(Unit)
        }

        @JavascriptInterface
        fun onInspectResult(jsonString: String) {
            try {
                val id = JSONObject(jsonString).optString("requestId")
                pendingInspections[id]?.complete(jsonString)
            } catch (e: Exception) {
                Log.e(TAG, "Malformed inspect result", e)
            }
        }

        @JavascriptInterface
        fun onRenderStart(jsonString: String) {
            try {
                val obj = JSONObject(jsonString)
                val id = obj.optString("requestId")
                val pending = pendingRenders[id] ?: return
                pending.width = obj.optInt("width", 0)
                pending.height = obj.optInt("height", 0)
                pending.mimeType = obj.optString("mimeType", "image/png")
                pending.totalChunks = obj.optInt("totalChunks", 1)
                pending.renderMs = obj.optLong("renderMs", 0L)
                pending.logs = parseLogs(obj.optJSONArray("logs"))
            } catch (e: Exception) {
                Log.e(TAG, "Malformed onRenderStart", e)
            }
        }

        @JavascriptInterface
        fun onRenderChunk(packet: String) {
            val firstSep = packet.indexOf('|')
            if (firstSep <= 0) return
            val secondSep = packet.indexOf('|', firstSep + 1)
            if (secondSep <= firstSep) return
            val id = packet.substring(0, firstSep)
            val idx = packet.substring(firstSep + 1, secondSep).toIntOrNull() ?: return
            val data = packet.substring(secondSep + 1)
            pendingRenders[id]?.chunks?.put(idx, data)
        }

        @JavascriptInterface
        fun onRenderComplete(jsonString: String) {
            try {
                val id = JSONObject(jsonString).optString("requestId")
                val pending = pendingRenders[id] ?: return
                val sb = StringBuilder()
                for (i in 0 until pending.totalChunks) {
                    sb.append(pending.chunks[i].orEmpty())
                }
                pending.deferred.complete(
                    RawRenderPayload.Ok(
                        base64 = sb.toString(),
                        mimeType = pending.mimeType,
                        renderMs = pending.renderMs,
                        logs = pending.logs
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Malformed onRenderComplete", e)
            }
        }

        @JavascriptInterface
        fun onRenderError(jsonString: String) {
            try {
                val obj = JSONObject(jsonString)
                val id = obj.optString("requestId")
                val pending = pendingRenders[id] ?: return
                pending.deferred.complete(
                    RawRenderPayload.Err(
                        error = obj.optString("error", "Render error"),
                        stack = obj.optString("stack", ""),
                        logs = parseLogs(obj.optJSONArray("logs"))
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Malformed onRenderError", e)
            }
        }
    }
}
