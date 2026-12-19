package com.poruasathi.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores the student's Gemini API key using Android Keystore + EncryptedSharedPreferences.
 * Never logs the key value.
 */
@Singleton
class ApiKeyStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _hasKeyFlow = MutableStateFlow(readKey().isNotBlank())
    val hasKeyFlow: StateFlow<Boolean> = _hasKeyFlow.asStateFlow()

    fun getApiKey(): String = readKey()

    fun hasApiKey(): Boolean = readKey().isNotBlank()

    fun saveApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        prefs.edit().putString(KEY_GEMINI_API, trimmed).apply()
        _hasKeyFlow.value = trimmed.isNotBlank()
    }

    fun deleteApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
        _hasKeyFlow.value = false
    }

    private fun readKey(): String {
        return runCatching { prefs.getString(KEY_GEMINI_API, "").orEmpty() }.getOrDefault("")
    }

    companion object {
        private const val PREFS_FILE = "porua_sathi_secure_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
    }
}
