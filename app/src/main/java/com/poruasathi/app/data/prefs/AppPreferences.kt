package com.poruasathi.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "porua_sathi_settings")

data class UserSettings(
    val languageCode: String = DEFAULT_LANGUAGE,
    val textModel: String = DEFAULT_TEXT_MODEL,
    val embeddingModel: String = DEFAULT_EMBEDDING_MODEL,
    val reminderEnabled: Boolean = false,
    val examDateIso: String = ""
) {
    val isBengali: Boolean get() = languageCode == "bn"

    companion object {
        const val DEFAULT_LANGUAGE = "bn"
        const val DEFAULT_TEXT_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_EMBEDDING_MODEL = "gemini-embedding-001"
        const val DEFAULT_EMBEDDING_DIM = 768
    }
}

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val TEXT_MODEL = stringPreferencesKey("text_model")
        val EMBEDDING_MODEL = stringPreferencesKey("embedding_model")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val EXAM_DATE = stringPreferencesKey("exam_date_iso")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            languageCode = prefs[Keys.LANGUAGE] ?: UserSettings.DEFAULT_LANGUAGE,
            textModel = prefs[Keys.TEXT_MODEL]?.takeIf { it.isNotBlank() }
                ?: UserSettings.DEFAULT_TEXT_MODEL,
            embeddingModel = prefs[Keys.EMBEDDING_MODEL]?.takeIf { it.isNotBlank() }
                ?: UserSettings.DEFAULT_EMBEDDING_MODEL,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            examDateIso = prefs[Keys.EXAM_DATE].orEmpty()
        )
    }

    suspend fun setLanguage(code: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setTextModel(model: String) {
        context.dataStore.edit { it[Keys.TEXT_MODEL] = model.trim() }
    }

    suspend fun setEmbeddingModel(model: String) {
        context.dataStore.edit { it[Keys.EMBEDDING_MODEL] = model.trim() }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDER_ENABLED] = enabled }
    }

    suspend fun setExamDate(isoDate: String) {
        context.dataStore.edit { it[Keys.EXAM_DATE] = isoDate.trim() }
    }
}
