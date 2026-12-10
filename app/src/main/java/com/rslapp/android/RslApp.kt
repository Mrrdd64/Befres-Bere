package com.rslapp.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rslapp.core.aiapi.AiClient
import com.rslapp.core.aiapi.AiProvider
import com.rslapp.feature.ai.AiChatScreen
import com.rslapp.feature.ai.AiModuleScreen
import com.rslapp.feature.home.HomeScreen
import com.rslapp.feature.settings.SettingsScreen
import com.rslapp.feature.updates.UpdatesScreen

private enum class Destination(val title: String, val symbol: String) {
    HOME("خانه", "⌂"), AI("هوش مصنوعی", "✧"), UPDATES("به‌روزرسانی", "↻"), SETTINGS("تنظیمات", "⚙")
}

@Composable
fun RslApp(
    themeMode: String, onThemeModeChange: (String) -> Unit,
    aiClient: AiClient, aiProviders: List<AiProvider>,
    onAiProvidersChanged: (List<AiProvider>) -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        var selected by rememberSaveable { mutableStateOf(Destination.HOME) }
        Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(selected == destination, { selected = destination },
                        icon = { Text(destination.symbol, style = MaterialTheme.typography.titleLarge) },
                        label = { Text(destination.title, style = MaterialTheme.typography.labelMedium) })
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 22.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("RSLAPP", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text("فضای کاری هوشمند شما", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("R", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                when (selected) {
                    Destination.HOME -> HomeScreen()
                    Destination.AI -> AiModuleScreen(aiProviders, onAiProvidersChanged) {
                        AiChatScreen(aiClient, aiProviders)
                    }
                    Destination.UPDATES -> UpdatesScreen()
                    Destination.SETTINGS -> SettingsScreen(themeMode, onThemeModeChange)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
