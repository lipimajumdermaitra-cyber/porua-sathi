package com.poruasathi.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.poruasathi.app.R
import com.poruasathi.app.data.pdf.BengaliOcrManager
import com.poruasathi.app.data.prefs.ApiKeyStore
import com.poruasathi.app.data.prefs.AppPreferences
import com.poruasathi.app.data.prefs.UserSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val apiKeyStore: ApiKeyStore,
    private val ocrManager: BengaliOcrManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = appPreferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _ocrReady = MutableStateFlow(ocrManager.isBengaliDataAvailable())
    val ocrReady: StateFlow<Boolean> = _ocrReady.asStateFlow()

    private val _ocrProgress = MutableStateFlow<Float?>(null)
    val ocrProgress: StateFlow<Float?> = _ocrProgress.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setLanguage(code: String) {
        viewModelScope.launch { appPreferences.setLanguage(code) }
    }

    fun updateApiKey(newKey: String) {
        if (newKey.trim().length >= 10) {
            apiKeyStore.saveApiKey(newKey)
            _message.value = "API key updated."
        }
    }

    fun deleteApiKey() {
        apiKeyStore.deleteApiKey()
    }

    fun saveModels(textModel: String, embeddingModel: String) {
        viewModelScope.launch {
            appPreferences.setTextModel(textModel)
            appPreferences.setEmbeddingModel(embeddingModel)
            _message.value = "Models saved."
        }
    }

    fun downloadOcr() {
        viewModelScope.launch {
            _ocrProgress.value = 0f
            val res = ocrManager.downloadBengaliTrainedData { _ocrProgress.value = it }
            _ocrProgress.value = null
            _ocrReady.value = ocrManager.isBengaliDataAvailable()
            _message.value = if (res.isSuccess) "Bengali OCR ready." else res.exceptionOrNull()?.message
        }
    }

    fun importOcr(uri: Uri) {
        viewModelScope.launch {
            val res = ocrManager.importTrainedDataFromUri(uri)
            _ocrReady.value = ocrManager.isBengaliDataAvailable()
            _message.value = if (res.isSuccess) "Bengali OCR imported." else res.exceptionOrNull()?.message
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onKeyDeleted: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ocrReady by viewModel.ocrReady.collectAsStateWithLifecycle()
    val ocrProgress by viewModel.ocrProgress.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var newApiKey by remember { mutableStateOf("") }
    var textModel by remember(settings.textModel) { mutableStateOf(settings.textModel) }
    var embeddingModel by remember(settings.embeddingModel) { mutableStateOf(settings.embeddingModel) }

    val ocrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importOcr(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!message.isNullOrBlank()) {
                Text(
                    text = message.orEmpty(),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.languageCode == "bn",
                            onClick = { viewModel.setLanguage("bn") },
                            label = { Text(stringResource(R.string.settings_bengali)) }
                        )
                        FilterChip(
                            selected = settings.languageCode == "en",
                            onClick = { viewModel.setLanguage("en") },
                            label = { Text(stringResource(R.string.settings_english)) }
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.settings_api_key), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = newApiKey,
                        onValueChange = { newApiKey = it },
                        label = { Text(stringResource(R.string.api_key_placeholder)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.updateApiKey(newApiKey)
                                newApiKey = ""
                            },
                            enabled = newApiKey.trim().length >= 10
                        ) {
                            Text(stringResource(R.string.settings_change_key))
                        }
                        TextButton(
                            onClick = {
                                viewModel.deleteApiKey()
                                onKeyDeleted()
                            }
                        ) {
                            Text(
                                stringResource(R.string.settings_delete_key),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.settings_models), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = textModel,
                        onValueChange = { textModel = it },
                        label = { Text(stringResource(R.string.settings_text_model)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = embeddingModel,
                        onValueChange = { embeddingModel = it },
                        label = { Text(stringResource(R.string.settings_embedding_model)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { viewModel.saveModels(textModel, embeddingModel) }) {
                        Text(stringResource(R.string.save))
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.settings_ocr_section), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (ocrReady) stringResource(R.string.ocr_ready) else stringResource(R.string.settings_ocr_missing),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (ocrProgress != null) {
                        LinearProgressIndicator(
                            progress = { ocrProgress ?: 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.downloadOcr() }) {
                            Text(stringResource(R.string.settings_ocr_download))
                        }
                        OutlinedButton(onClick = { ocrPicker.launch(arrayOf("*/*")) }) {
                            Text(stringResource(R.string.ocr_import))
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_about_desc), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
