package ir.RSL.BefresBere.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import ir.RSL.BefresBere.core.aiapi.AiProvider
import ir.RSL.BefresBere.core.airuntime.AiProfileStore
import ir.RSL.BefresBere.core.airuntime.OpenAiCompatibleClient
import ir.RSL.BefresBere.designsystem.BefresBereTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("befresbere_preferences", MODE_PRIVATE)
        val profileStore = AiProfileStore(this)
        val aiClient = OpenAiCompatibleClient()
        val defaultModules = setOf("home", "ai", "updates", "settings", "koja.bere")
        val previousModules = prefs.getStringSet("enabled_modules", null)?.toSet() ?: defaultModules
        val migrationKey = "koja_bere_v102_migrated"
        val storedModules = if (prefs.getBoolean(migrationKey, false)) previousModules else {
            (previousModules + "koja.bere").also { migrated ->
                prefs.edit().putStringSet("enabled_modules", migrated).putBoolean(migrationKey, true).apply()
            }
        }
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
            BefresBereTheme(darkTheme = darkTheme, primaryColor = primaryColor) {
                BefresBereApp(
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
