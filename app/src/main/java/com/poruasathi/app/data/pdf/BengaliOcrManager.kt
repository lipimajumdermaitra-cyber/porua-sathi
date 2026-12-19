package com.poruasathi.app.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.googlecode.tesseract.android.TessBaseAPI
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Bengali OCR (Tesseract4Android + on-demand ben.traineddata).
 * ML Kit is intentionally NOT used because it lacks Bengali script support.
 */
@Singleton
class BengaliOcrManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val tessBaseDir: File
        get() = File(context.filesDir, "tesseract").apply { mkdirs() }

    private val tessDataDir: File
        get() = File(tessBaseDir, "tessdata").apply { mkdirs() }

    private val benTrainedDataFile: File
        get() = File(tessDataDir, "ben.traineddata")

    fun isBengaliDataAvailable(): Boolean {
        return benTrainedDataFile.exists() && benTrainedDataFile.length() > MIN_TRAINEDDATA_BYTES
    }

    suspend fun downloadBengaliTrainedData(
        onProgress: (Float) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(BEN_TESSDATA_FAST_URL).build()
            val response = okHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                throw IllegalStateException("Download failed (HTTP ${response.code})")
            }
            val body = response.body ?: throw IllegalStateException("Empty download body")
            val total = body.contentLength()
            val tempFile = File(tessDataDir, "ben.traineddata.tmp")
            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    var downloaded = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress((downloaded.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (tempFile.length() < MIN_TRAINEDDATA_BYTES) {
                tempFile.delete()
                throw IllegalStateException("Downloaded ben.traineddata looks incomplete.")
            }
            if (benTrainedDataFile.exists()) benTrainedDataFile.delete()
            if (!tempFile.renameTo(benTrainedDataFile)) {
                throw IllegalStateException("Could not save ben.traineddata")
            }
            onProgress(1f)
            benTrainedDataFile
        }
    }

    suspend fun importTrainedDataFromUri(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open selected OCR file.")
            val tempFile = File(tessDataDir, "ben.traineddata.tmp")
            input.use { src ->
                FileOutputStream(tempFile).use { dst ->
                    src.copyTo(dst)
                }
            }
            if (tempFile.length() < MIN_TRAINEDDATA_BYTES) {
                tempFile.delete()
                throw IllegalStateException("Selected file does not look like a valid ben.traineddata file.")
            }
            if (benTrainedDataFile.exists()) benTrainedDataFile.delete()
            tempFile.renameTo(benTrainedDataFile)
            benTrainedDataFile
        }
    }

    /**
     * Runs Tesseract OCR with Bengali language data on a single rendered page bitmap.
     */
    suspend fun recognizeBitmap(bitmap: Bitmap): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            if (!isBengaliDataAvailable()) {
                throw IllegalStateException("ben.traineddata is not downloaded yet.")
            }
            val api = TessBaseAPI()
            try {
                val initialized = api.init(tessBaseDir.absolutePath, "ben")
                if (!initialized) {
                    throw IllegalStateException("Failed to initialize Tesseract with Bengali data.")
                }
                api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
                api.setImage(bitmap)
                api.utF8Text.orEmpty()
            } finally {
                api.recycle()
            }
        }
    }

    companion object {
        const val BEN_TESSDATA_FAST_URL =
            "https://github.com/tesseract-ocr/tessdata_fast/raw/main/ben.traineddata"
        private const val MIN_TRAINEDDATA_BYTES = 100_000L
    }
}
