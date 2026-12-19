package com.poruasathi.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.poruasathi.app.R
import com.poruasathi.app.data.local.BookDao
import com.poruasathi.app.data.local.BookPageDao
import com.poruasathi.app.data.local.BookPageEntity
import com.poruasathi.app.data.local.IngestionStatus
import com.poruasathi.app.data.local.PageStatus
import com.poruasathi.app.data.local.TextChunkDao
import com.poruasathi.app.data.local.TextChunkEntity
import com.poruasathi.app.data.pdf.BengaliOcrManager
import com.poruasathi.app.data.pdf.PdfProcessor
import com.poruasathi.app.data.remote.GeminiRepository
import com.poruasathi.app.domain.TextChunker
import com.poruasathi.app.domain.VectorMath
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import java.io.File

/**
 * Resumable WorkManager worker that extracts text (PdfBox) or runs Bengali OCR
 * (PdfRenderer + Tesseract4Android), chunks each page, and embeds chunks in
 * rate-limited batches into Room.
 */
@HiltWorker
class BookIngestionWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val bookDao: BookDao,
    private val bookPageDao: BookPageDao,
    private val textChunkDao: TextChunkDao,
    private val pdfProcessor: PdfProcessor,
    private val ocrManager: BengaliOcrManager,
    private val geminiRepository: GeminiRepository,
    private val textChunker: TextChunker
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val bookId = inputData.getLong(KEY_BOOK_ID, -1L)
        if (bookId <= 0L) return Result.failure()

        val book = bookDao.getById(bookId) ?: return Result.failure()
        val pdfFile = File(book.localPdfPath)
        if (!pdfFile.exists()) {
            bookDao.updateStatus(bookId, IngestionStatus.FAILED, "PDF file not found.")
            return Result.failure()
        }

        createNotificationChannel()
        setForeground(createForegroundInfo(book.title, 0, 1))
        bookDao.updateStatus(bookId, IngestionStatus.RUNNING, null)

        return try {
            val totalPages = if (book.totalPages > 0) book.totalPages else pdfProcessor.getPageCount(pdfFile)
            var currentChapter = book.defaultChapter.ifBlank { "অধ্যায় ১" }

            // Phase 1: Extract & chunk pages that are not yet CHUNKED or EMBEDDED
            for (pageNum in 1..totalPages) {
                if (isStopped) {
                    bookDao.updateStatus(bookId, IngestionStatus.PAUSED, null)
                    return Result.retry()
                }
                val existing = bookPageDao.getPage(bookId, pageNum)
                if (existing?.status == PageStatus.EMBEDDED || existing?.status == PageStatus.CHUNKED) {
                    if (existing.chapter.isNotBlank()) currentChapter = existing.chapter
                    continue
                }

                setForeground(createForegroundInfo(book.title, pageNum, totalPages))

                val rawText = pdfProcessor.extractSelectableText(pdfFile, pageNum)
                var usedOcr = false
                val finalText = if (textChunker.needsOcr(rawText)) {
                    if (!ocrManager.isBengaliDataAvailable()) {
                        // Try downloading once automatically
                        val dl = ocrManager.downloadBengaliTrainedData()
                        if (dl.isFailure) {
                            bookDao.updateStatus(
                                bookId,
                                IngestionStatus.PAUSED,
                                "Bengali OCR data (ben.traineddata) required for scanned page $pageNum."
                            )
                            return Result.failure()
                        }
                    }
                    usedOcr = true
                    val bitmap = pdfProcessor.renderPageToBitmap(pdfFile, pageNum)
                    try {
                        ocrManager.recognizeBitmap(bitmap).getOrElse { "" }
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    rawText
                }

                currentChapter = textChunker.detectChapterHeading(finalText, currentChapter)
                val drafts = textChunker.chunkPage(
                    subjectId = book.subjectId,
                    bookName = book.title,
                    chapter = currentChapter,
                    pageNumber = pageNum,
                    rawText = finalText
                )

                textChunkDao.deleteByBookAndPage(bookId, pageNum)
                if (drafts.isNotEmpty()) {
                    textChunkDao.insertAll(
                        drafts.map { d ->
                            TextChunkEntity(
                                bookId = bookId,
                                subjectId = d.subjectId,
                                bookName = d.bookName,
                                chapter = d.chapter,
                                pageNumber = d.pageNumber,
                                chunkIndex = d.chunkIndex,
                                content = d.content,
                                tokenEstimate = d.tokenEstimate
                            )
                        }
                    )
                }

                bookPageDao.upsert(
                    BookPageEntity(
                        id = existing?.id ?: 0L,
                        bookId = bookId,
                        pageNumber = pageNum,
                        chapter = currentChapter,
                        usedOcr = usedOcr,
                        status = PageStatus.CHUNKED
                    )
                )

                val chunkCount = textChunkDao.countByBook(bookId)
                bookDao.updateProgress(bookId, pageNum, totalPages, chunkCount)
            }

            // Phase 2: Batch-embed any chunks whose embedding is still NULL (resumable!)
            val pendingChunks = textChunkDao.getUnembeddedChunks(bookId)
            val batches = pendingChunks.chunked(EMBED_BATCH_SIZE)
            var doneChunks = 0
            for (batch in batches) {
                if (isStopped) {
                    bookDao.updateStatus(bookId, IngestionStatus.PAUSED, null)
                    return Result.retry()
                }
                setForeground(
                    createForegroundInfo(
                        book.title,
                        doneChunks.coerceAtLeast(1),
                        pendingChunks.size.coerceAtLeast(1),
                        embeddingStage = true
                    )
                )

                val embedResult = geminiRepository.batchEmbedDocuments(batch.map { it.content })
                val vectors = embedResult.getOrElse { err ->
                    bookDao.updateStatus(bookId, IngestionStatus.PAUSED, err.message)
                    return Result.retry()
                }

                batch.forEachIndexed { idx, chunk ->
                    val vec = vectors.getOrNull(idx) ?: return@forEachIndexed
                    val normalized = VectorMath.normalize(vec)
                    textChunkDao.updateEmbedding(chunk.id, VectorMath.toByteArray(normalized))
                }
                doneChunks += batch.size
                // Respect Gemini free-tier RPM/TPM limits
                delay(THROTTLE_DELAY_MS)
            }

            // Mark all pages embedded
            for (pageNum in 1..totalPages) {
                bookPageDao.updateStatus(bookId, pageNum, PageStatus.EMBEDDED)
            }
            val finalChunks = textChunkDao.countByBook(bookId)
            bookDao.updateProgress(bookId, totalPages, totalPages, finalChunks)
            bookDao.updateStatus(bookId, IngestionStatus.COMPLETED, null)
            Result.success()
        } catch (e: Exception) {
            bookDao.updateStatus(bookId, IngestionStatus.FAILED, e.message ?: "Ingestion error")
            Result.failure()
        }
    }

    private fun createNotificationChannel() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_ingestion),
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)
    }

    private fun createForegroundInfo(
        bookTitle: String,
        current: Int,
        total: Int,
        embeddingStage: Boolean = false
    ): ForegroundInfo {
        val stageText = if (embeddingStage) {
            "Embedding $current / $total"
        } else {
            context.getString(R.string.library_pages_progress, current, total)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(R.string.notif_ingestion_title))
            .setContentText("$bookTitle • $stageText")
            .setProgress(total.coerceAtLeast(1), current.coerceIn(0, total.coerceAtLeast(1)), false)
            .setOngoing(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_BOOK_ID = "book_id"
        private const val CHANNEL_ID = "porua_sathi_ingestion"
        private const val NOTIFICATION_ID = 1001
        private const val EMBED_BATCH_SIZE = 12
        private const val THROTTLE_DELAY_MS = 1_200L
    }
}
