package com.poruasathi.app.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.poruasathi.app.R
import com.poruasathi.app.data.repo.StudyRepository
import com.poruasathi.app.domain.model.GeneratedSummary
import com.poruasathi.app.domain.model.RateLimitStatus
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.components.CitationChips
import com.poruasathi.app.ui.components.OfflineBanner
import com.poruasathi.app.ui.components.RateLimitBanner
import com.poruasathi.app.ui.components.SubjectChipRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    val rateLimitStatus: StateFlow<RateLimitStatus> = repository.rateLimitStatus

    private val _summary = MutableStateFlow<GeneratedSummary?>(null)
    val summary: StateFlow<GeneratedSummary?> = _summary.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun generate(subject: Subject, chapter: String, isBengali: Boolean, noContextMsg: String) {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            val res = repository.generateChapterSummary(
                subject = subject,
                chapter = chapter.takeIf { it.isNotBlank() },
                isBengali = isBengali,
                noContextMessage = noContextMsg
            )
            res.onSuccess { _summary.value = it }
                .onFailure { _error.value = it.message }
            _loading.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(
    initialSubject: Subject,
    isOnline: Boolean,
    isBengali: Boolean,
    onBack: () -> Unit,
    viewModel: SummaryViewModel = hiltViewModel()
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val rateLimit by viewModel.rateLimitStatus.collectAsStateWithLifecycle()

    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var chapter by remember { mutableStateOf("") }
    val noContextMsg = stringResource(R.string.no_textbook_context)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.summary_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OfflineBanner(visible = !isOnline)
            RateLimitBanner(status = rateLimit)
            SubjectChipRow(
                selectedSubject = subject,
                onSelect = { if (it != null) subject = it }
            )

            OutlinedTextField(
                value = chapter,
                onValueChange = { chapter = it },
                label = { Text(stringResource(R.string.chapter_filter_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Button(
                onClick = { viewModel.generate(subject, chapter, isBengali, noContextMsg) },
                enabled = isOnline && !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.summary_generate))
                }
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            val result = summary
            if (result == null && !loading) {
                Text(
                    text = stringResource(R.string.summary_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else if (result != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(result.summaryText, style = MaterialTheme.typography.bodyLarge)
                        CitationChips(citations = result.citations, isBengali = isBengali)
                    }
                }
                if (result.keyTerms.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                stringResource(R.string.summary_key_terms),
                                style = MaterialTheme.typography.titleMedium
                            )
                            result.keyTerms.forEach { term ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("• $term", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
