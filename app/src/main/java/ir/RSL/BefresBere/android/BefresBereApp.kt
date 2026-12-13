package ir.RSL.BefresBere.android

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
import ir.RSL.BefresBere.core.aiapi.AiClient
import ir.RSL.BefresBere.core.aiapi.AiProvider
import kotlinx.coroutines.launch
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import ir.RSL.BefresBere.core.integrationapi.IntegrationAction
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import ir.RSL.BefresBere.core.orchestrationapi.*
import ir.RSL.BefresBere.feature.molazem.*
import ir.RSL.BefresBere.feature.chaparkhane.*
import ir.RSL.BefresBere.feature.ajan.*
import ir.RSL.BefresBere.core.moduleapi.AppModule
import ir.RSL.BefresBere.core.moduleapi.ModuleMetadata
import ir.RSL.BefresBere.core.moduleruntime.ModuleCatalog

private class ShellModule(override val metadata: ModuleMetadata) : AppModule {
    @Composable override fun Content() {}
}

private enum class Destination(val title: String, val symbol: String) {
    HOME("خانه", "⌂"),
    AI("هوش مصنوعی", "✦"),
    UPDATES("به‌روزرسانی", "↻"),
    SETTINGS("تنظیمات", "⚙"),
    KOJA_BERE("کجا بره؟", "⇄"),
    MODULES("ماژول‌ها", "▦"),
    MOLAZEM("مُلازِم", "⌘"),
    MOLAZEM_DOGHOLE("دوگوله", "◎"),
    CHAPARKHANE("چاپارخانه", "⇧"),
    AJAN("آژان", "◷")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BefresBereApp(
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
        val context = LocalContext.current
        val automationRepository = remember { SharedPreferencesAutomationRepository(context) }
        val dogholeRepository = remember { ir.RSL.BefresBere.feature.molazem.doghole.SharedPreferencesDogholeRepository(context) }
        val operationMonitor = remember { PersistentOperationMonitor(context) }
        val integrationClient = remember { IntegrationRuntime.get(context) }
        val automationEngine = remember { DefaultAutomationEngine(automationRepository) }
        val dispatchScheduler = remember {
            PersistentDispatchScheduler(context, operationMonitor, DispatchExecutor { request ->
                val result = integrationClient.execute(IntegrationAction(request.connectionId, request.method, request.body))
                DispatchExecutionResult(result.success, result.responseBody, result.error)
            })
        }
        LaunchedEffect(integrationClient) {
            reconcileScheduledAutomations(context, automationRepository)
            AutomationEventProcessor.processPending(context)
            scheduleAutomationEventWork(context)
            integrationClient.observeEvents().collect { event ->
                AutomationEventProcessor.processEvent(context, event)
            }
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
            if ("koja.bere" in resolvedEnabledIds) add(Destination.KOJA_BERE)
            add(Destination.MOLAZEM)
            add(Destination.CHAPARKHANE)
            add(Destination.AJAN)
            add(Destination.MODULES)
        }
        LaunchedEffect(resolvedEnabledIds) {
            val currentId = when (selected) {
                Destination.HOME -> "home"
                Destination.AI -> "ai"
                Destination.UPDATES -> "updates"
                Destination.SETTINGS -> "settings"
                Destination.KOJA_BERE -> "koja.bere"
                Destination.MODULES -> "modules"
                Destination.MOLAZEM -> "molazem"
                Destination.MOLAZEM_DOGHOLE -> "molazem"
                Destination.CHAPARKHANE -> "chaparkhane"
                Destination.AJAN -> "ajan"
            }
            if (currentId !in resolvedEnabledIds && selected !in setOf(Destination.MODULES, Destination.MOLAZEM, Destination.MOLAZEM_DOGHOLE, Destination.CHAPARKHANE, Destination.AJAN)) selected = Destination.HOME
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
                                    Icon(painter = painterResource(ir.RSL.BefresBere.android.R.drawable.ic_befres_mark),
                                        contentDescription = "بفرس بره", modifier = Modifier.size(32.dp), tint = Color.Unspecified)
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
                                    Icon(painter = painterResource(ir.RSL.BefresBere.android.R.drawable.ic_befres_mark),
                                        contentDescription = "بفرس بره", modifier = Modifier.size(27.dp), tint = Color.Unspecified)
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
                        Destination.HOME -> ProductHomeScreen(
                            onOpenAi = { if ("ai" in resolvedEnabledIds) selected = Destination.AI },
                            onOpenUpdates = { if ("updates" in resolvedEnabledIds) selected = Destination.UPDATES },
                            onOpenSettings = { if ("settings" in resolvedEnabledIds) selected = Destination.SETTINGS },
                            onOpenModules = { selected = Destination.MODULES },
                            onOpenKojaBere = { if ("koja.bere" in resolvedEnabledIds) selected = Destination.KOJA_BERE },
                            showAi = "ai" in resolvedEnabledIds,
                            showUpdates = "updates" in resolvedEnabledIds,
                            showSettings = "settings" in resolvedEnabledIds,
                            showKojaBere = "koja.bere" in resolvedEnabledIds
                        )
                        Destination.AI -> ProductAiScreen(aiProviders, onAiProvidersChanged, aiClient) {
                            ProductAiChatScreen(aiClient, aiProviders)
                        }
                        Destination.UPDATES -> ProductUpdatesScreen(BuildConfig.UPDATE_GITHUB_OWNER, BuildConfig.UPDATE_GITHUB_REPOSITORY, BuildConfig.PRODUCT_NAME, BuildConfig.UPDATE_CHANNEL)
                        Destination.SETTINGS -> ProductSettingsScreen(themeMode, onThemeModeChange)
                        Destination.KOJA_BERE -> ProductKojaBereScreen()
                        Destination.MODULES -> ModuleManagerScreen(enabledModuleIds, onEnabledModuleIdsChanged)
                        Destination.MOLAZEM -> MolazemScreen(
                            automationRepository,
                            integrationClient.connections().filter { it.enabled },
                            onAutomationChanged = { id, definition -> scheduleAutomationDefinition(context, id, definition) },
                            onOpenDoghole = { selected = Destination.MOLAZEM_DOGHOLE }
                        )
                        Destination.MOLAZEM_DOGHOLE -> ir.RSL.BefresBere.feature.molazem.doghole.DogholeLibraryScreen(
                            repository = dogholeRepository,
                            onBack = { selected = Destination.MOLAZEM }
                        )
                        Destination.CHAPARKHANE -> ChaparkhaneScreen(dispatchScheduler, onRunDue = { scheduleDispatchWork(context, 0L) })
                        Destination.AJAN -> AjanScreen(operationMonitor)
                    }
                }
            }
        }
    }
}
