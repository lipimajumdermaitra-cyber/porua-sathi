package com.poruasathi.app.domain.model

import androidx.annotation.StringRes
import com.poruasathi.app.R
import kotlinx.serialization.Serializable

enum class Subject(
    val id: String,
    @StringRes val labelRes: Int,
    val bengaliName: String,
    val englishName: String
) {
    LIFE_SCIENCE("life_science", R.string.subject_life_science, "জীবন বিজ্ঞান", "Life Science"),
    PHYSICAL_SCIENCE("physical_science", R.string.subject_physical_science, "ভৌত বিজ্ঞান", "Physical Science"),
    MATHEMATICS("mathematics", R.string.subject_math, "গণিত", "Mathematics"),
    BENGALI("bengali", R.string.subject_bengali, "বাংলা", "Bengali"),
    ENGLISH("english", R.string.subject_english, "ইংরেজি", "English"),
    HISTORY("history", R.string.subject_history, "ইতিহাস", "History"),
    GEOGRAPHY("geography", R.string.subject_geography, "ভূগোল", "Geography");

    companion object {
        fun fromId(id: String): Subject = entries.firstOrNull { it.id == id } ?: LIFE_SCIENCE
    }
}

@Serializable
data class Citation(
    val bookName: String,
    val chapter: String,
    val pageNumber: Int
)

data class TextChunkDraft(
    val subjectId: String,
    val bookName: String,
    val chapter: String,
    val pageNumber: Int,
    val chunkIndex: Int,
    val content: String,
    val tokenEstimate: Int
)

data class IndexedChunk(
    val chunkId: Long,
    val bookId: Long,
    val subjectId: String,
    val bookName: String,
    val chapter: String,
    val pageNumber: Int,
    val content: String,
    val embedding: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IndexedChunk) return false
        return chunkId == other.chunkId
    }

    override fun hashCode(): Int = chunkId.hashCode()
}

data class RetrievedChunk(
    val chunk: IndexedChunk,
    val score: Float
) {
    val citation: Citation
        get() = Citation(chunk.bookName, chunk.chapter, chunk.pageNumber)
}

@Serializable
data class QuizQuestion(
    val question: String,
    val type: String = "MCQ", // "MCQ" or "SHORT"
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val modelAnswer: String = "",
    val explanation: String = "",
    val topic: String = "",
    val citations: List<Citation> = emptyList()
)

data class DoubtAnswer(
    val answerText: String,
    val citations: List<Citation>,
    val grounded: Boolean
)

data class GeneratedSummary(
    val summaryText: String,
    val keyTerms: List<String>,
    val citations: List<Citation>
)

sealed interface RateLimitStatus {
    data object Idle : RateLimitStatus
    data class Retrying(val waitSeconds: Int, val attempt: Int) : RateLimitStatus
}
