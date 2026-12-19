package com.poruasathi.app.ui.library

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.poruasathi.app.R
import com.poruasathi.app.data.local.BookDao
import com.poruasathi.app.data.local.BookEntity
import com.poruasathi.app.data.local.IngestionStatus
import com.poruasathi.app.data.pdf.BengaliOcrManager
import com.poruasathi.app.data.pdf.PdfProcessor
import com.poruasathi.app.data.repo.StudyRepository
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.components.OfflineBanner
import com.poruasathi.app.worker.BookIngestionWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val pdfProcessor: PdfProcessor,
    private val ocrManager: BengaliOcrManager,
    private val studyRepository: StudyRepository
) : ViewModel() {

    val books: StateFlow<List<BookEntity>> = studyRepository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ocrReady = MutableStateFlow(ocrManager.isBengaliDataAvailable())
    val ocrReady: StateFlow<Boolean> = _ocrReady.asStateFlow()

    private val _ocrProgress = MutableStateFlow<Float?>(null)
    val ocrProgress: StateFlow<Float?> = _ocrProgress.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun addBookAndIngest(uri: Uri, title: String, subject: Subject, defaultChapter: String) {
        viewModelScope.launch {
            val copyResult = pdfProcessor.copyPdfToInternalStorage(uri, title.ifBlank { subject.id })
            val file = copyResult.getOrElse {
                _errorMessage.value = it.message
                return@launch
            }
            val pageCount = runCatching { pdfProcessor.getPageCount(file) }.getOrDefault(0)
            val bookId = bookDao.insert(
                BookEntity(
                    subjectId = subject.id,
                    title = title.ifBlank { subject.bengaliName },
                    defaultChapter = defaultChapter.trim(),
                    localPdfPath = file.absolutePath,
                    totalPages = pageCount,
                    status = IngestionStatus.PENDING
                )
            )
            enqueueIngestion(bookId)
        }
    }

    fun resumeBook(bookId: Long) {
        enqueueIngestion(bookId)
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            studyRepository.deleteBook(book)
        }
    }

    fun downloadOcrData() {
        viewModelScope.launch {
            _ocrProgress.value = 0f
            val res = ocrManager.downloadBengaliTrainedData { p -> _ocrProgress.value = p }
            _ocrProgress.value = null
            if (res.isSuccess) {
                _ocrReady.value = true
            } else {
                _errorMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun enqueueIngestion(bookId: Long) {
        val work = OneTimeWorkRequestBuilder<BookIngestionWorker>()
            .setInputData(Data.Builder().putLong(BookIngestionWorker.KEY_BOOK_ID, bookId).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("ingest_book_$bookId", ExistingWorkPolicy.REPLACE, work)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    isOnline: Boolean,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val ocrReady by viewModel.ocrReady.collectAsStateWithLifecycle()
    val ocrProgress by viewModel.ocrProgress.collectAsStateWithLifecycle()
    val error by viewModel.errorMessage.collectAsStateWithLifecycle()

    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.library_title)) })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.library_add_pdf))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { OfflineBanner(visible = !isOnline) }

            if (!ocrReady) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                stringResource(R.string.ocr_download_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                stringResource(R.string.ocr_download_desc),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (ocrProgress != null) {
                                LinearProgressIndicator(
                                    progress = { ocrProgress ?: 0f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(stringResource(R.string.ocr_downloading))
                            } else {
                                OutlinedButton(onClick = { viewModel.downloadOcrData() }) {
                                    Text(stringResource(R.string.settings_ocr_download))
                                }
                            }
                        }
                    }
                }
            }

            if (error != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = error.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearError() }) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    }
                }
            }

            if (books.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.library_empty),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Button(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                            Text(stringResource(R.string.library_add_pdf))
                        }
                    }
                }
            } else {
                items(books, key = { it.id }) { book ->
                    BookItemCard(
                        book = book,
                        onResume = { viewModel.resumeBook(book.id) },
                        onDelete = { viewModel.deleteBook(book) }
                    )
                }
            }
        }
    }

    pendingUri?.let { uri ->
        AddBookDialog(
            onDismiss = { pendingUri = null },
            onConfirm = { title, subject, chapter ->
                viewModel.addBookAndIngest(uri, title, subject, chapter)
                pendingUri = null
            }
        )
    }
}

@Composable
private fun BookItemCard(
    book: BookEntity,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val subject = Subject.fromId(book.subjectId)
    val progress = if (book.totalPages > 0) {
        (book.processedPages.toFloat() / book.totalPages).coerceIn(0f, 1f)
    } else 0f

    val statusText = when (book.status) {
        IngestionStatus.RUNNING -> stringResource(R.string.library_status_running)
        IngestionStatus.COMPLETED -> stringResource(R.string.library_status_completed)
        IngestionStatus.FAILED -> stringResource(R.string.library_status_failed)
        IngestionStatus.PAUSED -> stringResource(R.string.library_status_paused)
        else -> stringResource(R.string.library_status_pending)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${stringResource(subject.labelRes)} • $statusText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                }
            }

            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    stringResource(R.string.library_pages_progress, book.processedPages, book.totalPages),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    stringResource(R.string.library_chunks_count, book.totalChunks),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (!book.errorMessage.isNullOrBlank()) {
                Text(
                    text = book.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (book.status != IngestionStatus.COMPLETED && book.status != IngestionStatus.RUNNING) {
                OutlinedButton(onClick = onResume) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text(stringResource(R.string.library_resume))
                }
            }
        }
    }
}

@Composable
private fun AddBookDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, subject: Subject, defaultChapter: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf(Subject.LIFE_SCIENCE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_add_pdf)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.library_book_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.library_select_subject), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Subject.entries.forEach { subject ->
                        FilterChip(
                            selected = selectedSubject == subject,
                            onClick = { selectedSubject = subject },
                            label = { Text(stringResource(subject.labelRes)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text(stringResource(R.string.library_default_chapter)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, selectedSubject, chapter) }) {
                Text(stringResource(R.string.library_start_ingest))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
