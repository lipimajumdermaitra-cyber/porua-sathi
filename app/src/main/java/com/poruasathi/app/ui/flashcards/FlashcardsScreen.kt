package com.poruasathi.app.ui.flashcards

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.poruasathi.app.data.local.FlashcardEntity
import com.poruasathi.app.data.repo.StudyRepository
import com.poruasathi.app.domain.Sm2Scheduler
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.components.SubjectChipRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FlashcardsViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    val dueCards: StateFlow<List<FlashcardEntity>> = repository.observeDueFlashcards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCards: StateFlow<List<FlashcardEntity>> = repository.observeFlashcards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addCard(subject: Subject, front: String, back: String) {
        if (front.isBlank() || back.isBlank()) return
        viewModelScope.launch {
            repository.addFlashcard(subject.id, "", front, back)
        }
    }

    fun rateCard(card: FlashcardEntity, quality: Int) {
        viewModelScope.launch {
            repository.reviewFlashcard(card, quality)
        }
    }

    fun deleteCard(cardId: Long) {
        viewModelScope.launch { repository.deleteFlashcard(cardId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardsScreen(
    viewModel: FlashcardsViewModel = hiltViewModel()
) {
    val dueCards by viewModel.dueCards.collectAsStateWithLifecycle()
    val allCards by viewModel.allCards.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.flashcards_title)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.flashcards_add))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${stringResource(R.string.flashcards_due_tab)} (${dueCards.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${stringResource(R.string.flashcards_all_tab)} (${allCards.size})") }
                )
            }

            if (selectedTab == 0) {
                val card = dueCards.firstOrNull()
                if (card == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            stringResource(R.string.flashcards_empty),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                } else {
                    ReviewCardPane(
                        card = card,
                        onRate = { q -> viewModel.rateCard(card, q) }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(allCards, key = { it.id }) { card ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(card.front, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        card.back,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteCard(card.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddFlashcardDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { subject, front, back ->
                viewModel.addCard(subject, front, back)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ReviewCardPane(
    card: FlashcardEntity,
    onRate: (Int) -> Unit
) {
    var flipped by remember(card.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp)
                .clickable { flipped = !flipped },
            colors = CardDefaults.cardColors(
                containerColor = if (flipped) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = card.front,
                    style = MaterialTheme.typography.headlineMedium
                )
                if (flipped) {
                    Text(
                        text = card.back,
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    Text(
                        text = stringResource(R.string.flashcards_tap_flip),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (flipped) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { onRate(Sm2Scheduler.QUALITY_AGAIN) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.flashcards_again))
                }
                OutlinedButton(onClick = { onRate(Sm2Scheduler.QUALITY_HARD) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.flashcards_hard))
                }
                Button(onClick = { onRate(Sm2Scheduler.QUALITY_GOOD) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.flashcards_good))
                }
                Button(onClick = { onRate(Sm2Scheduler.QUALITY_EASY) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.flashcards_easy))
                }
            }
        }
    }
}

@Composable
private fun AddFlashcardDialog(
    onDismiss: () -> Unit,
    onAdd: (Subject, String, String) -> Unit
) {
    var subject by remember { mutableStateOf(Subject.LIFE_SCIENCE) }
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flashcards_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubjectChipRow(
                    selectedSubject = subject,
                    onSelect = { if (it != null) subject = it }
                )
                OutlinedTextField(
                    value = front,
                    onValueChange = { front = it },
                    label = { Text(stringResource(R.string.flashcards_front)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = back,
                    onValueChange = { back = it },
                    label = { Text(stringResource(R.string.flashcards_back)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(subject, front, back) },
                enabled = front.isNotBlank() && back.isNotBlank()
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
