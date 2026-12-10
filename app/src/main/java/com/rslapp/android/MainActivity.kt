package com.rslapp.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.rslapp.core.aiapi.AiProvider
import com.rslapp.core.airuntime.AiProfileStore
import com.rslapp.core.airuntime.OpenAiCompatibleClient
import com.rslapp.designsystem.RslAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("rslapp_preferences", MODE_PRIVATE)
        val profileStore = AiProfileStore(this)
        val aiClient = OpenAiCompatibleClient()
        setContent {
            var themeMode by rememberSaveable { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
            var providers by remember { mutableStateOf(profileStore.load()) }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            RslAppTheme(darkTheme = darkTheme) {
                RslApp(
                    themeMode = themeMode,
                    onThemeModeChange = { mode -> themeMode = mode; prefs.edit().putString("theme_mode", mode).apply() },
                    aiClient = aiClient,
                    aiProviders = providers,
                    onAiProvidersChanged = { updated -> providers = updated; profileStore.save(updated) }
                )
            }
        }
    }
}
