package com.poruasathi.app.ui.doubt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.poruasathi.app.data.local.DoubtMessageEntity
import com.poruasathi.app.data.repo.StudyRepository
import com.poruasathi.app.domain.model.Citation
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
class DoubtViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    val messages: StateFlow<List<DoubtMessageEntity>> = repository.observeDoubtMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rateLimitStatus: StateFlow<RateLimitStatus> = repository.rateLimitStatus

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun send(question: String, subject: Subject?, noContextMessage: String) {
        if (question.isBlank() || _loading.value) return
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            val res = repository.askDoubt(question.trim(), subject?.id, noContextMessage)
            if (res.isFailure) {
                _error.value = res.exceptionOrNull()?.message
            }
            _loading.value = false
        }
    }

    fun clear() {
        viewModelScope.launch { repository.clearDoubtHistory() }
    }

    fun parseCitations(json: String): List<Citation> = repository.parseCitations(json)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoubtScreen(
    initialSubject: Subject?,
    isOnline: Boolean,
    isBengali: Boolean,
    viewModel: DoubtViewModel = hiltViewModel()
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val rateLimit by viewModel.rateLimitStatus.collectAsStateWithLifecycle()

    var selectedSubject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var input by remember { mutableStateOf("") }
    val noContextMsg = stringResource(R.string.no_textbook_context)
    val offlineMsg = stringResource(R.string.internet_needed)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.doubt_title)) },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clear() }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineBanner(visible = !isOnline)
            RateLimitBanner(status = rateLimit)
            SubjectChipRow(
                selectedSubject = selectedSubject,
                onSelect = { selectedSubject = it },
                includeAllOption = true
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Text(
                                text = stringResource(R.string.doubt_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isUser) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (!isUser) {
                                val citations = viewModel.parseCitations(msg.citationsJson)
                                CitationChips(citations = citations, isBengali = isBengali)
                            }
                        }
                    }
                }
                if (loading) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.loading))
                        }
                    }
                }
                if (error != null) {
                    item {
                        Text(
                            text = if (!isOnline) offlineMsg else error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(stringResource(R.string.doubt_hint)) },
                    modifier = Modifier.weight(1f),
                    maxLines = 4
                )
                IconButton(
                    onClick = {
                        if (isOnline) {
                            val q = input
                            input = ""
                            viewModel.send(q, selectedSubject, noContextMsg)
                        }
                    },
                    enabled = input.isNotBlank() && !loading && isOnline
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.doubt_send)
                    )
                }
            }
        }
    }
}
