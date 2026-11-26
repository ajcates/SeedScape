package com.example.engine.seed

import java.security.MessageDigest
import kotlin.random.Random

/**
 * Deterministic seed generation and xmur3/mulberry32 PRNG utilities matching the JS sandbox.
 */
object SeedUtils {

    private val adjectives = listOf(
        "aurora", "prism", "nebula", "velvet", "solaris", "kinetic",
        "obsidian", "cobalt", "amber", "lumen", "zenith", "vortex",
        "fractal", "chroma", "mirage", "quasar", "echo", "monolith",
        "zephyr", "halcyon", "synth", "cascade", "aether", "pulse"
    )

    fun generateRandomSeed(): String {
        val word = adjectives[Random.nextInt(adjectives.size)]
        val number = Random.nextInt(1000, 9999)
        return "$word-$number"
    }

    /**
     * Exact Kotlin equivalent of the xmur3 hash used in sandbox.js & p5.min.js.
     */
    fun hashSeedToUInt(seed: String): UInt {
        var h = (1779033703 xor seed.length).toUInt()
        for (ch in seed) {
            h = (h xor ch.code.toUInt()) * 3432918353u
            h = (h shl 13) or (h shr 19)
        }
        h = (h xor (h shr 16)) * 2246822507u
        h = (h xor (h shr 13)) * 3266489909u
        return h xor (h shr 16)
    }

    /**
     * Deterministic Mulberry32 PRNG matching JavaScript sandbox behavior.
     */
    class DeterministicRandom(seed: String) {
        private var state: UInt = hashSeedToUInt(seed)

        fun nextDouble(): Double {
            state += 0x6d2b79f5u
            var t = state
            t = (t xor (t shr 15)) * (t or 1u)
            t = t xor (t + ((t xor (t shr 7)) * (t or 61u)))
            val out = t xor (t shr 14)
            return out.toDouble() / 4294967296.0
        }

        fun nextInt(bound: Int): Int {
            require(bound > 0)
            return (nextDouble() * bound).toInt().coerceIn(0, bound - 1)
        }
    }

    fun cacheKey(
        scriptId: String,
        scriptVersion: String,
        seed: String,
        canonicalParamsJson: String,
        width: Int,
        height: Int
    ): String {
        val raw = "$scriptId|$scriptVersion|$seed|$canonicalParamsJson|${width}x$height"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
