package com.poruasathi.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.poruasathi.app.data.prefs.ApiKeyStore
import com.poruasathi.app.data.prefs.AppPreferences
import com.poruasathi.app.data.prefs.UserSettings
import com.poruasathi.app.data.remote.NetworkMonitor
import com.poruasathi.app.ui.navigation.PoruaSathiNavHost
import com.poruasathi.app.ui.theme.PoruaSathiTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var apiKeyStore: ApiKeyStore
    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val hasKey by apiKeyStore.hasKeyFlow.collectAsStateWithLifecycle()
            val settings by appPreferences.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
            val isOnline by networkMonitor.isOnlineFlow.collectAsStateWithLifecycle(initialValue = true)

            LaunchedEffect(settings.languageCode) {
                val target = LocaleListCompat.forLanguageTags(settings.languageCode)
                if (AppCompatDelegate.getApplicationLocales() != target) {
                    AppCompatDelegate.setApplicationLocales(target)
                }
            }

            PoruaSathiTheme {
                PoruaSathiNavHost(
                    hasApiKey = hasKey,
                    isOnline = isOnline,
                    isBengali = settings.isBengali
                )
            }
        }
    }
}
