package dev.geopulse.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.TrackingPulseIndicator
import dev.geopulse.app.ui.screens.dashboard.DashboardScreen
import dev.geopulse.app.ui.screens.history.HistoryScreen
import dev.geopulse.app.ui.screens.integrations.IntegrationsScreen
import dev.geopulse.app.ui.screens.livemap.LiveMapScreen
import dev.geopulse.app.ui.screens.onboarding.OnboardingScreen
import dev.geopulse.app.ui.screens.schedules.SchedulesScreen
import dev.geopulse.app.ui.screens.settings.AboutScreen
import dev.geopulse.app.ui.screens.settings.DiagnosticsScreen
import dev.geopulse.app.ui.screens.settings.PrivacyPermissionsScreen
import dev.geopulse.app.ui.screens.settings.SettingsScreen
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

sealed interface GeoRoute : NavKey {
    val title: String
}

sealed interface TopLevelRoute : GeoRoute {
    @get:DrawableRes val iconRes: Int
}

@Serializable
data object DashboardRoute : TopLevelRoute {
    override val title: String = "GeoPulse"
    override val iconRes: Int = GeoIcons.Dashboard
}

@Serializable
data object MapRoute : TopLevelRoute {
    override val title: String = "Live Map"
    override val iconRes: Int = GeoIcons.Map
}

@Serializable
data object IntegrationsRoute : TopLevelRoute {
    override val title: String = "Integrations"
    override val iconRes: Int = GeoIcons.Integrations
}

@Serializable
data object HistoryRoute : TopLevelRoute {
    override val title: String = "History"
    override val iconRes: Int = GeoIcons.History
}

@Serializable
data object SettingsRoute : TopLevelRoute {
    override val title: String = "Settings"
    override val iconRes: Int = GeoIcons.Settings
}

@Serializable
data object OnboardingRoute : GeoRoute {
    override val title: String = "Welcome"
}

@Serializable
data object SchedulesRoute : GeoRoute {
    override val title: String = "Schedules"
}

@Serializable
data object PrivacyRoute : GeoRoute {
    override val title: String = "Permissions & Privacy"
}

@Serializable
data object DiagnosticsRoute : GeoRoute {
    override val title: String = "Diagnostics"
}

@Serializable
data object AboutRoute : GeoRoute {
    override val title: String = "About GeoPulse"
}

val TOP_LEVEL_ROUTES: List<TopLevelRoute> = listOf(
    DashboardRoute,
    MapRoute,
    IntegrationsRoute,
    HistoryRoute,
    SettingsRoute,
)

class TopLevelBackStack<T : Any>(startKey: T) {
    private val topLevelStacks: LinkedHashMap<T, SnapshotStateList<T>> = linkedMapOf(
        startKey to mutableStateListOf(startKey),
    )

    var topLevelKey by mutableStateOf(startKey)
        private set

    val backStack: SnapshotStateList<T> = mutableStateListOf(startKey)

    private fun updateBackStack() {
        backStack.clear()
        backStack.addAll(topLevelStacks.flatMap { it.value })
    }

    fun addTopLevel(key: T) {
        val existing = topLevelStacks[key]
        if (existing == null) {
            topLevelStacks[key] = mutableStateListOf(key)
        } else {
            topLevelStacks.remove(key)
            topLevelStacks[key] = existing
        }
        topLevelKey = key
        updateBackStack()
    }

    fun add(key: T) {
        topLevelStacks[topLevelKey]?.add(key)
        updateBackStack()
    }

    fun removeLast() {
        val currentStack = topLevelStacks[topLevelKey] ?: return
        val removed = currentStack.removeLastOrNull()
        if (currentStack.isEmpty()) {
            topLevelStacks.remove(removed)
        }
        topLevelKey = topLevelStacks.keys.lastOrNull() ?: return
        updateBackStack()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeoPulseAppShell(
    onboardingCompleted: Boolean,
    trackingStatus: TrackingStatus,
) {
    if (!onboardingCompleted) {
        OnboardingScreen(onFinished = {})
        return
    }

    val topLevelBackStack = remember { TopLevelBackStack<GeoRoute>(DashboardRoute) }
    val currentRoute = topLevelBackStack.backStack.lastOrNull() ?: DashboardRoute
    val isTopLevel = currentRoute is TopLevelRoute
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (currentRoute == DashboardRoute) {
                                TrackingPulseIndicator(
                                    active = trackingStatus == TrackingStatus.TRACKING,
                                    paused = trackingStatus == TrackingStatus.PAUSED,
                                    size = 24.dp,
                                )
                                Spacer(modifier = Modifier.width(GeoSpacing.xs))
                            }
                            Text(
                                text = currentRoute.title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        if (!isTopLevel) {
                            IconButton(
                                onClick = { topLevelBackStack.removeLast() },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                GeoVectorIcon(
                                    resId = GeoIcons.ArrowLeft,
                                    contentDescription = "Navigate back",
                                    size = 20.dp,
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentRoute == DashboardRoute) {
                            IconButton(
                                onClick = { topLevelBackStack.add(PrivacyRoute) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                GeoVectorIcon(
                                    resId = GeoIcons.Privacy,
                                    contentDescription = "Permissions and Privacy",
                                    size = 20.dp,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            }
        },
        bottomBar = {
            if (isTopLevel) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                    ) {
                        TOP_LEVEL_ROUTES.forEach { route ->
                            val selected = route == topLevelBackStack.topLevelKey
                            val label = when (route) {
                                DashboardRoute -> "Home"
                                MapRoute -> "Map"
                                IntegrationsRoute -> "Routes"
                                HistoryRoute -> "History"
                                SettingsRoute -> "Settings"
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { topLevelBackStack.addTopLevel(route) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                icon = {
                                    GeoVectorIcon(
                                        resId = route.iconRes,
                                        contentDescription = label,
                                        size = 22.dp,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val reducedMotion = GeoPulseTheme.reducedMotion
        val layoutDirection = LocalLayoutDirection.current
        val edgeToEdgeBottomTab = isTopLevel &&
            (currentRoute == DashboardRoute || currentRoute == HistoryRoute || currentRoute == SettingsRoute)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = if (edgeToEdgeBottomTab) 0.dp else innerPadding.calculateBottomPadding(),
                ),
        ) {
            NavDisplay(
                backStack = topLevelBackStack.backStack,
                onBack = { topLevelBackStack.removeLast() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn() togetherWith fadeOut()
                    }
                },
                popTransitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn() togetherWith fadeOut()
                    }
                },
                predictivePopTransitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn() togetherWith fadeOut()
                    }
                },
                entryProvider = entryProvider {
                    entry<DashboardRoute> {
                        DashboardScreen(
                            onOpenSchedules = { topLevelBackStack.add(SchedulesRoute) },
                            onOpenIntegrations = { topLevelBackStack.addTopLevel(IntegrationsRoute) },
                            onOpenPrivacy = { topLevelBackStack.add(PrivacyRoute) },
                            onOpenMap = { topLevelBackStack.addTopLevel(MapRoute) },
                            onOpenHistory = { topLevelBackStack.addTopLevel(HistoryRoute) },
                            onShowMessage = showMessage,
                        )
                    }
                    entry<MapRoute> {
                        LiveMapScreen(onShowMessage = showMessage)
                    }
                    entry<IntegrationsRoute> {
                        IntegrationsScreen(onShowMessage = showMessage)
                    }
                    entry<HistoryRoute> {
                        HistoryScreen(
                            onStartTrackingFromEmpty = { topLevelBackStack.addTopLevel(DashboardRoute) },
                            onShowMessage = showMessage,
                        )
                    }
                    entry<SettingsRoute> {
                        SettingsScreen(
                            onOpenSchedules = { topLevelBackStack.add(SchedulesRoute) },
                            onOpenPrivacy = { topLevelBackStack.add(PrivacyRoute) },
                            onOpenDiagnostics = { topLevelBackStack.add(DiagnosticsRoute) },
                            onOpenAbout = { topLevelBackStack.add(AboutRoute) },
                            onShowMessage = showMessage,
                        )
                    }
                    entry<SchedulesRoute> {
                        SchedulesScreen(onShowMessage = showMessage)
                    }
                    entry<PrivacyRoute> {
                        PrivacyPermissionsScreen(onShowMessage = showMessage)
                    }
                    entry<DiagnosticsRoute> {
                        DiagnosticsScreen(onShowMessage = showMessage)
                    }
                    entry<AboutRoute> {
                        AboutScreen()
                    }
                },
            )
        }
    }
}
