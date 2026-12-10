package com.rslapp.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rslapp.core.aiapi.AiClient
import com.rslapp.core.aiapi.AiProvider
import com.rslapp.feature.ai.AiChatScreen
import com.rslapp.feature.ai.AiModuleScreen
import com.rslapp.feature.home.HomeScreen
import com.rslapp.feature.settings.SettingsScreen
import com.rslapp.feature.updates.UpdateConfig
import com.rslapp.feature.updates.UpdatesScreen
import kotlinx.coroutines.launch

private enum class Destination(val title: String, val symbol: String) {
    HOME("خانه", "⌂"),
    AI("هوش مصنوعی", "✦"),
    UPDATES("به‌روزرسانی", "↻"),
    SETTINGS("تنظیمات", "⚙")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RslApp(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    aiClient: AiClient,
    aiProviders: List<AiProvider>,
    onAiProvidersChanged: (List<AiProvider>) -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        var selected by rememberSaveable { mutableStateOf(Destination.HOME) }
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val updateConfig = remember {
            UpdateConfig(
                owner = BuildConfig.UPDATE_GITHUB_OWNER,
                repository = BuildConfig.UPDATE_GITHUB_REPOSITORY,
                productName = BuildConfig.PRODUCT_NAME,
                channel = BuildConfig.UPDATE_CHANNEL
            )
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = true,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(304.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    drawerShape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(46.dp),
                                shape = RoundedCornerShape(15.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("R", color = MaterialTheme.colorScheme.onPrimary,
                                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(BuildConfig.PRODUCT_NAME, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold)
                                Text("فضای کاری هوشمند", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("منوی اصلی", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Destination.entries.forEach { destination ->
                            NavigationDrawerItem(
                                label = { Text(destination.title, fontWeight = if (selected == destination) FontWeight.SemiBold else FontWeight.Normal) },
                                icon = { Text(destination.symbol, style = MaterialTheme.typography.titleMedium) },
                                selected = selected == destination,
                                onClick = {
                                    selected = destination
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Text("نسخه ${BuildConfig.VERSION_NAME}", modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(BuildConfig.PRODUCT_NAME, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold)
                                Text(selected.title, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Text("☰", style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface)
                            }
                        },
                        actions = {
                            Surface(
                                modifier = Modifier.padding(end = 16.dp).size(38.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("R", color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                }
            ) { padding ->
                Box(
                    Modifier.fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 20.dp)
                ) {
                    when (selected) {
                        Destination.HOME -> HomeScreen(
                            onOpenAi = { selected = Destination.AI },
                            onOpenUpdates = { selected = Destination.UPDATES },
                            onOpenSettings = { selected = Destination.SETTINGS }
                        )
                        Destination.AI -> AiModuleScreen(aiProviders, onAiProvidersChanged) {
                            AiChatScreen(aiClient, aiProviders)
                        }
                        Destination.UPDATES -> UpdatesScreen(updateConfig)
                        Destination.SETTINGS -> SettingsScreen(themeMode, onThemeModeChange)
                    }
                }
            }
        }
    }
}
