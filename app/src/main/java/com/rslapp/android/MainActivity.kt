package com.rslapp.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.rslapp.core.aiapi.AiProviderConfig
import com.rslapp.core.airuntime.AiCredentialStore
import com.rslapp.core.airuntime.OpenAiCompatibleClient
import com.rslapp.designsystem.RslAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("rslapp_preferences", MODE_PRIVATE)
        val credentialStore = AiCredentialStore(this)
        val aiClient = OpenAiCompatibleClient()
        setContent {
            var themeMode by rememberSaveable { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
            var provider by remember {
                mutableStateOf(AiProviderConfig(
                    prefs.getString("ai_provider_name", "OpenAI Compatible") ?: "OpenAI Compatible",
                    prefs.getString("ai_base_url", "https://api.openai.com/v1") ?: "https://api.openai.com/v1",
                    prefs.getString("ai_model_id", "gpt-4o-mini") ?: "gpt-4o-mini"
                ))
            }
            var apiKey by remember { mutableStateOf(credentialStore.readApiKey().orEmpty()) }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            RslAppTheme(darkTheme = darkTheme) {
                RslApp(
                    themeMode = themeMode,
                    onThemeModeChange = { mode -> themeMode = mode; prefs.edit().putString("theme_mode", mode).apply() },
                    aiClient = aiClient, aiProvider = provider, aiApiKey = apiKey,
                    onSaveAiSettings = { config, key ->
                        provider = config; apiKey = key
                        prefs.edit().putString("ai_provider_name", config.name)
                            .putString("ai_base_url", config.baseUrl).putString("ai_model_id", config.modelId).apply()
                        credentialStore.saveApiKey(key)
                    }
                )
            }
        }
    }
}
