package com.rslapp.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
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
import com.rslapp.core.moduleapi.AppModule
import com.rslapp.core.moduleapi.ModuleMetadata
import com.rslapp.core.moduleruntime.ModuleCatalog

private class ShellModule(override val metadata: ModuleMetadata) : AppModule {
    @Composable override fun Content() {}
}

private enum class Destination(val title: String, val symbol: String) {
    HOME("خانه", "⌂"),
    AI("هوش مصنوعی", "✦"),
    UPDATES("به‌روزرسانی", "↻"),
    SETTINGS("تنظیمات", "⚙"),
    MODULES("ماژول‌ها", "▦")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RslApp(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    aiClient: AiClient,
    aiProviders: List<AiProvider>,
    onAiProvidersChanged: (List<AiProvider>) -> Unit,
    enabledModuleIds: Set<String>,
    onEnabledModuleIdsChanged: (Set<String>) -> Unit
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

        val moduleCatalog = remember {
            ModuleCatalog(productModuleOptions.map { option ->
                ShellModule(ModuleMetadata(
                    id = option.id,
                    version = "1.0.0",
                    title = option.title,
                    description = option.description,
                    enabledByDefault = true
                ))
            })
        }
        val safeEnabledIds = remember(enabledModuleIds) {
            (enabledModuleIds intersect productModuleOptions.map { it.id }.toSet()) + "home"
        }
        val resolvedEnabledIds = remember(safeEnabledIds) {
            moduleCatalog.resolveEnabled(safeEnabledIds).map { it.metadata.id }.toSet()
        }
        val visibleDestinations = buildList {
            add(Destination.HOME)
            if ("ai" in resolvedEnabledIds) add(Destination.AI)
            if ("updates" in resolvedEnabledIds) add(Destination.UPDATES)
            if ("settings" in resolvedEnabledIds) add(Destination.SETTINGS)
            add(Destination.MODULES)
        }
        LaunchedEffect(resolvedEnabledIds) {
            val currentId = when (selected) {
                Destination.HOME -> "home"
                Destination.AI -> "ai"
                Destination.UPDATES -> "updates"
                Destination.SETTINGS -> "settings"
                Destination.MODULES -> "modules"
            }
            if (currentId !in resolvedEnabledIds && selected != Destination.MODULES) selected = Destination.HOME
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
                                    Icon(painter = painterResource(com.rslapp.android.R.drawable.ic_rsl_mark),
                                        contentDescription = "RSLAPP", modifier = Modifier.size(32.dp), tint = Color.Unspecified)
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
                        visibleDestinations.forEach { destination ->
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
                                    Icon(painter = painterResource(com.rslapp.android.R.drawable.ic_rsl_mark),
                                        contentDescription = "RSLAPP", modifier = Modifier.size(27.dp), tint = Color.Unspecified)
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
                            onOpenAi = { if ("ai" in resolvedEnabledIds) selected = Destination.AI },
                            onOpenUpdates = { if ("updates" in resolvedEnabledIds) selected = Destination.UPDATES },
                            onOpenSettings = { if ("settings" in resolvedEnabledIds) selected = Destination.SETTINGS },
                            onOpenModules = { selected = Destination.MODULES },
                            showAi = "ai" in resolvedEnabledIds,
                            showUpdates = "updates" in resolvedEnabledIds,
                            showSettings = "settings" in resolvedEnabledIds
                        )
                        Destination.AI -> AiModuleScreen(aiProviders, onAiProvidersChanged, aiClient) {
                            AiChatScreen(aiClient, aiProviders)
                        }
                        Destination.UPDATES -> UpdatesScreen(updateConfig)
                        Destination.SETTINGS -> SettingsScreen(themeMode, onThemeModeChange)
                        Destination.MODULES -> ModuleManagerScreen(enabledModuleIds, onEnabledModuleIdsChanged)
                    }
                }
            }
        }
    }
}
