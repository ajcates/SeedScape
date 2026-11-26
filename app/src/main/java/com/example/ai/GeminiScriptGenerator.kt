package com.example.ai

import android.util.Log
import com.example.engine.model.RenderEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedScriptPayload(
    val sourceCode: String,
    val summary: String,
    val recommendedSeed: String
)

sealed interface AiScriptOutcome {
    data class Success(val payload: GeneratedScriptPayload) : AiScriptOutcome
    data class Error(val message: String) : AiScriptOutcome
}

/**
 * Gemini-powered JavaScript wallpaper script generator & refiner using Firebase AI Logic.
 * Strictly lazy model initialization, structured JSON responseSchema, and 60s coroutine timeout.
 */
class GeminiScriptGenerator {

    companion object {
        private const val TAG = "GeminiScriptGen"
        private const val MODEL_NAME = "gemini-3.8-flash"

        private val SYSTEM_INSTRUCTIONS = """
            You are an expert generative artist and creative coder building JavaScript wallpaper plugins for Seedscape (Android).
            Generate complete, visually striking, high-craft static generative wallpaper scripts following the exact Seedscape plugin API:

            export default {
              id: "kebab-case-unique-id",
              version: "1.0.0",
              name: "Short Style Name",
              author: "AI Studio",
              description: "Concise artistic description.",
              category: "Abstract" | "Geometry" | "Organic" | "Retro" | "Mathematical" | "Isometric",
              tags: ["tag1", "tag2", "tag3"],
              engine: "canvas2d" | "p5",
              supportsTransparency: false,
              parameters: [
                // Include 6 to 10 meaningful parameters across logical groups (Composition, Colors, Style, Transform).
                // Supported types: slider, range ([min,max]), integer, decimal, boolean, color ("#RRGGBB"),
                // palette (["#RRGGBB", ...]), gradient ([{pos:0,color:"#..."},{pos:1,color:"#..."}]),
                // select (options:[{value,label}]), segmented, angle (0..360), position ({x,y}), vector ({x,y}), text.
              ],
              presets: [
                { name: "Preset 1", seed: "seed-101", params: { ... } },
                { name: "Preset 2", seed: "seed-202", params: { ... } }
              ],
              render({ ctx, width, height, params, seed, random, noise, utils, transparent }) {
                // For engine: "p5", use render({ p, width, height, params, seed, random, noise, utils, transparent })
              }
            };

            CRITICAL RULES:
            1. ALWAYS use the provided deterministic random() / noise(x, y, z) (or p.random() / p.noise()) — NEVER use Math.random().
            2. Scale all dimensions proportionally to width and height (e.g. const unit = Math.min(width, height) / 1000) so previews and 4K exports produce identical compositions.
            3. Keep render execution fast (under 1.5 seconds on mobile). For pixel loops, step by 2px if width > 900.
            4. NEVER use fetch, XMLHttpRequest, WebSocket, window, document, localStorage, eval, or external URLs.
            5. Available utils: utils.hexToRgb(hex), utils.rgbToHex(r,g,b), utils.rgbaString(hex, a), utils.lerp(a,b,t), utils.clamp(v,min,max), utils.map(v,a,b,c,d), utils.smoothstep(e0,e1,x), utils.lerpColor(h1,h2,t), utils.samplePalette(arr,t), utils.sampleGradient(stops,t).
            6. Produce rich, gallery-worthy artwork with layered depth, atmospheric lighting, and cohesive palettes.
        """.trimIndent()
    }

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "sourceCode" to Schema.string(description = "Complete valid JavaScript ES module starting with 'export default {' with no markdown fences."),
            "summary" to Schema.string(description = "1-2 sentence summary of the visual style and key parameters created."),
            "recommendedSeed" to Schema.string(description = "A creative seed string such as 'liquid-metal-42'.")
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scriptSchema
                temperature = 0.85f
            },
            systemInstruction = content { text(SYSTEM_INSTRUCTIONS) }
        )
    }

    suspend fun generateNewScript(
        userPrompt: String,
        preferredEngine: RenderEngine
    ): AiScriptOutcome {
        val fullPrompt = buildString {
            appendLine("Create a complete Seedscape generative wallpaper script for the following concept:")
            appendLine("\"$userPrompt\"")
            appendLine("Preferred rendering engine: \"${preferredEngine.id}\"")
            appendLine("Return clean, complete, immediately executable JavaScript in the sourceCode field.")
        }
        return invokeModel(fullPrompt)
    }

    suspend fun refineScript(
        currentSourceCode: String,
        modificationInstruction: String
    ): AiScriptOutcome {
        val fullPrompt = buildString {
            appendLine("Modify the following existing Seedscape JavaScript wallpaper script according to the user's request.")
            appendLine("Preserve the script's id and existing working parameters unless the user explicitly asks to change them.")
            appendLine("User modification request: \"$modificationInstruction\"")
            appendLine()
            appendLine("Current script:")
            appendLine(currentSourceCode)
        }
        return invokeModel(fullPrompt)
    }

    private suspend fun invokeModel(prompt: String): AiScriptOutcome {
        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val rawJson = response.text
            if (rawJson.isNullOrBlank()) {
                return AiScriptOutcome.Error("Gemini returned an empty response. Please try again.")
            }
            val json = JSONObject(rawJson)
            val sourceCode = json.optString("sourceCode", "").trim()
            val summary = json.optString("summary", "Generated custom generative style.").trim()
            val seed = json.optString("recommendedSeed", "ai-seed-42").trim().ifBlank { "ai-seed-42" }
            if (sourceCode.isBlank()) {
                AiScriptOutcome.Error("Generated script was empty. Try describing the visual composition in more detail.")
            } else {
                AiScriptOutcome.Success(
                    GeneratedScriptPayload(
                        sourceCode = sourceCode,
                        summary = summary,
                        recommendedSeed = seed
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini generation timed out", e)
            AiScriptOutcome.Error("AI script generation timed out after 60 seconds. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini script generation failed", e)
            AiScriptOutcome.Error(e.localizedMessage ?: "Failed to generate script via Gemini.")
        }
    }
}
