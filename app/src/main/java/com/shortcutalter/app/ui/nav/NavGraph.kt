package com.shortcutalter.app.ui.nav

import android.content.Intent
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.layoutId
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.app.R
import com.shortcutalter.app.di.AppContainer
import com.shortcutalter.app.ui.detail.ShortcutDetailScreen
import com.shortcutalter.app.ui.detail.ShortcutDetailViewModel
import com.shortcutalter.app.ui.editor.EditorScreen
import com.shortcutalter.app.ui.editor.EditorViewModel
import com.shortcutalter.app.ui.home.HomeScreen
import com.shortcutalter.app.ui.library.LibraryScreen
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.app.ui.messages.MessagesScreen
import com.shortcutalter.app.ui.messages.MessagesViewModel
import com.shortcutalter.app.ui.more.MoreScreen
import com.shortcutalter.app.ui.onboarding.OnboardingScreen
import com.shortcutalter.app.ui.picker.ActionPickerScreen
import com.shortcutalter.app.ui.settings.SettingsScreen
import com.shortcutalter.app.ui.settings.SettingsViewModel
import com.shortcutalter.app.ui.voice.VoiceCommandsCatalogScreen
import com.shortcutalter.app.ui.widgets.WidgetsScreen
import com.shortcutalter.app.ui.glasswidgets.GlassWidgetGalleryScreen
import com.shortcutalter.app.ui.store.StoreScreen
import com.shortcutalter.app.widget.VoiceRunActivity
import kotlinx.coroutines.launch

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LIBRARY = "library"
    const val MORE = "more"
    const val EDITOR = "editor/{id}"
    const val PICKER = "editor/{id}/picker"
    const val DETAIL = "detail/{id}"
    const val WIDGETS = "widgets"
    const val GLASS_WIDGETS = "glass_widgets"
    const val STORE = "store"
    const val WALLPAPERS = "wallpapers"
    const val MESSAGES = "messages"
    const val SETTINGS = "settings"
    const val VOICE_COMMANDS_CATALOG = "voice_commands_catalog"
    const val AUTOMATIONS = "automations"
    const val ISLAND = "island"

    /** One nav destination that hosts all bottom tabs (see [TabsHost]). */
    const val TABS = "tabs"
    fun editor(id: String) = "editor/$id"
    fun picker(id: String) = "editor/$id/picker"
    fun detail(id: String) = "detail/$id"

    /** The three permanent bottom-nav destinations (UI Redesign Phase ب,
     * docs/UI_REDESIGN_PLAN.md) — every other route (editor, picker, settings...) is
     * reached by drilling in from one of these, so the nav bar hides there instead. */
    val topLevel = setOf(HOME, LIBRARY, STORE, GLASS_WIDGETS, WALLPAPERS, MORE)
}

@Composable
fun ShortcutAlterNavGraph(container: AppContainer, navController: NavHostController = rememberNavController(), openTab: String? = null) {
    val context = LocalContext.current
    // Every shortcut saved from the editor without voice phrases (built by hand, or an AI
    // draft whose reply left them out) gets them filled in the background.
    val fillVoicePhrases: (Shortcut) -> Unit = { saved ->
        container.voicePhraseGenerator.fillInBackground(
            saved.id,
            saved.actions.mapNotNull { container.actionRegistry.definition(it.type)?.title },
        )
    }
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(
            container.repository,
            container.runner,
            container.shortcutExporter,
            container.documentImporter,
            container.timeTriggerRepository,
            container.timeTriggerScheduler,
            container.chargerEventStore,
            container.bootTriggerStore,
            container.wifiTriggerStore,
            container.permissionGate,
            { shortcutId -> container.pendingNfcRegistration = shortcutId },
            container.backupManager,
            container.bluetoothEventStore,
            container.airplaneModeTriggerStore,
            container.shakeTriggerStore,
            { container.startShakeService() },
            { container.stopShakeService() },
            container.quickRunStore,
            { container.postQuickRunNotification() },
            { container.cancelQuickRunNotification() },
            container.aiShortcutGenerator,
            container.recentRunsStore,
        ),
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // The bottom tabs are not separate nav destinations: switching tabs only changes this
    // value, and each visited tab stays composed (see TabsHost), so going back to a tab
    // doesn't rebuild its whole screen (widget previews, store grid, shortcut list).
    var selectedTab by rememberSaveable { mutableStateOf(Routes.HOME) }
    val selectTab: (String) -> Unit = { route ->
        selectedTab = route
        if (navController.currentBackStackEntry?.destination?.route != Routes.TABS) {
            navController.popBackStack(Routes.TABS, inclusive = false)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (currentRoute == Routes.TABS) {
                GlassNavBar(
                    items = listOf(
                        GlassNavItem(Routes.HOME, Icons.Default.Home, stringResource(R.string.nav_home)),
                        GlassNavItem(Routes.LIBRARY, Icons.Default.Bolt, stringResource(R.string.nav_shortcuts)),
                        GlassNavItem(Routes.STORE, Icons.Default.Storefront, stringResource(R.string.nav_store)),
                        GlassNavItem(Routes.GLASS_WIDGETS, Icons.Default.Widgets, stringResource(R.string.nav_widgets)),
                        GlassNavItem(Routes.WALLPAPERS, Icons.Default.Wallpaper, stringResource(R.string.nav_wallpapers)),
                        GlassNavItem(Routes.MORE, Icons.Default.MoreHoriz, stringResource(R.string.nav_more)),
                    ),
                    selectedRoute = selectedTab,
                    onSelect = selectTab,
                )
            }
        },
    ) { bottomPadding ->
        val startDestination = remember { if (container.onboardingStore.completed) Routes.TABS else Routes.ONBOARDING }
        androidx.compose.runtime.LaunchedEffect(openTab) {
            if (openTab != null && openTab in Routes.topLevel && container.onboardingStore.completed) {
                selectTab(openTab)
            }
        }
        NavHost(
            navController,
            startDestination = startDestination,
            modifier = Modifier.padding(bottomPadding).consumeWindowInsets(bottomPadding),
            // Tab switches don't go through the NavHost at all; drill-in screens use a
            // short fade instead of the default 700 ms one.
            enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) },
            exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
            popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) },
            popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onStart = {
                        container.onboardingStore.completed = true
                        selectedTab = Routes.HOME
                        navController.navigate(Routes.TABS) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    },
                )
            }

            composable(Routes.TABS) {
                TabsHost(
                    selected = selectedTab,
                    onBackToHome = { selectedTab = Routes.HOME },
                ) { tab ->
                    when (tab) {
                        Routes.HOME -> {
                            HomeScreen(
                                viewModel = libraryViewModel,
                                onOpenVoice = { context.startActivity(Intent(context, VoiceRunActivity::class.java)) },
                                onSeeAllShortcuts = { selectTab(Routes.LIBRARY) },
                                onOpenGlassWidgets = { selectTab(Routes.GLASS_WIDGETS) },
                                onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                                onOpenAutomations = { navController.navigate(Routes.AUTOMATIONS) },
                            )
                        }

                        Routes.LIBRARY -> {
                            LibraryScreen(
                                viewModel = libraryViewModel,
                                onCreate = { blank ->
                                    // Not yet saved; the editor persists it on first Save.
                                    navController.navigate(Routes.editor(blank.id))
                                },
                                onCreateWithAi = { draft ->
                                    // Also not yet saved — same shape as onCreate, but the editor
                                    // route needs the generated actions too, not just a fresh id.
                                    container.pendingAiDraft = draft
                                    navController.navigate(Routes.editor(draft.id))
                                },
                                onEdit = { id -> navController.navigate(Routes.editor(id)) },
                                onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                                onOpenWidgets = { navController.navigate(Routes.WIDGETS) },
                                onOpenMessages = { navController.navigate(Routes.MESSAGES) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            )
                        }

                        Routes.STORE -> {
                            StoreScreen(
                                repository = container.repository,
                                registry = container.actionRegistry,
                                onOpenEditor = { id -> navController.navigate(Routes.editor(id)) },
                            )
                        }
                        Routes.GLASS_WIDGETS -> {
                            GlassWidgetGalleryScreen()
                        }
                        Routes.WALLPAPERS -> {
                            com.shortcutalter.app.ui.wallpapers.WallpapersScreen()
                        }

                        Routes.MORE -> {
                            MoreScreen(
                                onOpenAutomations = { navController.navigate(Routes.AUTOMATIONS) },
                                onOpenGlassWidgets = { selectTab(Routes.GLASS_WIDGETS) },
                                onOpenWidgets = { navController.navigate(Routes.WIDGETS) },
                                onOpenMessages = { navController.navigate(Routes.MESSAGES) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            )
                        }
                    }
                }
            }

            composable(Routes.AUTOMATIONS) {
                com.shortcutalter.app.ui.automation.AutomationsScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.MESSAGES) {
                val messagesViewModel: MessagesViewModel = viewModel(
                    factory = MessagesViewModel.Factory(
                        container.notificationRuleRepository,
                        container.repository,
                        container.isNotificationAccessEnabled,
                        container.openNotificationAccessSettings,
                    ),
                )
                MessagesScreen(viewModel = messagesViewModel, onBack = { navController.popBackStack() })
            }

            composable(Routes.WIDGETS) {
                WidgetsScreen(
                    controller = container.widgetHostController,
                    store = container.hostedWidgetStore,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Routes.SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(
                        container.appContext,
                        container.floatingButtonStore,
                        container.voiceBorderStore,
                        container.shakeTriggerStore,
                        container.quickRunStore,
                        container.ttsStore,
                        container.headsetButtonStore,
                        container.ensureOverlayPermission,
                        { container.startFloatingButton() },
                        { container.stopFloatingButton() },
                        { container.startHeadsetButtonService() },
                        { container.stopHeadsetButtonService() },
                        container.isRingerAccessEnabled,
                        container.openRingerAccessSettings,
                        container.aiSettingsStore,
                        container.voiceLanguageStore,
                        container.themeStore,
                        container.emergencySettingsStore,
                        container.permissionGate,
                    ),
                )
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenVoiceCommandsCatalog = { navController.navigate(Routes.VOICE_COMMANDS_CATALOG) },
                    onOpenIsland = { navController.navigate(Routes.ISLAND) },
                )
            }

            composable(Routes.ISLAND) {
                com.shortcutalter.app.ui.settings.IslandSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenWallpapers = { selectTab(Routes.WALLPAPERS) },
                    ensureOverlay = container.ensureOverlayPermission,
                    openNotificationAccess = container.openNotificationAccessSettings,
                )
            }

            composable(Routes.VOICE_COMMANDS_CATALOG) {
                VoiceCommandsCatalogScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.DETAIL) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id").orEmpty()
                val detailViewModel: ShortcutDetailViewModel = viewModel(
                    factory = ShortcutDetailViewModel.Factory(
                        container.repository, container.actionRegistry, container.runner, container.shortcutExporter, id,
                        container.voicePhraseGenerator,
                    ),
                )
                ShortcutDetailScreen(
                    viewModel = detailViewModel,
                    onBack = { navController.popBackStack() },
                    onEdit = { editId -> navController.navigate(Routes.editor(editId)) },
                )
            }

            composable(Routes.EDITOR) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id").orEmpty()
                // Read before `blank` below consumes pendingAiDraft: an AI draft gets the
                // review/report banner (Play's AI-generated content policy).
                val aiGenerated = rememberSaveable(id) { container.pendingAiDraft?.id == id }
                val blank = remember(id) {
                    container.pendingAiDraft?.takeIf { it.id == id }?.also { container.pendingAiDraft = null }
                        ?: libraryViewModel.createBlank().copy(id = id)
                }
                val editorViewModel: EditorViewModel = viewModel(
                    factory = EditorViewModel.Factory(container.repository, container.actionRegistry, container.runner, id, blank, fillVoicePhrases),
                )
                EditorScreen(
                    viewModel = editorViewModel,
                    onOpenPicker = { navController.navigate(Routes.picker(id)) },
                    onBack = { navController.popBackStack() },
                    aiGenerated = aiGenerated,
                )
            }

            composable(Routes.PICKER) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id").orEmpty()
                // Re-fetch the same EditorViewModel instance via the parent back-stack entry so the pick lands on it.
                val parentEntry = remember(backStackEntry) { navController.getBackStackEntry(Routes.editor(id)) }
                val editorViewModel: EditorViewModel = viewModel(
                    parentEntry,
                    factory = EditorViewModel.Factory(container.repository, container.actionRegistry, container.runner, id, libraryViewModel.createBlank().copy(id = id), fillVoicePhrases),
                )
                val recentTypes by container.recentActionsStore.recentTypes.collectAsStateWithLifecycle(initialValue = emptyList())
                val scope = rememberCoroutineScope()
                ActionPickerScreen(
                    registry = container.actionRegistry,
                    recentTypes = recentTypes,
                    onPick = { action ->
                        editorViewModel.addAction(action.type)
                        scope.launch { container.recentActionsStore.recordUsed(action.type) }
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

/**
 * Hosts the bottom tabs inside one nav destination. A tab is composed the first time it's
 * opened and then stays composed while you switch between tabs; only the selected one is
 * measured, placed and drawn, so hidden tabs cost nothing per frame but come back
 * instantly with their scroll position, loaded images and widget previews intact.
 * Coming back from a drill-in screen recomposes only the selected tab; the others are
 * rebuilt the next time they're opened.
 */
@Composable
private fun TabsHost(selected: String, onBackToHome: () -> Unit, content: @Composable (String) -> Unit) {
    val visited = remember { mutableStateListOf<String>() }
    if (selected !in visited) visited.add(selected)
    // Tabs whose screen has been composed. A newly opened tab shows nothing for one frame
    // (the tap and the tab bar respond at once), then builds and fades in, so the build
    // happens under the fade instead of as a frozen tap.
    val ready = remember { mutableStateListOf<String>() }
    val alpha = remember { androidx.compose.animation.core.Animatable(0f) }
    var fadingTab by remember { mutableStateOf<String?>(null) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val lift = with(density) { 10.dp.toPx() }
    androidx.compose.runtime.LaunchedEffect(selected) {
        alpha.snapTo(0f)
        fadingTab = selected
        if (selected !in ready) {
            androidx.compose.runtime.withFrameNanos { }
            ready.add(selected)
            androidx.compose.runtime.withFrameNanos { }
        }
        alpha.animateTo(1f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    androidx.activity.compose.BackHandler(enabled = selected != Routes.HOME, onBack = onBackToHome)
    val stateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    androidx.compose.ui.layout.Layout(
        content = {
            // The first time a tab opens, a skeleton of its layout shows at once (outside the
            // fade) while the real screen is built, then the screen fades in over it.
            if (selected !in ready) {
                androidx.compose.foundation.layout.Box(Modifier.layoutId(LOADING_ID)) {
                    com.shortcutalter.app.ui.theme.TabSkeleton(grid = selected == Routes.STORE || selected == Routes.GLASS_WIDGETS || selected == Routes.WALLPAPERS)
                }
            }
            visited.forEach { tab ->
                androidx.compose.runtime.key(tab) {
                    androidx.compose.foundation.layout.Box(Modifier.layoutId(tab)) {
                        if (tab in ready) stateHolder.SaveableStateProvider(tab) { content(tab) }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val placeable = measurables.firstOrNull { it.layoutId == selected }?.measure(constraints)
        val loading = measurables.firstOrNull { it.layoutId == LOADING_ID }?.measure(constraints)
        layout(constraints.maxWidth, constraints.maxHeight) {
            loading?.place(0, 0)
            placeable?.placeWithLayer(0, 0) {
                val a = if (fadingTab == selected) alpha.value else 0f
                this.alpha = a
                translationY = (1f - a) * lift
            }
        }
    }
}

private const val LOADING_ID = "__tab_loading"
