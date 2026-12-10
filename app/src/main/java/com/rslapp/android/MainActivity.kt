package com.rslapp.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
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
        val defaultModules = setOf("home", "ai", "updates", "settings")
        val storedModules = prefs.getStringSet("enabled_modules", null)?.toSet() ?: defaultModules
        val primaryColor = Color(android.graphics.Color.parseColor(BuildConfig.BRAND_PRIMARY_COLOR))
        setContent {
            var themeMode by rememberSaveable { mutableStateOf(prefs.getString("theme_mode", "system") ?: "system") }
            var providers by remember { mutableStateOf(profileStore.load()) }
            var enabledModuleIds by remember { mutableStateOf(storedModules + "home") }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            RslAppTheme(darkTheme = darkTheme, primaryColor = primaryColor) {
                RslApp(
                    themeMode = themeMode,
                    onThemeModeChange = { mode -> themeMode = mode; prefs.edit().putString("theme_mode", mode).apply() },
                    aiClient = aiClient,
                    aiProviders = providers,
                    onAiProvidersChanged = { updated -> providers = updated; profileStore.save(updated) },
                    enabledModuleIds = enabledModuleIds,
                    onEnabledModuleIdsChanged = { updated ->
                        enabledModuleIds = updated + "home"
                        prefs.edit().putStringSet("enabled_modules", enabledModuleIds).apply()
                    }
                )
            }
        }
    }
}
