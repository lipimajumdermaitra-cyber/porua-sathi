package com.poruasathi.app.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfProcessor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val booksDir: File
        get() = File(context.filesDir, "books").apply { mkdirs() }

    private var pdfBoxInitialized = false

    @Synchronized
    private fun ensurePdfBoxInit() {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(context)
            pdfBoxInitialized = true
        }
    }

    /**
     * Copies a user-picked SAF PDF URI into app-private storage so WorkManager can
     * resume ingestion across app restarts even after temporary URI permissions expire.
     */
    suspend fun copyPdfToInternalStorage(uri: Uri, targetFileName: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = targetFileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                val dest = File(booksDir, "${System.currentTimeMillis()}_$safeName.pdf")
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open selected PDF.")
                input.use { src ->
                    FileOutputStream(dest).use { dst ->
                        src.copyTo(dst)
                    }
                }
                dest
            }
        }

    suspend fun getPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        ensurePdfBoxInit()
        PDDocument.load(pdfFile).use { doc -> doc.numberOfPages }
    }

    /**
     * Extracts selectable text from a 1-based page number using PdfBox-Android.
     */
    suspend fun extractSelectableText(pdfFile: File, pageNumber1Based: Int): String =
        withContext(Dispatchers.IO) {
            ensurePdfBoxInit()
            PDDocument.load(pdfFile).use { doc ->
                val stripper = PDFTextStripper().apply {
                    startPage = pageNumber1Based
                    endPage = pageNumber1Based
                    sortByPosition = true
                }
                stripper.getText(doc).orEmpty()
            }
        }

    /**
     * Renders a 1-based page number to a high-contrast Bitmap suitable for Bengali OCR.
     */
    suspend fun renderPageToBitmap(
        pdfFile: File,
        pageNumber1Based: Int,
        scale: Float = 2.0f
    ): Bitmap = withContext(Dispatchers.IO) {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val index = (pageNumber1Based - 1).coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(index).use { page ->
                    val width = (page.width * scale).toInt().coerceAtMost(2400)
                    val height = (page.height * scale).toInt().coerceAtMost(3200)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    bitmap
                }
            }
        }
    }
}
