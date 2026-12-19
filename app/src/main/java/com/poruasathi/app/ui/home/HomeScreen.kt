package com.poruasathi.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.components.OfflineBanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: StudyRepository
) : ViewModel() {
    val bookCount: StateFlow<Int> = repository.observeBookCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val dueCardsCount: StateFlow<Int> = repository.observeDueFlashcardCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    isOnline: Boolean,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDoubt: (Subject?) -> Unit,
    onOpenSummary: (Subject) -> Unit,
    onOpenQuiz: (Subject) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val bookCount by viewModel.bookCount.collectAsStateWithLifecycle()
    val dueCards by viewModel.dueCardsCount.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { OfflineBanner(visible = !isOnline) }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.home_books_count, bookCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.home_due_cards, dueCards),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenLibrary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text(stringResource(R.string.action_add_book))
                    }
                    FilledTonalButton(
                        onClick = { onOpenDoubt(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.QuestionAnswer, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text(stringResource(R.string.action_doubt_solver))
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.home_pick_subject),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            items(Subject.entries) { subject ->
                SubjectCard(
                    subject = subject,
                    onSummary = { onOpenSummary(subject) },
                    onQuiz = { onOpenQuiz(subject) },
                    onAsk = { onOpenDoubt(subject) }
                )
            }
        }
    }
}

@Composable
private fun SubjectCard(
    subject: Subject,
    onSummary: () -> Unit,
    onQuiz: () -> Unit,
    onAsk: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(subject.labelRes),
                    style = MaterialTheme.typography.titleLarge
                )
                if (subject == Subject.LIFE_SCIENCE) {
                    Text(
                        text = "★",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onSummary, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text(stringResource(R.string.action_summary), maxLines = 1)
                }
                OutlinedButton(onClick = onQuiz, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text(stringResource(R.string.action_quiz), maxLines = 1)
                }
                OutlinedButton(onClick = onAsk, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.QuestionAnswer, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text(stringResource(R.string.nav_doubt), maxLines = 1)
                }
            }
        }
    }
}
