package com.poruasathi.app.ui.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.poruasathi.app.R
import com.poruasathi.app.data.local.QuizAttemptEntity
import com.poruasathi.app.data.local.WeakTopicEntity
import com.poruasathi.app.data.repo.StudyRepository
import com.poruasathi.app.domain.model.QuizQuestion
import com.poruasathi.app.domain.model.RateLimitStatus
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.components.CitationChips
import com.poruasathi.app.ui.components.OfflineBanner
import com.poruasathi.app.ui.components.RateLimitBanner
import com.poruasathi.app.ui.components.SubjectChipRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QuizViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    val rateLimitStatus: StateFlow<RateLimitStatus> = repository.rateLimitStatus
    val weakTopics: StateFlow<List<WeakTopicEntity>> = repository.observeWeakTopics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val attempts: StateFlow<List<QuizAttemptEntity>> = repository.observeQuizAttempts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _questions = MutableStateFlow<List<QuizQuestion>>(emptyList())
    val questions: StateFlow<List<QuizQuestion>> = _questions.asStateFlow()

    private val _score = MutableStateFlow<Int?>(null)
    val score: StateFlow<Int?> = _score.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun generate(subject: Subject, chapter: String, isBengali: Boolean) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            _score.value = null
            val res = repository.generateQuiz(subject, chapter.takeIf { it.isNotBlank() }, isBengali)
            res.onSuccess { _questions.value = it }
                .onFailure { _error.value = it.message }
            _loading.value = false
        }
    }

    fun submit(subject: Subject, chapter: String, answers: Map<Int, Int>) {
        val qs = _questions.value
        if (qs.isEmpty()) return
        viewModelScope.launch {
            _score.value = repository.saveQuizResult(subject.id, chapter, qs, answers)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    initialSubject: Subject,
    isOnline: Boolean,
    isBengali: Boolean,
    onBack: () -> Unit,
    viewModel: QuizViewModel = hiltViewModel()
) {
    val questions by viewModel.questions.collectAsStateWithLifecycle()
    val score by viewModel.score.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val weakTopics by viewModel.weakTopics.collectAsStateWithLifecycle()
    val rateLimit by viewModel.rateLimitStatus.collectAsStateWithLifecycle()

    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var chapter by remember { mutableStateOf("") }
    val selectedAnswers = remember(questions) { mutableStateMapOf<Int, Int>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.quiz_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { OfflineBanner(visible = !isOnline) }
            item { RateLimitBanner(status = rateLimit) }
            item {
                SubjectChipRow(
                    selectedSubject = subject,
                    onSelect = { if (it != null) subject = it }
                )
            }
            item {
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text(stringResource(R.string.chapter_filter_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            item {
                Button(
                    onClick = { viewModel.generate(subject, chapter, isBengali) },
                    enabled = isOnline && !loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.quiz_generate))
                    }
                }
            }

            if (error != null) {
                item {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            if (score != null) {
                val totalMcq = questions.count { it.type.equals("MCQ", ignoreCase = true) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Text(
                            text = stringResource(R.string.quiz_score, score ?: 0, totalMcq),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            itemsIndexed(questions) { index, q ->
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
                            text = "${index + 1}. ${q.question}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (q.type.equals("MCQ", ignoreCase = true)) {
                            q.options.forEachIndexed { optIdx, option ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    RadioButton(
                                        selected = selectedAnswers[index] == optIdx,
                                        onClick = { if (score == null) selectedAnswers[index] = optIdx }
                                    )
                                    Text(option, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.quiz_short_answer),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (score != null) {
                            if (q.modelAnswer.isNotBlank()) {
                                Text(q.modelAnswer, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (q.explanation.isNotBlank()) {
                                Text(
                                    "${stringResource(R.string.quiz_explanation)} ${q.explanation}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            CitationChips(citations = q.citations, isBengali = isBengali)
                        }
                    }
                }
            }

            if (questions.isNotEmpty() && score == null) {
                item {
                    Button(
                        onClick = { viewModel.submit(subject, chapter, selectedAnswers) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(stringResource(R.string.quiz_submit))
                    }
                }
            }

            if (weakTopics.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                stringResource(R.string.quiz_weak_topics),
                                style = MaterialTheme.typography.titleMedium
                            )
                            weakTopics.forEach { wt ->
                                Text("• ${wt.topic} (${wt.missCount}x)", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
