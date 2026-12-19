package com.poruasathi.app.data.repo

import com.poruasathi.app.data.local.BookDao
import com.poruasathi.app.data.local.BookEntity
import com.poruasathi.app.data.local.DoubtMessageDao
import com.poruasathi.app.data.local.DoubtMessageEntity
import com.poruasathi.app.data.local.FlashcardDao
import com.poruasathi.app.data.local.FlashcardEntity
import com.poruasathi.app.data.local.QuizAttemptEntity
import com.poruasathi.app.data.local.QuizDao
import com.poruasathi.app.data.local.StudyTaskDao
import com.poruasathi.app.data.local.StudyTaskEntity
import com.poruasathi.app.data.local.TextChunkDao
import com.poruasathi.app.data.local.WeakTopicEntity
import com.poruasathi.app.data.remote.GeminiRepository
import com.poruasathi.app.domain.CitationFormatter
import com.poruasathi.app.domain.PromptBuilder
import com.poruasathi.app.domain.Sm2Scheduler
import com.poruasathi.app.domain.StudyPlanGenerator
import com.poruasathi.app.domain.VectorMath
import com.poruasathi.app.domain.model.Citation
import com.poruasathi.app.domain.model.DoubtAnswer
import com.poruasathi.app.domain.model.GeneratedSummary
import com.poruasathi.app.domain.model.IndexedChunk
import com.poruasathi.app.domain.model.QuizQuestion
import com.poruasathi.app.domain.model.RateLimitStatus
import com.poruasathi.app.domain.model.RetrievedChunk
import com.poruasathi.app.domain.model.Subject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyRepository @Inject constructor(
    private val bookDao: BookDao,
    private val textChunkDao: TextChunkDao,
    private val flashcardDao: FlashcardDao,
    private val quizDao: QuizDao,
    private val studyTaskDao: StudyTaskDao,
    private val doubtMessageDao: DoubtMessageDao,
    private val geminiRepository: GeminiRepository,
    private val json: Json
) {
    val rateLimitStatus: StateFlow<RateLimitStatus> = geminiRepository.rateLimitStatus

    fun observeBooks(): Flow<List<BookEntity>> = bookDao.observeAll()
    fun observeBookCount(): Flow<Int> = bookDao.observeCount()
    fun observeChapters(subjectId: String): Flow<List<String>> = textChunkDao.observeChapters(subjectId)
    fun observeFlashcards(): Flow<List<FlashcardEntity>> = flashcardDao.observeAll()
    fun observeDueFlashcards(): Flow<List<FlashcardEntity>> =
        flashcardDao.observeDue(System.currentTimeMillis())
    fun observeDueFlashcardCount(): Flow<Int> =
        flashcardDao.observeDueCount(System.currentTimeMillis())
    fun observeQuizAttempts(): Flow<List<QuizAttemptEntity>> = quizDao.observeAttempts()
    fun observeWeakTopics(): Flow<List<WeakTopicEntity>> = quizDao.observeWeakTopics()
    fun observeStudyTasks(): Flow<List<StudyTaskEntity>> = studyTaskDao.observeAll()
    fun observeDoubtMessages(): Flow<List<DoubtMessageEntity>> = doubtMessageDao.observeAll()

    suspend fun deleteBook(book: BookEntity) {
        runCatching { File(book.localPdfPath).delete() }
        bookDao.deleteById(book.id)
    }

    suspend fun retrieveChunks(
        query: String,
        subjectId: String? = null,
        chapter: String? = null,
        topK: Int = 5,
        minScore: Float = 0.25f
    ): Result<List<RetrievedChunk>> {
        val candidatesEntities = when {
            !subjectId.isNullOrBlank() && !chapter.isNullOrBlank() ->
                textChunkDao.getEmbeddedBySubjectAndChapter(subjectId, chapter)
            !subjectId.isNullOrBlank() ->
                textChunkDao.getEmbeddedBySubject(subjectId)
            else ->
                textChunkDao.getAllEmbedded()
        }
        if (candidatesEntities.isEmpty()) {
            return Result.success(emptyList())
        }

        val queryEmbeddingResult = geminiRepository.embedQuery(query)
        val queryVec = queryEmbeddingResult.getOrElse { return Result.failure(it) }

        val indexed = candidatesEntities.mapNotNull { entity ->
            val blob = entity.embedding ?: return@mapNotNull null
            val vec = VectorMath.toFloatArray(blob)
            if (vec.isEmpty()) return@mapNotNull null
            IndexedChunk(
                chunkId = entity.id,
                bookId = entity.bookId,
                subjectId = entity.subjectId,
                bookName = entity.bookName,
                chapter = entity.chapter,
                pageNumber = entity.pageNumber,
                content = entity.content,
                embedding = vec
            )
        }
        return Result.success(VectorMath.topK(queryVec, indexed, k = topK, minScore = minScore))
    }

    suspend fun askDoubt(
        question: String,
        subjectId: String?,
        noContextMessage: String
    ): Result<DoubtAnswer> {
        doubtMessageDao.insert(
            DoubtMessageEntity(
                subjectId = subjectId,
                role = "user",
                content = question
            )
        )

        val retrievedResult = retrieveChunks(
            query = question,
            subjectId = subjectId,
            topK = 5,
            minScore = 0.25f
        )
        val retrieved = retrievedResult.getOrElse { return Result.failure(it) }

        if (retrieved.isEmpty()) {
            val answer = DoubtAnswer(
                answerText = noContextMessage,
                citations = emptyList(),
                grounded = false
            )
            doubtMessageDao.insert(
                DoubtMessageEntity(
                    subjectId = subjectId,
                    role = "assistant",
                    content = answer.answerText,
                    citationsJson = "[]",
                    grounded = false
                )
            )
            return Result.success(answer)
        }

        val prompt = PromptBuilder.buildDoubtPrompt(question, retrieved)
        val responseResult = geminiRepository.generateText(
            prompt = prompt,
            systemPrompt = PromptBuilder.STRICT_SYSTEM_PROMPT,
            temperature = 0.2f
        )
        val answerText = responseResult.getOrElse { return Result.failure(it) }
        val citations = CitationFormatter.deduplicate(retrieved.map { it.citation })

        doubtMessageDao.insert(
            DoubtMessageEntity(
                subjectId = subjectId,
                role = "assistant",
                content = answerText,
                citationsJson = json.encodeToString(citations),
                grounded = true
            )
        )

        return Result.success(
            DoubtAnswer(
                answerText = answerText,
                citations = citations,
                grounded = true
            )
        )
    }

    suspend fun clearDoubtHistory() = doubtMessageDao.clearAll()

    suspend fun generateChapterSummary(
        subject: Subject,
        chapter: String?,
        isBengali: Boolean,
        noContextMessage: String
    ): Result<GeneratedSummary> {
        val query = if (!chapter.isNullOrBlank()) {
            "${subject.bengaliName} ${subject.englishName} $chapter important concepts"
        } else {
            "${subject.bengaliName} ${subject.englishName} main topics summary"
        }
        val retrieved = retrieveChunks(
            query = query,
            subjectId = subject.id,
            chapter = chapter?.takeIf { it.isNotBlank() },
            topK = 8,
            minScore = 0.1f
        ).getOrElse { return Result.failure(it) }

        if (retrieved.isEmpty()) {
            return Result.success(
                GeneratedSummary(
                    summaryText = noContextMessage,
                    keyTerms = emptyList(),
                    citations = emptyList()
                )
            )
        }

        val prompt = PromptBuilder.buildSummaryPrompt(
            subjectName = if (isBengali) subject.bengaliName else subject.englishName,
            chapterName = chapter,
            chunks = retrieved,
            isBengali = isBengali
        )
        val raw = geminiRepository.generateText(
            prompt = prompt,
            systemPrompt = PromptBuilder.STRICT_SYSTEM_PROMPT,
            temperature = 0.25f
        ).getOrElse { return Result.failure(it) }

        val summaryPart = raw.substringAfter("SUMMARY:", raw).substringBefore("KEY_TERMS:").trim()
        val keyTermsPart = if (raw.contains("KEY_TERMS:")) {
            raw.substringAfter("KEY_TERMS:").lines()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .filter { it.isNotBlank() }
        } else {
            emptyList()
        }

        return Result.success(
            GeneratedSummary(
                summaryText = summaryPart,
                keyTerms = keyTermsPart,
                citations = CitationFormatter.deduplicate(retrieved.map { it.citation })
            )
        )
    }

    suspend fun generateQuiz(
        subject: Subject,
        chapter: String?,
        isBengali: Boolean
    ): Result<List<QuizQuestion>> {
        val query = if (!chapter.isNullOrBlank()) {
            "${subject.bengaliName} ${subject.englishName} $chapter quiz questions"
        } else {
            "${subject.bengaliName} ${subject.englishName} important definitions facts"
        }
        val retrieved = retrieveChunks(
            query = query,
            subjectId = subject.id,
            chapter = chapter?.takeIf { it.isNotBlank() },
            topK = 6,
            minScore = 0.1f
        ).getOrElse { return Result.failure(it) }

        if (retrieved.isEmpty()) {
            return Result.success(emptyList())
        }

        val prompt = PromptBuilder.buildQuizPrompt(
            subjectName = if (isBengali) subject.bengaliName else subject.englishName,
            chapterName = chapter,
            chunks = retrieved,
            isBengali = isBengali
        )
        val rawJson = geminiRepository.generateText(
            prompt = prompt,
            systemPrompt = PromptBuilder.STRICT_SYSTEM_PROMPT,
            temperature = 0.3f,
            jsonMode = true
        ).getOrElse { return Result.failure(it) }

        val cleaned = rawJson
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        return runCatching {
            json.decodeFromString<List<QuizQuestion>>(cleaned)
        }
    }

    suspend fun saveQuizResult(
        subjectId: String,
        chapter: String,
        questions: List<QuizQuestion>,
        selectedAnswers: Map<Int, Int>
    ): Int {
        var score = 0
        val mcqQuestions = questions.filter { it.type.equals("MCQ", ignoreCase = true) }
        questions.forEachIndexed { index, q ->
            if (q.type.equals("MCQ", ignoreCase = true)) {
                val chosen = selectedAnswers[index]
                if (chosen == q.correctIndex) {
                    score++
                } else if (q.topic.isNotBlank()) {
                    val existing = quizDao.findWeakTopic(subjectId, q.topic)
                    if (existing != null) {
                        quizDao.upsertWeakTopic(
                            existing.copy(
                                missCount = existing.missCount + 1,
                                lastMissedAt = System.currentTimeMillis()
                            )
                        )
                    } else {
                        quizDao.upsertWeakTopic(
                            WeakTopicEntity(
                                subjectId = subjectId,
                                topic = q.topic
                            )
                        )
                    }
                }
            }
        }
        quizDao.insertAttempt(
            QuizAttemptEntity(
                subjectId = subjectId,
                chapter = chapter,
                score = score,
                totalQuestions = mcqQuestions.size,
                questionsJson = json.encodeToString(questions)
            )
        )
        return score
    }

    suspend fun addFlashcard(subjectId: String, chapter: String, front: String, back: String) {
        flashcardDao.insert(
            FlashcardEntity(
                subjectId = subjectId,
                chapter = chapter.trim(),
                front = front.trim(),
                back = back.trim(),
                nextReviewAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun reviewFlashcard(card: FlashcardEntity, quality: Int) {
        val next = Sm2Scheduler.review(
            currentRepetitions = card.repetitions,
            currentIntervalDays = card.intervalDays,
            currentEaseFactor = card.easeFactor,
            quality = quality
        )
        flashcardDao.update(
            card.copy(
                repetitions = next.repetitions,
                intervalDays = next.intervalDays,
                easeFactor = next.easeFactor,
                nextReviewAt = next.nextReviewAtMillis
            )
        )
    }

    suspend fun deleteFlashcard(cardId: Long) = flashcardDao.deleteById(cardId)

    suspend fun generateStudySchedule(examDateIso: String, subjectIds: List<String>) {
        val drafts = StudyPlanGenerator.generateDailySchedule(
            examDateIso = examDateIso,
            subjects = subjectIds
        )
        if (drafts.isEmpty()) return
        studyTaskDao.clearAll()
        studyTaskDao.insertAll(
            drafts.map {
                StudyTaskEntity(
                    subjectId = it.subjectId,
                    topic = it.topic,
                    scheduledDate = it.scheduledDate,
                    durationMinutes = it.durationMinutes
                )
            }
        )
    }

    suspend fun toggleStudyTask(taskId: Long, completed: Boolean) =
        studyTaskDao.setCompleted(taskId, completed)

    fun parseCitations(citationsJson: String): List<Citation> {
        return runCatching { json.decodeFromString<List<Citation>>(citationsJson) }
            .getOrDefault(emptyList())
    }
}
