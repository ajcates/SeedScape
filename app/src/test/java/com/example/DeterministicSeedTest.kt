package com.example

import com.example.engine.seed.SeedUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicSeedTest {

    @Test
    fun `same seed produces identical deterministic sequence`() {
        val rngA = SeedUtils.DeterministicRandom("bauhaus-88")
        val rngB = SeedUtils.DeterministicRandom("bauhaus-88")

        val seqA = List(25) { rngA.nextDouble() }
        val seqB = List(25) { rngB.nextDouble() }

        assertEquals(seqA, seqB)
        assertTrue(seqA.all { it in 0.0..1.0 })
    }

    @Test
    fun `different seeds produce distinct sequences`() {
        val rngA = SeedUtils.DeterministicRandom("aurora-1001")
        val rngB = SeedUtils.DeterministicRandom("aurora-1002")

        val seqA = List(10) { rngA.nextDouble() }
        val seqB = List(10) { rngB.nextDouble() }

        assertNotEquals(seqA, seqB)
    }

    @Test
    fun `cacheKey is deterministic for identical inputs and sensitive to changes`() {
        val key1 = SeedUtils.cacheKey("minimalist-geometry", "1.0.0", "seed-1", """{"a":1,"b":2}""", 1080, 1920)
        val key2 = SeedUtils.cacheKey("minimalist-geometry", "1.0.0", "seed-1", """{"a":1,"b":2}""", 1080, 1920)
        val keyDifferentSeed = SeedUtils.cacheKey("minimalist-geometry", "1.0.0", "seed-2", """{"a":1,"b":2}""", 1080, 1920)
        val keyDifferentDims = SeedUtils.cacheKey("minimalist-geometry", "1.0.0", "seed-1", """{"a":1,"b":2}""", 2160, 3840)

        assertEquals(key1, key2)
        assertNotEquals(key1, keyDifferentSeed)
        assertNotEquals(key1, keyDifferentDims)
    }
}
