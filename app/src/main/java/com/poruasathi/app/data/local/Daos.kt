package com.poruasathi.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE subjectId = :subjectId ORDER BY updatedAt DESC")
    fun observeBySubject(subjectId: String): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getById(bookId: Long): BookEntity?

    @Query("SELECT COUNT(*) FROM books")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Query("UPDATE books SET status = :status, errorMessage = :error, updatedAt = :updatedAt WHERE id = :bookId")
    suspend fun updateStatus(bookId: Long, status: String, error: String? = null, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE books SET processedPages = :processedPages, totalPages = :totalPages, totalChunks = :totalChunks, updatedAt = :updatedAt WHERE id = :bookId")
    suspend fun updateProgress(bookId: Long, processedPages: Int, totalPages: Int, totalChunks: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteById(bookId: Long)
}

@Dao
interface BookPageDao {
    @Query("SELECT * FROM book_pages WHERE bookId = :bookId ORDER BY pageNumber ASC")
    suspend fun getPagesForBook(bookId: Long): List<BookPageEntity>

    @Query("SELECT * FROM book_pages WHERE bookId = :bookId AND pageNumber = :pageNumber LIMIT 1")
    suspend fun getPage(bookId: Long, pageNumber: Int): BookPageEntity?

    @Query("SELECT COUNT(*) FROM book_pages WHERE bookId = :bookId AND status = :status")
    suspend fun countByStatus(bookId: Long, status: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(page: BookPageEntity): Long

    @Query("UPDATE book_pages SET status = :status, errorMessage = :error WHERE bookId = :bookId AND pageNumber = :pageNumber")
    suspend fun updateStatus(bookId: Long, pageNumber: Int, status: String, error: String? = null)
}

@Dao
interface TextChunkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<TextChunkEntity>): List<Long>

    @Query("DELETE FROM text_chunks WHERE bookId = :bookId AND pageNumber = :pageNumber")
    suspend fun deleteByBookAndPage(bookId: Long, pageNumber: Int)

    @Query("SELECT COUNT(*) FROM text_chunks WHERE bookId = :bookId")
    suspend fun countByBook(bookId: Long): Int

    @Query("SELECT * FROM text_chunks WHERE bookId = :bookId AND embedding IS NULL ORDER BY pageNumber ASC, chunkIndex ASC")
    suspend fun getUnembeddedChunks(bookId: Long): List<TextChunkEntity>

    @Query("UPDATE text_chunks SET embedding = :embedding WHERE id = :chunkId")
    suspend fun updateEmbedding(chunkId: Long, embedding: ByteArray)

    @Query("SELECT * FROM text_chunks WHERE embedding IS NOT NULL")
    suspend fun getAllEmbedded(): List<TextChunkEntity>

    @Query("SELECT * FROM text_chunks WHERE subjectId = :subjectId AND embedding IS NOT NULL")
    suspend fun getEmbeddedBySubject(subjectId: String): List<TextChunkEntity>

    @Query("SELECT * FROM text_chunks WHERE subjectId = :subjectId AND chapter = :chapter AND embedding IS NOT NULL")
    suspend fun getEmbeddedBySubjectAndChapter(subjectId: String, chapter: String): List<TextChunkEntity>

    @Query("SELECT DISTINCT chapter FROM text_chunks WHERE subjectId = :subjectId ORDER BY chapter ASC")
    fun observeChapters(subjectId: String): Flow<List<String>>
}

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards ORDER BY nextReviewAt ASC")
    fun observeAll(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE nextReviewAt <= :nowMillis ORDER BY nextReviewAt ASC")
    fun observeDue(nowMillis: Long): Flow<List<FlashcardEntity>>

    @Query("SELECT COUNT(*) FROM flashcards WHERE nextReviewAt <= :nowMillis")
    fun observeDueCount(nowMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: FlashcardEntity): Long

    @Update
    suspend fun update(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :cardId")
    suspend fun deleteById(cardId: Long)
}

@Dao
interface QuizDao {
    @Query("SELECT * FROM quiz_attempts ORDER BY createdAt DESC")
    fun observeAttempts(): Flow<List<QuizAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: QuizAttemptEntity): Long

    @Query("SELECT * FROM weak_topics ORDER BY missCount DESC, lastMissedAt DESC LIMIT 15")
    fun observeWeakTopics(): Flow<List<WeakTopicEntity>>

    @Query("SELECT * FROM weak_topics WHERE subjectId = :subjectId AND topic = :topic LIMIT 1")
    suspend fun findWeakTopic(subjectId: String, topic: String): WeakTopicEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeakTopic(topic: WeakTopicEntity)

    @Query("DELETE FROM weak_topics WHERE id = :id")
    suspend fun deleteWeakTopic(id: Long)
}

@Dao
interface StudyTaskDao {
    @Query("SELECT * FROM study_tasks ORDER BY scheduledDate ASC, id ASC")
    fun observeAll(): Flow<List<StudyTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<StudyTaskEntity>)

    @Query("UPDATE study_tasks SET completed = :completed WHERE id = :taskId")
    suspend fun setCompleted(taskId: Long, completed: Boolean)

    @Query("DELETE FROM study_tasks")
    suspend fun clearAll()
}

@Dao
interface DoubtMessageDao {
    @Query("SELECT * FROM doubt_messages ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<DoubtMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: DoubtMessageEntity): Long

    @Query("DELETE FROM doubt_messages")
    suspend fun clearAll()
}
