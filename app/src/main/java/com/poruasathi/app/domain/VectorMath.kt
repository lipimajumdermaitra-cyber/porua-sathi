package com.poruasathi.app.domain

import com.poruasathi.app.domain.model.IndexedChunk
import com.poruasathi.app.domain.model.RetrievedChunk
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Fast brute-force cosine similarity and ByteArray <-> FloatArray encoding
 * for storing Gemini embeddings as compact Room SQLite BLOBs.
 */
object VectorMath {

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            val av = a[i]
            val bv = b[i]
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        if (normA == 0f || normB == 0f) return 0f
        return dot / (sqrt(normA) * sqrt(normB))
    }

    fun normalize(vector: FloatArray): FloatArray {
        var normSq = 0f
        for (v in vector) normSq += v * v
        val norm = sqrt(normSq)
        if (norm == 0f) return vector
        return FloatArray(vector.size) { i -> vector[i] / norm }
    }

    fun topK(
        query: FloatArray,
        candidates: List<IndexedChunk>,
        k: Int = 5,
        minScore: Float = 0.25f
    ): List<RetrievedChunk> {
        if (query.isEmpty() || candidates.isEmpty() || k <= 0) return emptyList()
        val scored = ArrayList<RetrievedChunk>(candidates.size)
        for (chunk in candidates) {
            val score = cosineSimilarity(query, chunk.embedding)
            if (score >= minScore) {
                scored.add(RetrievedChunk(chunk = chunk, score = score))
            }
        }
        scored.sortByDescending { it.score }
        return if (scored.size > k) scored.subList(0, k) else scored
    }

    fun toByteArray(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in vector) {
            buffer.putFloat(v)
        }
        return buffer.array()
    }

    fun toFloatArray(bytes: ByteArray): FloatArray {
        if (bytes.isEmpty() || bytes.size % 4 != 0) return FloatArray(0)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { buffer.float }
    }
}
