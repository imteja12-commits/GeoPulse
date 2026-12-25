package dev.geopulse.app.ui.screens.settings

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.BuildConfig
import dev.geopulse.app.R
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.MapSnapshotProvider
import dev.geopulse.app.domain.model.MapSnapshotStyle
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoDestructiveButton
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoOutlinedTextField
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoSectionHeader
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoSwitchRow
import dev.geopulse.app.ui.components.GeoTextActionButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.permissions.PermissionHelper
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import dev.geopulse.app.ui.theme.MidnightNavy800
import dev.geopulse.app.ui.theme.MidnightNavy900
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onOpenSchedules: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showMapConfigSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    SettingsHubContent(
        uiState = uiState,
        onThemeModeSelected = viewModel::setThemeMode,
        onDynamicColorChanged = viewModel::setDynamicColor,
        onHighAccuracyChanged = viewModel::setHighAccuracy,
        onIncludeBatteryChanged = viewModel::setIncludeBatteryTelemetry,
        onOpenMapSnapshotSettings = { showMapConfigSheet = true },
        onOpenSchedules = onOpenSchedules,
        onOpenPrivacy = onOpenPrivacy,
        onOpenDiagnostics = onOpenDiagnostics,
        onOpenAbout = onOpenAbout,
    )

    if (showMapConfigSheet) {
        MapSnapshotConfigSheet(
            initialConfig = uiState.mapSnapshotConfig,
            disclosureAccepted = uiState.config.prominentDisclosureAccepted,
            onAcceptDisclosure = viewModel::acceptProminentDisclosure,
            onSave = { updated ->
                viewModel.saveMapSnapshotConfig(updated)
                showMapConfigSheet = false
            },
            onDismiss = { showMapConfigSheet = false },
        )
    }
}

@Composable
fun SettingsHubContent(
    uiState: SettingsUiState,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onHighAccuracyChanged: (Boolean) -> Unit,
    onIncludeBatteryChanged: (Boolean) -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMapSnapshotSettings: () -> Unit = {},
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                start = GeoSpacing.screenHorizontal,
                top = GeoSpacing.screenVertical,
                end = GeoSpacing.screenHorizontal,
                bottom = 80.dp + navBarBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoSectionHeader(title = "Appearance & Theme")
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard {
                    Text(
                        text = "Color Theme",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size,
                                ),
                                selected = uiState.config.themeMode == mode,
                                onClick = { onThemeModeSelected(mode) },
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.LIGHT -> "Light"
                                            ThemeMode.DARK -> "Dark"
                                        },
                                    )
                                },
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        GeoSwitchRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Adapt surfaces to your Android wallpaper palette",
                            checked = uiState.config.dynamicColor,
                            onCheckedChange = onDynamicColorChanged,
                            iconRes = GeoIcons.Sliders,
                        )
                    }
                }
            }

            item {
                GeoSectionHeader(title = "Tracking & Privacy")
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard {
                    GeoSwitchRow(
                        title = "High-Accuracy GPS",
                        subtitle = "Prefer GPS satellite precision over battery-saving fusion",
                        checked = uiState.config.highAccuracy,
                        onCheckedChange = onHighAccuracyChanged,
                        iconRes = GeoIcons.Satellite,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = GeoSpacing.xs),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    GeoSwitchRow(
                        title = "Include Battery Level in Payloads",
                        subtitle = "Off by default. Shares device battery percentage with destinations.",
                        checked = uiState.config.includeBatteryTelemetry,
                        onCheckedChange = onIncludeBatteryChanged,
                        iconRes = GeoIcons.Battery,
                    )
                }
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard(contentPadding = PaddingValues(vertical = GeoSpacing.xs)) {
                    SettingsNavigationItem(
                        title = "Schedules & Filters",
                        subtitle = "Every ${uiState.config.intervalMinutes} min • Movement & speed rules",
                        iconRes = GeoIcons.Clock,
                        onClick = onOpenSchedules,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = GeoSpacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    val mapCfg = uiState.mapSnapshotConfig
                    val mapSummary = if (mapCfg.isConfiguredAndEnabled) {
                        "${mapCfg.provider.displayName} • ${mapCfg.style.displayName} • Zoom ${mapCfg.clampedZoom}"
                    } else {
                        "Opt-in satellite map image • Off by default"
                    }
                    SettingsNavigationItem(
                        title = "Map Snapshot",
                        subtitle = mapSummary,
                        iconRes = GeoIcons.Image,
                        onClick = onOpenMapSnapshotSettings,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = GeoSpacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SettingsNavigationItem(
                        title = "Permissions & Privacy",
                        subtitle = "Runtime permissions, kill switch, and data handling",
                        iconRes = GeoIcons.Privacy,
                        onClick = onOpenPrivacy,
                    )
                }
            }

            item {
                GeoSectionHeader(title = "System & Diagnostics")
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard(contentPadding = PaddingValues(vertical = GeoSpacing.xs)) {
                    SettingsNavigationItem(
                        title = "Diagnostics & Maintenance",
                        subtitle = "Play Services status, sanitized logs, cache reset",
                        iconRes = GeoIcons.Terminal,
                        onClick = onOpenDiagnostics,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = GeoSpacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SettingsNavigationItem(
                        title = "About GeoPulse",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}, What's New & licenses",
                        iconRes = GeoIcons.Info,
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapSnapshotConfigSheet(
    initialConfig: MapSnapshotConfig,
    disclosureAccepted: Boolean,
    onAcceptDisclosure: () -> Unit,
    onSave: (MapSnapshotConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var enabled by remember(initialConfig) { mutableStateOf(initialConfig.enabled) }
    var provider by remember(initialConfig) { mutableStateOf(initialConfig.provider) }
    var apiKey by remember(initialConfig) { mutableStateOf(initialConfig.apiKey) }
    var style by remember(initialConfig) { mutableStateOf(initialConfig.style) }
    var zoom by remember(initialConfig) { mutableIntStateOf(initialConfig.clampedZoom) }
    var showConsentPrompt by remember { mutableStateOf(false) }

    if (showConsentPrompt) {
        GeoConfirmDialog(
            title = "Enable Outbound Map Requests?",
            message = "When enabled, GeoPulse requests static map imagery from your selected provider (${provider.displayName}) using your API key and current coordinates only when you view or dispatch location cards.",
            confirmText = "Accept & Enable",
            iconRes = GeoIcons.Privacy,
            onConfirm = {
                onAcceptDisclosure()
                enabled = true
                showConsentPrompt = false
            },
            onDismiss = { showConsentPrompt = false },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Map Snapshot Settings",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Opt-in 1200×630 map image alongside your Coordinate Card.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GeoTextActionButton(text = "Done", onClick = onDismiss)
            }

            GeoCard {
                GeoSwitchRow(
                    title = "Enable Static Map Snapshot",
                    subtitle = "Generates geopulse-map.png on-demand and during dispatch",
                    checked = enabled,
                    onCheckedChange = { checked ->
                        if (checked && !disclosureAccepted) {
                            showConsentPrompt = true
                        } else {
                            enabled = checked
                        }
                    },
                    iconRes = GeoIcons.Satellite,
                )
            }

            Text(
                text = "Static Map Provider",
                style = MaterialTheme.typography.titleSmall,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            ) {
                MapSnapshotProvider.entries.forEach { option ->
                    FilterChip(
                        selected = provider == option,
                        onClick = { provider = option },
                        label = { Text(option.displayName) },
                        leadingIcon = if (provider == option) {
                            { GeoVectorIcon(resId = GeoIcons.Check, contentDescription = null, size = 16.dp) }
                        } else {
                            null
                        },
                    )
                }
            }

            if (provider != MapSnapshotProvider.NONE) {
                val keyLabel = if (provider == MapSnapshotProvider.GOOGLE_STATIC_MAPS) {
                    "Google Maps Static API Key"
                } else {
                    "Mapbox Static Access Token"
                }
                GeoOutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = keyLabel,
                    placeholder = if (provider == MapSnapshotProvider.GOOGLE_STATIC_MAPS) "AIza..." else "pk.eyJ...",
                    helperText = "Encrypted at rest via Android Keystore + Google Tink; redacted from all logs.",
                    errorText = if (enabled && apiKey.isBlank()) "API key is required when Map Snapshot is enabled." else null,
                    isSecret = true,
                    allowCopy = false,
                    leadingIconRes = GeoIcons.Security,
                )
            }

            Text(
                text = "Map Style",
                style = MaterialTheme.typography.titleSmall,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MapSnapshotStyle.entries.forEachIndexed { idx, styleOption ->
                    val shortLabel = when (styleOption) {
                        MapSnapshotStyle.HYBRID -> "Hybrid"
                        MapSnapshotStyle.SATELLITE -> "Satellite"
                        MapSnapshotStyle.ROADMAP -> "Roadmap"
                    }
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(idx, MapSnapshotStyle.entries.size),
                        selected = style == styleOption,
                        onClick = { style = styleOption },
                        label = { Text(shortLabel, maxLines = 1, softWrap = false) },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(GeoSpacing.xxs)) {
                Text(
                    text = "Zoom Level: $zoom",
                    style = MaterialTheme.typography.titleSmall,
                )
                Slider(
                    value = zoom.toFloat(),
                    onValueChange = { zoom = it.roundToInt().coerceIn(MapSnapshotConfig.MIN_ZOOM, MapSnapshotConfig.MAX_ZOOM) },
                    valueRange = MapSnapshotConfig.MIN_ZOOM.toFloat()..MapSnapshotConfig.MAX_ZOOM.toFloat(),
                    steps = (MapSnapshotConfig.MAX_ZOOM - MapSnapshotConfig.MIN_ZOOM) - 1,
                )
            }

            val validToSave = !enabled || provider == MapSnapshotProvider.NONE || apiKey.isNotBlank()
            GeoPrimaryButton(
                text = "Save Map Settings",
                onClick = {
                    onSave(
                        MapSnapshotConfig(
                            enabled = enabled && provider != MapSnapshotProvider.NONE,
                            provider = provider,
                            apiKey = apiKey.trim(),
                            style = style,
                            zoom = zoom,
                        ),
                    )
                },
                iconRes = GeoIcons.Check,
                enabled = validToSave,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(GeoSpacing.md))
        }
    }
}

@Composable
private fun SettingsNavigationItem(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = GeoSpacing.cardPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GeoVectorIcon(
                resId = iconRes,
                contentDescription = null,
                size = 20.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(GeoSpacing.md))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(GeoSpacing.xs))
        GeoVectorIcon(
            resId = GeoIcons.ChevronRight,
            contentDescription = "Open $title",
            size = 18.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PrivacyPermissionsScreen(
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var snapshot by remember { mutableStateOf(PermissionHelper.readSnapshot(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionHelper.readSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    PrivacyPermissionsContent(
        trackingMasterEnabled = uiState.config.trackingMasterEnabled,
        snapshot = snapshot,
        onToggleMasterTracking = viewModel::setTrackingMasterEnabled,
        onOpenAppSettings = { PermissionHelper.openAppSettings(context) },
        onOpenLocationSettings = { PermissionHelper.openLocationSettings(context) },
    )
}

@Composable
fun PrivacyPermissionsContent(
    trackingMasterEnabled: Boolean,
    snapshot: PermissionStatusSnapshot,
    onToggleMasterTracking: (Boolean) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                horizontal = GeoSpacing.screenHorizontal,
                vertical = GeoSpacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GeoVectorIcon(
                            resId = GeoIcons.Privacy,
                            contentDescription = null,
                            size = 22.dp,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(GeoSpacing.sm))
                        Text(
                            text = "Privacy Commitment",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    Text(
                        text = "GeoPulse only tracks when you explicitly choose to start tracking or trigger a one-time fix. " +
                            "No data is shared without your configured destinations, optional battery percentage is off by default unless opted in under Settings, " +
                            "and secrets are encrypted with Google Tink & Android Keystore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = GeoSpacing.sm),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    GeoSwitchRow(
                        title = "Allow Location Tracking",
                        subtitle = "Master kill switch. Turning off immediately halts any active foreground tracking.",
                        checked = trackingMasterEnabled,
                        onCheckedChange = onToggleMasterTracking,
                        iconRes = GeoIcons.Security,
                    )
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Android Permissions Status",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    PermissionStatusLine("Precise Location (ACCESS_FINE_LOCATION)", snapshot.hasFineLocation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Approximate Location (ACCESS_COARSE_LOCATION)", snapshot.hasCoarseLocation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Background Location (ACCESS_BACKGROUND_LOCATION)", snapshot.hasBackgroundLocation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Notifications (POST_NOTIFICATIONS)", snapshot.hasPostNotifications)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Device GPS Services", snapshot.isDeviceLocationEnabled)

                    Spacer(modifier = Modifier.height(GeoSpacing.lg))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        GeoOutlinedButton(
                            text = "App Settings",
                            onClick = onOpenAppSettings,
                            iconRes = GeoIcons.ExternalLink,
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedButton(
                            text = "GPS Settings",
                            onClick = onOpenLocationSettings,
                            iconRes = GeoIcons.Location,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusLine(label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(GeoSpacing.sm))
        GeoStatusBadge(
            label = if (granted) "Granted" else "Off",
            tone = if (granted) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            iconRes = if (granted) GeoIcons.Success else null,
        )
    }
}

@Composable
fun DiagnosticsScreen(
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    if (showResetConfirm) {
        GeoConfirmDialog(
            title = "Reset GeoPulse?",
            message = "This stops active tracking and deletes all destination credentials, schedules, event history, and logs.",
            confirmText = "Reset All Data",
            iconRes = GeoIcons.Warning,
            destructive = true,
            onConfirm = {
                showResetConfirm = false
                viewModel.resetAppData()
            },
            onDismiss = { showResetConfirm = false },
        )
    }

    DiagnosticsContent(
        uiState = uiState,
        onFilterLevel = viewModel::setDiagnosticLevelFilter,
        onClearLogs = viewModel::clearDiagnosticLogs,
        onClearHistory = viewModel::clearEventHistory,
        onResetApp = { showResetConfirm = true },
    )
}

@Composable
fun DiagnosticsContent(
    uiState: SettingsUiState,
    onFilterLevel: (DiagnosticLevel?) -> Unit,
    onClearLogs: () -> Unit,
    onClearHistory: () -> Unit,
    onResetApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                horizontal = GeoSpacing.screenHorizontal,
                vertical = GeoSpacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Text(
                        text = "Runtime Health",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    PermissionStatusLine("Google Play Services (Fused Location)", uiState.playServicesAvailable)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Device GPS Services", uiState.gpsEnabled)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Google Maps Compose API Key", uiState.mapsApiKeyConfigured)
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    Text(
                        text = "Configured Integrations: ${uiState.destinationCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Maintenance & Data",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        GeoOutlinedButton(
                            text = "Clear Logs",
                            onClick = onClearLogs,
                            iconRes = GeoIcons.Delete,
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedButton(
                            text = "Clear History",
                            onClick = onClearHistory,
                            iconRes = GeoIcons.History,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    GeoDestructiveButton(
                        text = "Reset App & Credentials",
                        onClick = onResetApp,
                        iconRes = GeoIcons.Warning,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                GeoSectionHeader(
                    title = "Diagnostic Logs",
                    subtitle = "Secret tokens and webhook keys are automatically redacted",
                )
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs)) {
                    item {
                        FilterChip(
                            selected = uiState.selectedDiagnosticLevel == null,
                            onClick = { onFilterLevel(null) },
                            label = { Text("All") },
                        )
                    }
                    items(DiagnosticLevel.entries) { lvl ->
                        FilterChip(
                            selected = uiState.selectedDiagnosticLevel == lvl,
                            onClick = { onFilterLevel(lvl) },
                            label = { Text(lvl.name) },
                        )
                    }
                }
            }

            if (uiState.diagnostics.isEmpty()) {
                item {
                    GeoEmptyStateView(
                        iconRes = GeoIcons.Terminal,
                        title = "No diagnostic entries",
                        description = "Operational events, GPS diagnostics, and delivery errors will appear here.",
                    )
                }
            } else {
                items(uiState.diagnostics, key = { it.id }) { entry ->
                    val tone = when (entry.level) {
                        DiagnosticLevel.INFO -> StatusTone.INFO
                        DiagnosticLevel.WARN -> StatusTone.WARNING
                        DiagnosticLevel.ERROR -> StatusTone.ERROR
                    }
                    GeoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GeoStatusBadge(label = entry.source, tone = tone)
                            Text(
                                text = TemplateFormatter.formatTimestamp(entry.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
                        Text(
                            text = entry.message,
                            style = GeoPulseTheme.telemetryTypography.codeSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                start = GeoSpacing.screenHorizontal,
                top = GeoSpacing.screenVertical,
                end = GeoSpacing.screenHorizontal,
                bottom = GeoSpacing.screenVertical + navBarBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MidnightNavy900)
                                .border(
                                    width = 1.dp,
                                    color = MidnightNavy800,
                                    shape = RoundedCornerShape(24.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_splash_brand),
                                contentDescription = "GeoPulse logo",
                                modifier = Modifier.size(72.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.md))
                        Text(
                            text = "GeoPulse",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.sm))
                        GeoStatusBadge(
                            label = "Privacy-First Telemetry",
                            tone = StatusTone.SUCCESS,
                            iconRes = GeoIcons.Privacy,
                        )
                    }
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "What's New in 2.0",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    val highlights = listOf(
                        "Dual image cards — Apple-minimal offline Coordinate Card + opt-in 1200×630 Satellite Map Snapshot",
                        "Swipeable 2-page Coordinate & Map preview modal with per-page Share and Save to Photos",
                        "Encrypted Map Snapshot provider configuration (Google Static Maps & Mapbox Static) in Settings",
                        "Redesigned Midnight Navy minimal pulse launcher icon & Pixel edge-to-edge UI refinements",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs)) {
                        highlights.forEach { bullet ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                GeoVectorIcon(
                                    resId = GeoIcons.Check,
                                    contentDescription = null,
                                    size = 16.dp,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                Spacer(modifier = Modifier.width(GeoSpacing.xs))
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Open-Source Licenses & Attribution",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    val libs = listOf(
                        Triple(
                            "AndroidX Jetpack, Compose, Room, DataStore & Hilt",
                            "Apache License 2.0",
                            "https://www.apache.org/licenses/LICENSE-2.0",
                        ),
                        Triple(
                            "Google Tink Android & Google Maps Compose",
                            "Apache License 2.0",
                            "https://www.apache.org/licenses/LICENSE-2.0",
                        ),
                        Triple(
                            "Square OkHttp & Retrofit",
                            "Apache License 2.0",
                            "https://square.github.io/okhttp/",
                        ),
                        Triple(
                            "Lucide Icons v1.96.0",
                            "ISC License",
                            "https://lucide.dev/license",
                        ),
                        Triple(
                            "Simple Icons Brand Marks",
                            "CC0 1.0 Universal",
                            "https://simpleicons.org/",
                        ),
                        Triple(
                            "Inter & JetBrains Mono Fonts",
                            "SIL Open Font License 1.1",
                            "https://openfontlicense.org/",
                        ),
                        Triple(
                            "Eclipse Paho MQTT Client v3",
                            "Eclipse Public License 2.0 / EDL 1.0",
                            "https://www.eclipse.org/legal/epl-2.0/",
                        ),
                        Triple(
                            "Eclipse Angus Mail / Jakarta Mail",
                            "Eclipse Public License 2.0 / EDL 1.0",
                            "https://www.eclipse.org/legal/epl-2.0/",
                        ),
                    )
                    libs.forEachIndexed { idx, (name, license, url) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { runCatching { uriHandler.openUri(url) } }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Clip,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$license • ${url.removePrefix("https://")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Clip,
                            )
                        }
                        if (idx < libs.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        }
                    }
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Developer & Setup",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    Text(
                        text = "GeoPulse uses Google Play Services FusedLocationProviderClient with user-initiated foreground services. " +
                            "See the project README.md and THIRD_PARTY_LICENSES.md for API key setup and licensing documentation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
