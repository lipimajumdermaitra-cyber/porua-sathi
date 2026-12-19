package com.poruasathi.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object IngestionStatus {
    const val PENDING = "PENDING"
    const val RUNNING = "RUNNING"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val PAUSED = "PAUSED"
}

object PageStatus {
    const val PENDING = "PENDING"
    const val TEXT_EXTRACTED = "TEXT_EXTRACTED"
    const val OCR_DONE = "OCR_DONE"
    const val CHUNKED = "CHUNKED"
    const val EMBEDDED = "EMBEDDED"
    const val FAILED = "FAILED"
}

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val title: String,
    val defaultChapter: String = "",
    val localPdfPath: String,
    val totalPages: Int = 0,
    val processedPages: Int = 0,
    val totalChunks: Int = 0,
    val status: String = IngestionStatus.PENDING,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "book_pages",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId", "pageNumber"], unique = true)]
)
data class BookPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val pageNumber: Int,
    val chapter: String,
    val usedOcr: Boolean = false,
    val status: String = PageStatus.PENDING,
    val errorMessage: String? = null
)

@Entity(
    tableName = "text_chunks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["subjectId"]),
        Index(value = ["bookId", "pageNumber"])
    ]
)
data class TextChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val subjectId: String,
    val bookName: String,
    val chapter: String,
    val pageNumber: Int,
    val chunkIndex: Int,
    val content: String,
    val tokenEstimate: Int,
    val embedding: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TextChunkEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val chapter: String = "",
    val front: String,
    val back: String,
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Float = 2.5f,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quiz_attempts")
data class QuizAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val chapter: String = "",
    val score: Int,
    val totalQuestions: Int,
    val questionsJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "weak_topics",
    indices = [Index(value = ["subjectId", "topic"], unique = true)]
)
data class WeakTopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val topic: String,
    val missCount: Int = 1,
    val lastMissedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_tasks")
data class StudyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val topic: String,
    val scheduledDate: String, // YYYY-MM-DD
    val durationMinutes: Int = 45,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "doubt_messages")
data class DoubtMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String?,
    val role: String, // "user" or "assistant"
    val content: String,
    val citationsJson: String = "[]",
    val grounded: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
