package com.poruasathi.app

import com.poruasathi.app.domain.VectorMath
import com.poruasathi.app.domain.model.IndexedChunk
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorMathTest {

    @Test
    fun cosineSimilarity_identicalAndOrthogonalVectors() {
        val a = floatArrayOf(1f, 0f, 0f)
        val b = floatArrayOf(1f, 0f, 0f)
        val c = floatArrayOf(0f, 1f, 0f)
        assertEquals(1f, VectorMath.cosineSimilarity(a, b), 1e-5f)
        assertEquals(0f, VectorMath.cosineSimilarity(a, c), 1e-5f)
    }

    @Test
    fun byteArrayRoundTrip_preservesFloats() {
        val original = floatArrayOf(0.123f, -0.456f, 0.789f, 1.0f, 0.0f)
        val bytes = VectorMath.toByteArray(original)
        val restored = VectorMath.toFloatArray(bytes)
        assertArrayEquals(original, restored, 1e-6f)
    }

    @Test
    fun topK_returnsHighestScoringChunksAboveThreshold() {
        val chunks = listOf(
            IndexedChunk(1, 1, "life_science", "Book", "Ch1", 1, "A", floatArrayOf(1f, 0f)),
            IndexedChunk(2, 1, "life_science", "Book", "Ch1", 2, "B", floatArrayOf(0.8f, 0.6f)),
            IndexedChunk(3, 1, "life_science", "Book", "Ch1", 3, "C", floatArrayOf(0f, 1f))
        )
        val results = VectorMath.topK(
            query = floatArrayOf(1f, 0f),
            candidates = chunks,
            k = 2,
            minScore = 0.25f
        )
        assertEquals(2, results.size)
        assertEquals(1L, results[0].chunk.chunkId)
        assertEquals(2L, results[1].chunk.chunkId)
        assertTrue(results[0].score > results[1].score)
    }
}
